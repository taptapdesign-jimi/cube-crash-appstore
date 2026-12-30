import XCTest
import StackToSixGameplay
@testable import StackToSixNativeState

final class NativeContextualOnboardingTests:XCTestCase {
    func testCollectionGuidanceReceiptPersistsAndLegacySavesRemainReadable()throws {
        var envelope=NativeSaveEnvelope()
        XCTAssertFalse(envelope.progression.tutorialCollectionGuidanceSeen)
        envelope.progression.tutorialCollectionGuidanceSeen=true
        let restored=try JSONDecoder().decode(NativeSaveEnvelope.self,from:JSONEncoder().encode(envelope))
        XCTAssertTrue(restored.progression.tutorialCollectionGuidanceSeen)
        var legacy=try XCTUnwrap(JSONSerialization.jsonObject(with:JSONEncoder().encode(envelope.progression)) as? [String:Any])
        legacy.removeValue(forKey:"tutorialCollectionGuidanceSeen")
        XCTAssertFalse(try JSONDecoder().decode(NativeProgressionState.self,from:JSONSerialization.data(withJSONObject:legacy)).tutorialCollectionGuidanceSeen)
        legacy["firstPlayTutorialComplete"]=true
        XCTAssertTrue(try JSONDecoder().decode(NativeProgressionState.self,from:JSONSerialization.data(withJSONObject:legacy)).tutorialCollectionGuidanceSeen)
    }
    func testModeSwitchProjectsPlayableLessonAndPersistsTheNewBoard() throws {
        for mode in [NativeRunMode.journey,.arcade] { for columns in [5,7] {
            for step in [NativeTutorialState.Step.stack,.mergeSix,.freePlay,.special] {
                var old=NativeBoardFactory.make(mode:mode,board:1,tutorial:true)
                var lesson=NativeTutorialState()
                lesson.step=step;lesson.objectiveAcknowledged=true
                lesson.specialBarSuccessfulActions=2
                lesson.specialBarAcknowledged=step == .special
                lesson.rewardArchetype = .juice;lesson.rewardVariant="baloon"
                lesson.guidedPair=["old-pair"];lesson.wildTileID="old-special"
                old.tutorial=lesson;old.score=123;old.moves=37;old.wildMeter=0.5
                var envelope=NativeSaveEnvelope();envelope.firstPlayRun=old

                let other:NativeRunMode=mode == .arcade ? .journey:.arcade
                let transferred=try XCTUnwrap(envelope.firstPlayEntryCheckpoint(mode:other,board:1,columns:columns))
                XCTAssertEqual(envelope.firstPlayRun,old,"Preparation cannot overwrite the durable checkpoint")
                XCTAssertEqual(transferred.mode,other);XCTAssertEqual(transferred.columns,columns)
                XCTAssertEqual(transferred.score,0);XCTAssertEqual(transferred.moves,transferred.maxMoves)
                XCTAssertEqual(transferred.tutorial?.step,step == .special ? .freePlay:step)
                XCTAssertEqual(transferred.tutorial?.objectiveAcknowledged,true)
                XCTAssertNil(transferred.tutorial?.rewardArchetype);XCTAssertNil(transferred.tutorial?.rewardVariant)
                XCTAssertNil(transferred.tutorial?.wildTileID)
                if step == .stack || step == .mergeSix {
                    let pair=try XCTUnwrap(transferred.tutorial?.guidedPair)
                    XCTAssertEqual(transferred.tiles.filter{pair.contains($0.id)}.map(\.value).sorted(),step == .stack ? [2,3]:[1,5])
                }
                if step == .special {
                    XCTAssertEqual(transferred.wildMeter,1)
                    XCTAssertEqual(transferred.tutorial?.specialBarAcknowledged,true)
                    XCTAssertEqual(transferred.tutorial?.waitingForWild,false)
                }

                envelope.recordPlayableRun(transferred,now:100)
                try envelope.validate()
                let restored=try JSONDecoder().decode(NativeSaveEnvelope.self,from:JSONEncoder().encode(envelope))
                XCTAssertEqual(restored.firstPlayEntryCheckpoint(mode:other,board:1,columns:columns),transferred)
                XCTAssertTrue(restored.journeyRuns.isEmpty);XCTAssertNil(restored.arcadeRun)
            }
        }}
    }

