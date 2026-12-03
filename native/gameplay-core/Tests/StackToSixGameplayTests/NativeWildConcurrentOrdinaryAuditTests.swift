import XCTest
@testable import StackToSixGameplay

final class NativeWildConcurrentOrdinaryAuditTests:XCTestCase {
    // Source starts a new BoardMutationEpoch for an accepted ordinary stack.
    // Old delayed spawn permits must expire, while their coroutine still
    // reaches finally and relinquishes its exact locks without replay/fail.
    func testAcceptedOrdinaryStackExpiresOldSpawnPermitButStillSettlesCoroutine()throws {
        for concurrentStack in [false,true] {
            var tiles:[NativeTile]=[
                .init(id:"wild",cell:.init(column:0,row:0),value:6,archetype:.star),
                .init(id:"destination",cell:.init(column:1,row:0),value:5),
                .init(id:"ordinary-one",cell:.init(column:3,row:8),value:1),
                .init(id:"ordinary-two",cell:.init(column:4,row:8),value:2)
            ]
            tiles += (0..<10).map{.init(id:"locked\($0)",cell:.init(column:$0%5,row:1+$0/5),value:0,locked:true)}
            let e=NativeGameplayEngine(state:.init(tiles:tiles,board:10),sourceMathRandom:.init(draw:{0.2}))
            e.stagedDirectWildMoves=true;e.stagedDirectWildAssignments=true;e.stagedOrdinaryMoves=true
            e.sourceWildExtraFinalGuardsEnabled=true
            e.sourceWildCoroutineResume={_,_ in true};e.sourceWildCoroutineFinally={_,_ in true}
            e.sourceFinalMergePresenceAuthority = .init(isCurrent:{true},capture:{[weak e] in
                guard let e else{return nil}
                return .init(canonicalState:e.state,physicalTiles:e.state.tiles,runtime:Dictionary(uniqueKeysWithValues:e.state.tiles.map{($0.id,NativeNoMovesTileRuntime())}))
            })
            e.sourceWildMinimumTileAuthority = .init(isCurrent:{true},capture:{[weak e] in
                guard let e,let paint=NativeSourceNoMovesRuntimeSnapshot.PaintedStateReceipt(canonicalState:e.state,paintedState:e.state) else{return nil}
                return .init(paint:paint,tiles:Dictionary(uniqueKeysWithValues:e.state.tiles.map{($0.id,NativeNoMovesTileRuntime())}))
            })
            XCTAssertTrue(e.beginDrag(tileID:"wild"));XCTAssertTrue(e.drop(target:.init(column:1,row:0)).accepted)
            let plan=try XCTUnwrap(e.pendingDirectWild)
            XCTAssertTrue(e.commitDirectWildGameplay(transactionID:plan.id).accepted)
            let primary=try XCTUnwrap(e.pendingWildSpawnArrivals.first)
            XCTAssertTrue(e.finishWildSpawnArrival(transactionID:plan.id,generation:plan.generation,arrivalID:primary.id).accepted)
            if e.pendingWildSpawnActions.isEmpty {
                XCTAssertTrue(e.resumeSourceWildSpawnCoroutine(transactionID:plan.id,generation:plan.generation).accepted)
            }
            let locked=try XCTUnwrap(e.pendingWildSpawnActions.first)
            XCTAssertEqual(locked.kind,.locked)
            if concurrentStack {
                XCTAssertTrue(e.beginDrag(tileID:"ordinary-one"),"Primary arrival explicitly releases ordinary input")
                XCTAssertTrue(e.drop(target:.init(column:4,row:8),now:1).accepted)
                let stack=try XCTUnwrap(e.pendingOrdinaryStack)
                XCTAssertTrue(e.finishOrdinaryStackAbsorb(receiptID:stack.id,generation:stack.generation,interrupted:true).accepted)
            }
            let opened=e.commitWildSpawnAction(transactionID:plan.id,generation:plan.generation,actionID:locked.id)
            XCTAssertTrue(opened.accepted)
            let tile=try XCTUnwrap(e.state.tiles.first{$0.id==locked.tileID})
            XCTAssertEqual(tile.locked,concurrentStack)
            XCTAssertEqual(opened.events.contains{$0.kind == .spawned && $0.tileIDs.contains(tile.id)},!concurrentStack)
            for _ in 0..<128 where !e.hasSettledSourceWildSpawnCoroutine(transactionID:plan.id,generation:plan.generation) {
                let result:NativeMoveResult
                if let action=e.pendingWildSpawnActions.first {
                    result=e.commitWildSpawnAction(transactionID:plan.id,generation:plan.generation,actionID:action.id)
                } else if let arrival=e.pendingWildSpawnArrivals.first {
                    result=e.finishWildSpawnArrival(transactionID:plan.id,generation:plan.generation,arrivalID:arrival.id)
                } else {
                    result=e.resumeSourceWildSpawnCoroutine(transactionID:plan.id,generation:plan.generation)
                }
                XCTAssertTrue(result.accepted,result.events.compactMap(\.reason).joined(separator:","))
                if !result.accepted {break}
            }
            XCTAssertTrue(e.hasSettledSourceWildSpawnCoroutine(transactionID:plan.id,generation:plan.generation))
            XCTAssertTrue(e.releaseDirectWildPresentation(transactionID:plan.id,generation:plan.generation).accepted)
            XCTAssertNil(e.pendingDirectWild);XCTAssertTrue(e.pendingWildSpawnActions.isEmpty)
            XCTAssertTrue(e.pendingWildSpawnArrivals.isEmpty)
            XCTAssertNotEqual(e.resolve().kind,.wait)
            XCTAssertTrue(e.canBeginDrag(tileID:"ordinary-two"))
            XCTAssertNil(e.state.terminal)
        }
    }
}
