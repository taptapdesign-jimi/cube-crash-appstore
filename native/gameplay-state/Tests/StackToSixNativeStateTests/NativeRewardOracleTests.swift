import XCTest
import StackToSixGameplay
@testable import StackToSixNativeState

final class NativeRewardOracleTests:XCTestCase {
    func testArcadeFirstAndSecondDropsKeepTheFullRandomPool() throws {
        for variant in NativeArcadeVariant.allCases {for unlocked in [false,true] {
            let base=NativeBoardState(tiles:[],mode:.arcade,board:2,arcadeVariant:variant)
            var identities=Set<String>()
            for index in 0..<100 {
                let roll=(Double(index)+0.5)/100
                let expected=try XCTUnwrap(NativeWildRewardPolicy.choose(state:base,roll:roll,plainStarUnlocked:unlocked,nextRoll:{XCTFail("No extra RNG draw");return 0}))
                identities.insert(expected.variant ?? expected.archetype.rawValue)
                for board in [1,2,11,21,50] {for count in 0...12 {for previous in NativeWildArchetype.allCases {
                    var state=base;state.board=board;state.wildSpawnCount=count;state.lastWildDropType=previous;state.wildDropTypeStreak=1
                    state=try JSONDecoder().decode(NativeBoardState.self,from:JSONEncoder().encode(state))
                    let actual=NativeWildRewardPolicy.choose(state:state,roll:roll,plainStarUnlocked:unlocked,nextRoll:{XCTFail("The second matching drop remains eligible");return 0})
                    XCTAssertEqual(actual?.archetype,expected.archetype);XCTAssertEqual(actual?.variant,expected.variant)
                }}}
            }
            let expected=Set(NativeArcadeBoxContent.baseIDs.compactMap{NativeJourneyContent.reward(named:$0)}.map{$0.variant ?? $0.archetype.rawValue})
            XCTAssertEqual(identities,expected)
        }}
    }
    func testArcadeCapsStreakAtTwoAcrossVariantsAndSaveResume() throws {
        for variant in NativeArcadeVariant.allCases {
            for previous in [NativeWildArchetype.star,.juice,.tnt,.magnet] {
                for streak in [2,3] {
                    let state = NativeBoardState(tiles:[],mode:.arcade,board:1,
                        wildSpawnCount:streak,lastWildDropType:previous,wildDropTypeStreak:streak,arcadeVariant:variant)
                    let restored = try JSONDecoder().decode(NativeBoardState.self,from:JSONEncoder().encode(state))
                    let choices = (0..<100).compactMap { index in
                        NativeWildRewardPolicy.choose(state:restored,roll:(Double(index)+0.5)/100,
                            plainStarUnlocked:true,unlockedJourneyDice:["barell","mushroom"],
                            nextRoll:{XCTFail("Use one draw from the allowed pool");return 0})
                    }
                    XCTAssertEqual(choices.count,100)
                    XCTAssertFalse(choices.contains { $0.archetype == previous })
                }
            }
        }
    }

    func testPendingArcadeRoundPreservesStreakAndReadsLegacySaves() throws {
        let pending = NativePendingArcadeRound(round:2,score:400,lastWildDropType:.tnt,wildDropTypeStreak:2)
        let decoder = JSONDecoder()
        let restored = try decoder.decode(NativePendingArcadeRound.self,from:JSONEncoder().encode(pending))
        XCTAssertEqual(restored,pending)
        let legacy = try decoder.decode(NativePendingArcadeRound.self,from:Data(#"{"round":2,"score":400}"#.utf8))
        XCTAssertNil(legacy.lastWildDropType)
        XCTAssertNil(legacy.wildDropTypeStreak)
    }

    func testBaloonIsArcadeOnlyAndNeverEntersAnyJourneyRewardPool() {
        for board in 1...30 {for spawn in 0..<5 {for index in 0..<100 {
            var state=NativeBoardState(tiles:[],mode:.journey,board:board);state.wildSpawnCount=spawn
            let reward=NativeWildRewardPolicy.choose(state:state,roll:Double(index)/100,plainStarUnlocked:true,nextRoll:{0.5})
            XCTAssertNotEqual(reward?.variant,"baloon")
        }}}
        let state=NativeBoardState(tiles:[],mode:.arcade,board:1)
        let choices=(0..<100).compactMap {NativeWildRewardPolicy.choose(state:state,roll:Double($0)/100,plainStarUnlocked:false,nextRoll:{0.5})}
        XCTAssertTrue(choices.contains{$0.variant=="baloon" && $0.archetype == .juice})
    }
}