    func testPostGuideReceiptsSurviveSwitchAndEitherCleanResultCommitsGlobally() throws {
        for mode in [NativeRunMode.journey,.arcade] {
            var old=NativeBoardFactory.make(mode:mode,board:1,tutorial:true)
            var tutorial=NativeTutorialState()
            tutorial.active=false;tutorial.guideCompleted=true;tutorial.completionAssist=true
            tutorial.encouragementAcknowledged=true;tutorial.collectionLessonAcknowledged=true
            tutorial.comboLessonAcknowledged=true;tutorial.completionLessonAcknowledged=true
            tutorial.comboHUDRevealed=true;tutorial.comboLessonFastBaseline=37
            old.tutorial=tutorial;old.score=123
            var envelope=NativeSaveEnvelope();envelope.firstPlayRun=old
            let other:NativeRunMode=mode == .arcade ? .journey:.arcade
            let transferred=try XCTUnwrap(envelope.firstPlayEntryCheckpoint(mode:other,board:1,columns:7))
            XCTAssertEqual(transferred.tutorial?.guideCompleted,true)
            XCTAssertEqual(transferred.tutorial?.completionAssist,true)
            XCTAssertEqual(transferred.tutorial?.encouragementAcknowledged,true)
            XCTAssertEqual(transferred.tutorial?.collectionLessonAcknowledged,true)
            XCTAssertEqual(transferred.tutorial?.comboLessonAcknowledged,true)
            XCTAssertEqual(transferred.tutorial?.completionLessonAcknowledged,false)
            XCTAssertNil(transferred.tutorial?.comboLessonFastBaseline)
            XCTAssertFalse(envelope.completeFirstPlayTutorial(on:transferred,clean:false))
            XCTAssertFalse(envelope.progression.tutorialFarewellPending)
            XCTAssertTrue(envelope.completeFirstPlayTutorial(on:transferred,clean:true))
            let restored=try JSONDecoder().decode(NativeSaveEnvelope.self,from:JSONEncoder().encode(envelope))
            XCTAssertTrue(restored.progression.firstPlayTutorialComplete)
            XCTAssertTrue(restored.progression.tutorialFarewellPending)
            XCTAssertNil(restored.firstPlayRun)
            XCTAssertNil(restored.firstPlayEntryCheckpoint(mode:.arcade,board:1,columns:7))
            XCTAssertNil(restored.firstPlayEntryCheckpoint(mode:.journey,board:1,columns:7))
        }
    }

    func testLegacySkippedOpeningRecoversThenResumesMergeAcrossBothModes() throws {
        var forest=NativeBoardFactory.make(mode:.journey,board:1,tutorial:true)
        var guide=NativeTutorialState()
        guide.active=false;guide.step = .freePlay;guide.guideCompleted=true
        guide.comboLessonAcknowledged=true;guide.completionLessonAcknowledged=true
        forest.tutorial=guide
        var envelope=NativeSaveEnvelope();envelope.firstPlayRun=forest
        XCTAssertNil(envelope.firstPlayEntryCheckpoint(mode:.journey,board:1,columns:5))
        XCTAssertNil(envelope.firstPlayEntryCheckpoint(mode:.arcade,board:1,columns:5))

        let engine=NativeGameplayEngine(state:NativeBoardFactory.make(mode:.journey,board:1,tutorial:true))
        XCTAssertTrue(engine.startTutorial().accepted)
        XCTAssertTrue(engine.acknowledgeTutorialObjective().accepted)
        let cells=NativeTutorialRules.guidedCells(columns:5,rows:engine.state.rows)
        XCTAssertEqual(engine.state.tutorial?.step,.stack)
        XCTAssertTrue(engine.beginDrag(tileID:try XCTUnwrap(engine.state.tile(at:cells.three)).id))
        XCTAssertTrue(engine.drop(target:cells.two).accepted)
        XCTAssertEqual(engine.state.tutorial?.step,.mergeSix)
        envelope.recordPlayableRun(engine.state,now:100)

        for mode in [NativeRunMode.arcade,.journey] {
            let transferred=try XCTUnwrap(envelope.firstPlayEntryCheckpoint(mode:mode,board:1,columns:5))
            XCTAssertEqual(transferred.tutorial?.step,.mergeSix)
            XCTAssertEqual(transferred.tile(at:cells.two)?.value,5)
            envelope.recordPlayableRun(transferred,now:101)
        }
        let resumed=NativeGameplayEngine(state:try XCTUnwrap(envelope.firstPlayRun))
        XCTAssertTrue(resumed.beginDrag(tileID:try XCTUnwrap(resumed.state.tile(at:cells.two)).id))
        XCTAssertTrue(resumed.drop(target:cells.one).accepted)
        XCTAssertEqual(resumed.state.tutorial?.step,.freePlay)
    }

