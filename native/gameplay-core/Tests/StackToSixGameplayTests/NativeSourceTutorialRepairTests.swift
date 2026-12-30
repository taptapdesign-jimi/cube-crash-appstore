import XCTest
@testable import StackToSixGameplay

final class NativeSourceTutorialRepairTests:XCTestCase {
    func testEveryPresentSpecialBlocksBothTutorialRepairPaths() {
        for archetype in NativeWildArchetype.allCases {
            var state=NativeBoardState(tiles:[NativeTile(id:"target",cell:.init(column:0,row:0),value:5),NativeTile(id:"special",cell:.init(column:1,row:0),value:0,archetype:archetype)],moves:7)
            var tutorial=NativeTutorialState();tutorial.active=false;tutorial.completionAssist=true;tutorial.guideCompleted=true;state.tutorial=tutorial
            let engine=NativeGameplayEngine(state:state,recordedRandomChoices:[0])
            XCTAssertNil(NativeTutorialRules.finalChanceValue(state:state))
            XCTAssertFalse(engine.claimTutorialFinalChance().accepted)
            for singleOnly in [false,true] {XCTAssertNil(engine.beginSourceTutorialRepair(physical:state,singleOnly:singleOnly,blocked:false))}
            XCTAssertEqual(engine.state,state)
            state.tiles.removeAll{$0.id=="special"}
            XCTAssertEqual(NativeTutorialRules.finalChanceValue(state:state),1)
            let cleared=NativeGameplayEngine(state:state,recordedRandomChoices:[0])
            XCTAssertEqual(cleared.beginSourceTutorialRepair(physical:state,singleOnly:true,blocked:false)?.accepted,true)
        }
    }
    func testExactComplementUsesActualRowMajorCellMathAndDoesNotDebitMoves(){
        var state=NativeBoardState(tiles:[NativeTile(id:"target",cell:.init(column:0,row:0),value:5)],moves:7)
        var tutorial=NativeTutorialState();tutorial.active=false;tutorial.completionAssist=true;tutorial.guideCompleted=true;state.tutorial=tutorial
        let engine=NativeGameplayEngine(state:state,recordedRandomChoices:[0])
        let result=engine.beginSourceTutorialRepair(physical:state,singleOnly:true,blocked:false)
        XCTAssertEqual(result?.accepted,true);XCTAssertEqual(engine.state.moves,7)
        XCTAssertEqual(engine.state.tiles.filter{!state.tiles.map(\.id).contains($0.id)}.first?.value,1)
        XCTAssertEqual(engine.state.tutorial?.finalChanceSpawnCount,1)
    }
    func testArcadeRepairBuildsFromLoneOneWithOnlySmallDice() throws {
        for staged in [false,true] {
            var tutorial=NativeTutorialState()
            tutorial.active=false;tutorial.guideCompleted=true;tutorial.completionAssist=true
            let state=NativeBoardState(tiles:[.init(id:"target",cell:.init(column:0,row:0),value:1)],mode:.arcade,moves:0,tutorial:tutorial)
            let engine=NativeGameplayEngine(state:state,recordedRandomChoices:[0,0,0])
            for value in [2,2,1] {
                let before=engine.state
                let result = staged ? engine.beginSourceTutorialRepair(physical:before,singleOnly:true,blocked:false) : engine.claimTutorialFinalChance()
                XCTAssertEqual(result?.accepted,true)
                let added=try XCTUnwrap(engine.state.activeTiles.first{$0.id != "target"})
                XCTAssertEqual(added.value,value)
                XCTAssertTrue(engine.beginDrag(tileID:added.id))
                XCTAssertTrue(engine.drop(target:.init(column:0,row:0)).accepted)
            }
            XCTAssertEqual(engine.resolve().kind,.complete)
        }
    }

    func testArcadeSpecialBarFillsOnAcknowledgementAndWaitsForGuidedDelivery() {
        var tutorial=NativeTutorialState()
        tutorial.step = .freePlay
        tutorial.specialBarSuccessfulActions=2
        let state=NativeBoardState(tiles:[.init(id:"target",cell:.init(column:0,row:0),value:2)],mode:.arcade,wildMeter:0.36,tutorial:tutorial)
        let engine=NativeGameplayEngine(state:state)
        XCTAssertTrue(engine.acknowledgeTutorialSpecialBar().accepted)
        XCTAssertEqual(engine.state.wildMeter,1)
        XCTAssertFalse(engine.claimMeterReward().accepted)
        XCTAssertTrue(engine.dismissTutorialFreePlayGuide().accepted)
        XCTAssertTrue(engine.claimMeterReward().accepted)
        XCTAssertEqual(engine.state.wildMeter,0)
        XCTAssertEqual(engine.state.wildSpawnCount,1)
        XCTAssertFalse(engine.claimMeterReward().accepted)
    }

    func testGuidedTntAndMagnetReplacementsUseOnlyOnesAndTwos() throws {
        for archetype in [NativeWildArchetype.tnt,.magnet] {
            var tutorial=NativeTutorialState()
            tutorial.step = .special
            tutorial.wildTileID="wild"
            let tiles=[
                NativeTile(id:"wild",cell:.init(column:0,row:0),value:6,archetype:archetype),
                NativeTile(id:"target",cell:.init(column:1,row:0),value:2),
                NativeTile(id:"a",cell:.init(column:2,row:0),value:1),
                NativeTile(id:"b",cell:.init(column:3,row:0),value:2)
            ]
            let engine=NativeGameplayEngine(state:.init(tiles:tiles,mode:.arcade,tutorial:tutorial),
                                            recordedRandomChoices:Array(repeating:0.99,count:150))
            XCTAssertTrue(engine.beginDrag(tileID:"wild"))
            XCTAssertTrue(engine.drop(target:tiles[1].cell).accepted)
            let plan=try XCTUnwrap(engine.pendingSpecial)
            XCTAssertFalse(plan.targets.isEmpty)
            if archetype == .tnt {
                XCTAssertTrue(engine.commitSpecialActivation(transactionID:plan.id).accepted)
                for target in plan.targets {
                    XCTAssertTrue(engine.commitSpecialImpact(transactionID:plan.id,tileID:target.id).accepted)
                    XCTAssertTrue((1...2).contains(try XCTUnwrap(engine.state.tile(at:target.cell)).value))
                }
            } else {
                XCTAssertTrue(engine.prepareMagnetRespawn(transactionID:plan.id).accepted)
                let respawn=try XCTUnwrap(engine.pendingMagnetRespawn)
                XCTAssertEqual(respawn.replacements.count,plan.targets.count)
                XCTAssertTrue(respawn.replacements.allSatisfy{(1...2).contains($0.value)})
            }
        }
    }

    func testBlockedAndMultipleSingleRegularPolicyNeverConsumesMath(){
        var state=NativeBoardState(tiles:[NativeTile(id:"a",cell:.init(column:0,row:0),value:4),NativeTile(id:"b",cell:.init(column:1,row:0),value:5)],moves:7)
        var tutorial=NativeTutorialState();tutorial.active=false;tutorial.completionAssist=true;state.tutorial=tutorial
        let engine=NativeGameplayEngine(state:state,recordedRandomChoices:[0])
        XCTAssertNil(engine.beginSourceTutorialRepair(physical:state,singleOnly:true,blocked:false))
        XCTAssertNil(engine.beginSourceTutorialRepair(physical:state,singleOnly:false,blocked:true))
        XCTAssertEqual(engine.state,state)
    }
}