    func testForestSelectionDoesNotResumeAnArea55Board() throws {
        var old=NativeBoardFactory.make(mode:.journey,board:21,tutorial:true)
        var guide=NativeTutorialState()
        guide.active=false;guide.guideCompleted=true;guide.completionAssist=true
        guide.encouragementAcknowledged=true;guide.collectionLessonAcknowledged=true
        guide.comboLessonAcknowledged=true;guide.completionLessonAcknowledged=true
        old.tutorial=guide;old.score=423
        var envelope=NativeSaveEnvelope();envelope.firstPlayRun=old

        XCTAssertEqual(envelope.firstPlayDestination(requestedBoard:23),21)
        XCTAssertEqual(envelope.firstPlayDestination(requestedBoard:1),1)
        XCTAssertEqual(envelope.firstPlayDestination(requestedBoard:13),11)
        let forest=try XCTUnwrap(envelope.firstPlayEntryCheckpoint(mode:.journey,board:1,columns:5))
        XCTAssertEqual(forest.board,1);XCTAssertEqual(forest.score,0)
        XCTAssertEqual(forest.tutorial?.guideCompleted,true)
        XCTAssertEqual(forest.tutorial?.collectionLessonAcknowledged,true)
        XCTAssertEqual(forest.tutorial?.comboLessonAcknowledged,true)
        XCTAssertEqual(forest.tutorial?.completionLessonAcknowledged,false)
        XCTAssertNil(forest.tutorial?.rewardArchetype)
        XCTAssertEqual(envelope.firstPlayRun,old)
    }

    func testWorldFirstUnitChoiceAndCheckpointRoundTripAreIsolatedFromRealRuns()throws {
        for board in [1,11,21] {
            var state=NativeBoardFactory.make(mode:.journey,board:board,tutorial:true)
            var tutorial=NativeTutorialState()
            let reward=try XCTUnwrap(NativeJourneyContent.unlockReward(board:board))
            tutorial.rewardArchetype=reward.archetype;tutorial.rewardVariant=reward.variant
            state.tutorial=tutorial
            var envelope=NativeSaveEnvelope();envelope.recordPlayableRun(state,now:100)
            try envelope.validate()
            let decoded=try JSONDecoder().decode(NativeSaveEnvelope.self,from:JSONEncoder().encode(envelope))
            XCTAssertEqual(decoded.firstPlayRun,state);XCTAssertTrue(decoded.journeyRuns.isEmpty)
            XCTAssertFalse(decoded.progression.firstPlayTutorialComplete)
            XCTAssertTrue(decoded.progression.completedJourneyBoards.isEmpty)
        }
    }
    func testArcadePracticeCannotCreateStatsPendingRoundOrConsumeRealRun()throws {
        for variant in NativeArcadeVariant.allCases {
            var envelope=NativeSaveEnvelope();envelope.activeArcadeVariant=variant
            let existing=NativeBoardFactory.make(mode:.arcade,board:4,arcadeVariant:variant)
            envelope.arcadeRun=existing
            var practice=NativeBoardFactory.make(mode:.arcade,board:1,tutorial:true,arcadeVariant:variant)
            practice.tutorial=NativeTutorialState()
            envelope.recordPlayableRun(practice,now:100)
            XCTAssertEqual(envelope.arcadeRun,existing);XCTAssertNil(envelope.pendingArcadeRound)
            XCTAssertEqual(envelope.firstPlayRun?.effectiveArcadeVariant,variant)
            XCTAssertEqual(envelope.progression.arcadeStats(for:variant),NativeArcadeStats())
            let low=NativeWildRewardPolicy.choose(state:practice,roll:0,plainStarUnlocked:false,nextRoll:{0})
            let high=NativeWildRewardPolicy.choose(state:practice,roll:0.999,plainStarUnlocked:false,nextRoll:{0})
            XCTAssertNotEqual(low,high)
        }
    }
    func testLegacyEnvelopeWithoutCheckpointStillDecodes()throws {
        let original=NativeSaveEnvelope()
        var json=try XCTUnwrap(JSONSerialization.jsonObject(with:JSONEncoder().encode(original)) as? [String:Any])
        json.removeValue(forKey:"firstPlayRun")
        let decoded=try JSONDecoder().decode(NativeSaveEnvelope.self,from:JSONSerialization.data(withJSONObject:json))
        XCTAssertNil(decoded.firstPlayRun);XCTAssertFalse(decoded.progression.firstPlayTutorialComplete)
    }
    func testOrphanSuccessorRunAfterTutorialStartsFreshButRealAttemptResumes() {
        var envelope=NativeSaveEnvelope()
        envelope.progression.firstPlayTutorialComplete=true
        envelope.progression.completedJourneyBoards.insert(1)
        var stale=NativeBoardFactory.make(mode:.journey,board:2)
        stale.moves=49;stale.score=8203
        envelope.journeyRuns[2]=stale;envelope.journeyRunSavedAt[2]=1000
        XCTAssertNil(envelope.resumedRun(mode:.journey,board:2,now:1001))
        envelope.progression.beginAttempt(mode:.journey,board:2,now:1000)
        XCTAssertEqual(envelope.resumedRun(mode:.journey,board:2,now:1001)?.score,8203)
    }
}
