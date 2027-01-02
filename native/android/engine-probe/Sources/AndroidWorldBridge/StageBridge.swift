import Foundation
import StackToSixGameplay
import StackToSixNativeState

private let androidArcadeVariants: [NativeArcadeVariant] = [.endurance, .slowBurn, .pureDice]

/// One opening, owned by the mounted Android Stage. Android never mutates tile values.
private final class StageOpening {
    let engine: NativeGameplayEngine
    let rotations: [Double]
    let entry: [NativeSourceBoardEntryPlan]
    let entryHapticBeats: [Double]
    let entryTiles: [NativeTile]
    let fixture: Int32
    let tutorialRun: Bool
    let restored: Bool
    private let sameBoardResume: Bool
    private let restarting: Bool
    private let arcadeVariant: NativeArcadeVariant?
    private let pendingRound: NativePendingArcadeRound?
    var dragSource: NativeTile?
    private(set) var moveInFlight = false
    private var moveContact = false
    private var ordinaryArrivalOrder: [String] = []
    private var wildArrivals: [String] = []
    private var nextTntImpact = 0
    private var delivery: NativeMeterDropReservation?
    private let reward: NativeWildRewardChoice
    private let store: NativeSaveStore?
    private var envelope: NativeSaveEnvelope
    private var resultCommitted = false
    private var resultNewRecord = false
    private var coinJobs: [String: NativeSourceHUDStarJob] = [:]
    private var entryCommitted = false
    private(set) var retired = false

    init?(columns: Int, seed: UInt64, fixture: Int32, board: Int = 1, store: NativeSaveStore? = nil,
          restarting: Bool = false, arcadeVariant: NativeArcadeVariant? = nil,
          tablet: Bool = false) {
        let mode: NativeRunMode = arcadeVariant == nil ? .journey : .arcade
        guard (0...3).contains(fixture), mode == .arcade || (1...30).contains(board) else { return nil }
        var profile: NativeSaveEnvelope
        do { profile = try store?.load() ?? .init() }
        catch { return nil }
        if let arcadeVariant { profile.activeArcadeVariant = arcadeVariant }
        guard mode == .arcade || fixture != 0 || profile.progression.isPlayable(board: board) else { return nil }
        self.store = store
        envelope = profile
        self.fixture = fixture
        self.restarting = restarting
        tutorialRun = fixture == 0 && !profile.progression.firstPlayTutorialComplete
        self.arcadeVariant = arcadeVariant
        pendingRound = mode == .arcade && !tutorialRun && !restarting ? profile.pendingArcadeRound : nil
        let board = mode == .journey ? board : (tutorialRun || restarting ? 1 : (pendingRound?.round ?? profile.arcadeRun?.board ?? 1))
        var saved = tutorialRun ? profile.firstPlayEntryCheckpoint(mode: mode, board: board, columns: columns)
            : profile.resumedRun(mode: mode, board: board)
        if restarting || pendingRound != nil { saved = nil }
        if let checkpoint = saved, !NativeSourceInitialBoardRecipe.canRestore(checkpoint) {
            saved = nil
        }
        if tutorialRun, saved != nil {
            saved?.generation &+= 1
            saved?.revision &+= 1
            saved?.combo = 0
        }
        restored = saved != nil
        sameBoardResume = restored && (!tutorialRun ||
            (profile.firstPlayRun?.mode == mode && profile.firstPlayRun?.board == board))
        let openingBoard = mode == .arcade && saved == nil && pendingRound == nil ? 1 : board
        let columnCount = saved?.columns ?? columns
        var stream = seed == 0 ? 1 : seed
        func draw() -> Double {
            stream ^= stream << 13
            stream ^= stream >> 7
            stream ^= stream << 17
            return Double(stream >> 11) / 9_007_199_254_740_992
        }
        guard let recipe = NativeSourceInitialBoardRecipe.capture(
            mode: mode, board: openingBoard, columns: columnCount, rows: saved?.rows ?? 9,
            gameplaySeed: tutorialRun && mode == .journey || fixture != 0 ? 1 : max(1, seed),
            tutorialDemo: tutorialRun || fixture != 0,
            arcadeVariant: tutorialRun ? .endurance : (arcadeVariant ?? .endurance), random: draw
        ) else { return nil }
        let choice: NativeWildRewardChoice
        if mode == .arcade {
            choice = NativeTutorialRules.arcadeReward(roll: draw())
        } else {
            guard let authoredReward = NativeJourneyContent.unlockReward(board: board)
                ?? NativeJourneyContent.reward(board: board, wildSpawnCount: 0, roll: 0) else { return nil }
            choice = NativeWildRewardChoice(authoredReward.archetype, variant: authoredReward.variant)
        }
        reward = choice
        var state = saved ?? recipe.state
        if let arcadeVariant {
            state.arcadeVariant = tutorialRun ? .endurance : arcadeVariant
            if let pendingRound {
                state.score = pendingRound.score
                state.longestCombo = pendingRound.longestCombo ?? 0
                state.lastSpecialMergeWorld = pendingRound.lastSpecialMergeWorld
                state.lastWildDropType = pendingRound.lastWildDropType
                state.wildDropTypeStreak = pendingRound.wildDropTypeStreak ?? 0
                state.wildMeter = arcadeVariant.carriesMeterBetweenStages ? (pendingRound.meterProgress ?? 0.25) : 0
            }
            if restored, let tutorial = state.tutorial, !tutorial.done {
                if tutorial.guideCompleted || tutorial.step == .special {
                    state.wildMeter = 0
                } else if tutorial.step == .freePlay && tutorial.specialBarAcknowledged == true {
                    state.wildMeter = 1
                }
            }
            state.bestScore = profile.progression.arcadeRecords(for: arcadeVariant).highScore
        } else {
            state.bestScore = profile.progression.boardStats[board]?.highScore ?? 0
        }
        if restored, let tutorial = state.tutorial, tutorial.active, tutorial.step == .freePlay,
           tutorial.specialBarSuccessfulActions != nil, !state.tiles.contains(where: { $0.isWild && !$0.pendingRemoval }) {
            state.tutorial?.waitingForWild = false
        }
        if fixture == 3 {
            let variants = NativeSpecialDiceRegistry.variants.values.sorted { $0.id < $1.id }
            let wilds = NativeWildArchetype.allCases.map { NativeWildRewardChoice($0) }
                + variants.map { NativeWildRewardChoice($0.archetype, variant: $0.id) }
            guard state.tiles.count >= wilds.count * 2 else { return nil }
            for index in state.tiles.indices {
                let old = state.tiles[index]
                let wild = index.isMultiple(of: 2) && index / 2 < wilds.count ? wilds[index / 2] : nil
                let ordinaryValue = index % 4 == 1 ? (index / 4) % 5 + 1 : 0
                let value = wild == nil ? ordinaryValue : 6
                state.tiles[index] = NativeTile(
                    id: old.id, cell: old.cell, value: value,
                    archetype: wild?.archetype, variant: wild?.variant, locked: value == 0
                )
            }
            state.tutorial = nil
        } else if fixture != 0 {
            let woodRows: [[(Int, Int)]] = [[(1,5)], [(4,2)], [(2,1)], [(0,2),(2,3),(4,2)],
                [(1,1),(3,5)], [(1,5)], [(1,3),(3,1)], [(0,1),(3,4)], [(0,2)]]
            let columnsOffset = (columns - 5) / 2
            for index in state.tiles.indices {
                let cell = state.tiles[index].cell
                let column = cell.column - columnsOffset
                let woodValue = woodRows[cell.row].first { $0.0 == column }?.1 ?? 0
                state.tiles[index].value = fixture == 1 ? woodValue
                    : cell.row == 4 && column == 1 ? 4 : cell.row == 5 && column == 3 ? 2 : 0
                state.tiles[index].locked = false
            }
            state.tutorial = nil
            state.moves = 49
            if fixture == 1 {
                state.mode = .arcade
                state.arcadeVariant = .endurance
                state.wildMeter = 0.99
            }
        }
        let progression = profile.progression
        engine = NativeGameplayEngine(state: state, rewardPicker: { state, roll, nextRoll in
            if fixture != 0 { return choice }
            return NativeWildRewardPolicy.choose(state: state, roll: roll,
                plainStarUnlocked: progression.hasUnlockedWildStar,
                mushroomUnlocked: progression.unlockedSpecialDice.contains("mushroom") ||
                    progression.announcedJourneyDice.contains("mushroom"),
                unlockedJourneyDice: progression.announcedJourneyDice, nextRoll: nextRoll)
        }, wildMeterChargeScale: tablet ? 0.70 : 1)
        if fixture == 0 {
            engine.comboHUDCoinRewardsEnabled = true
            engine.comboWindowExtension = 1.5
            engine.wildComboWindowExtension = 1
            engine.comboSpeedBonusEnabled = true
        }
        entryTiles = recipe.holders.map { holder in
            state.tile(at: holder.cell) ?? NativeTile(id: holder.tileID, cell: holder.cell, value: 0, locked: true)
        }
        rotations = recipe.holders.map(\.rotation)
        // Preserve the release opening-face draws before the entry motion stream.
        for _ in recipe.openings { _ = draw() }
        let positions = recipe.holders.map { CGPoint(x: $0.cell.column * 148 + 64, y: $0.cell.row * 148 + 64) }
        guard let entry = NativeSourceBoardEntryPlan.make(positions: positions, maxOffset: 128 * 0.42, random: draw)
        else { return nil }
        self.entry = entry
        entryHapticBeats = NativeSourceBoardEntryPlan.haptics(entry)
        engine.sourceTutorialDemoActivationEnabled = true
        engine.stagedOrdinaryMoves = true
        engine.stagedDirectWildMoves = true
        engine.stagedTntActivation = true
        engine.completesTutorialAtStagedSpecialCommit = mode == .arcade
        engine.sourceOrdinaryStackFacesEnabled = true
        engine.stagedMeterDrops = true
        engine.stagedMeterOpen = true
        // A stopped board cannot turn unfinished visual flights into points.
        engine.sourceHUDStarJobsEnabled = true
    }

    func activate() -> Bool {
        guard !entryCommitted else { return true }
        if fixture == 0, tutorialRun, !restored {
            guard let receipt = engine.beginSourceTutorialDemoActivation(),
                  engine.commitSourceTutorialDemoPreparation(receiptID: receipt.id, generation: receipt.generation).accepted
            else { return false }
            guard engine.beginTutorialSpecialBarInterval().accepted else { return false }
        }
        if tutorialRun { engine.configureTutorialReward(reward) }
        if !sameBoardResume, let store {
            var next = envelope
            let state = engine.state
            if let arcadeVariant {
                if !tutorialRun {
                    if restarting || pendingRound == nil {
                        next.arcadeRun = nil
                        next.arcadeRunSavedAt = nil
                        next.pendingArcadeRound = nil
                    }
                    next.progression.beginAttempt(mode: .arcade, board: state.board, arcadeVariant: arcadeVariant)
                }
            } else {
                if restarting {
                    next.journeyRuns.removeValue(forKey: state.board)
                    next.journeyRunSavedAt.removeValue(forKey: state.board)
                }
                next.progression.beginAttempt(mode: .journey, board: state.board)
                next.progression.markViewed(board: state.board)
            }
            next.savedAt = Date().timeIntervalSince1970
            do { try store.save(next); envelope = next }
            catch { return false }
        }
        entryCommitted = true
        settleTutorialResolution()
        if engine.state.terminal != nil { _ = commitResult() }
        return true
    }

    func checkpoint(savedAtSuspension: Bool = false) {
        let state = engine.state
        guard let store, entryCommitted, !moveInFlight, !engine.isDragging,
              (engine.pendingOrdinaryPostchecks.isEmpty || savedAtSuspension),
              state.terminal == nil, engine.pendingMeterOpen == nil,
              delivery == nil, NativeSaveEnvelope.isCoherentRun(state) else { return }
        var next = envelope
        for id in state.earnedJourneyDice ?? [] { _ = next.progression.announceJourneyDie(id, board: state.board) }
        if state.mode == .arcade, !tutorialRun, !NativeSaveEnvelope.hasRecordedMove(state),
           state.wildSpawnCount == 0, next.pendingArcadeRound == pendingRound, pendingRound != nil {
            return
        }
        next.recordPlayableRun(state, now: Date().timeIntervalSince1970)
        do { try store.save(next); envelope = next }
        catch { /* The last coherent on-disk checkpoint remains authoritative. */ }
    }

    private var resultArcadeReached: Bool {
        let state = engine.state
        return arcadeVariant != nil && !tutorialRun && state.board > 1 && state.terminal?.kind == .fail
    }

    private var resultAwardsBonus: Bool {
        let clean = engine.state.terminal?.kind == .complete
        return resultArcadeReached || (clean && (arcadeVariant == nil || tutorialRun))
    }

    private var resultEfficiency: Int {
        resultAwardsBonus ? NativeRewardMath.cleanEfficiencyBonus(state: engine.state) : 0
    }

    private var resultCombo: Int {
        resultAwardsBonus ? engine.state.earnedComboBonus : 0
    }

    private var resultScore: Int {
        NativeRewardMath.finalScore(currentScore: engine.state.score, comboBonus: resultCombo,
                                    efficiencyBonus: resultEfficiency)
    }

    private var resultFirstClear: Bool?

    func commitResult() -> Bool {
        guard !resultCommitted else { return true }
        guard let terminal = engine.state.terminal, !moveInFlight,
              engine.pendingHUDStars.isEmpty else { return false }
        let state = engine.state
        let clean = terminal.kind == .complete
        resultFirstClear = state.mode == .journey && clean && !envelope.progression.completedJourneyBoards.contains(state.board)
        guard let store else { return true }
        var next = envelope
        let completedTutorial = next.completeFirstPlayTutorial(on: state, clean: clean)
        if let arcadeVariant {
            if !tutorialRun {
                let previousBest = next.progression.arcadeRecords(for: arcadeVariant).highScore
                resultNewRecord = resultArcadeReached && resultScore > previousBest
                next.progression.finishAttempt(mode: .arcade, board: state.board, score: resultScore,
                    longestCombo: state.longestCombo, cubesCracked: state.cubesCracked, clean: clean,
                    arcadeVariant: arcadeVariant)
                next.arcadeRun = nil
                next.arcadeRunSavedAt = nil
                next.pendingArcadeRound = nil
                if clean {
                    let carried = arcadeVariant.carriesMeterBetweenStages ? (engine.nextArcadeStageMeter ?? state.wildMeter) : nil
                    next.pendingArcadeRound = .init(
                        round: state.board + 1, score: resultScore, ownerID: "android-\(state.board)-\(state.generation)-\(state.revision)",
                        meterProgress: carried, lastSpecialMergeWorld: state.lastSpecialMergeWorld,
                        meterBeforeFinalGain: carried.map { _ in state.wildMeter }, longestCombo: state.longestCombo,
                        lastWildDropType: state.lastWildDropType, wildDropTypeStreak: state.wildDropTypeStreak)
                }
            }
            next.savedAt = Date().timeIntervalSince1970
            do { try store.save(next); envelope = next; resultCommitted = true; return true }
            catch { return false }
        }
        next.progression.finishAttempt(mode: .journey, board: state.board, score: resultScore,
                                       longestCombo: state.longestCombo, cubesCracked: state.cubesCracked, clean: clean)
        if clean {
            next.progression.journeyIntroSeen = true
            if state.board == 2, !envelope.progression.completedJourneyBoards.contains(2) {
                next.progression.unlockedSpecialDice.insert("flower")
            }
        }
        for id in state.earnedJourneyDice ?? [] { _ = next.progression.announceJourneyDie(id, board: state.board) }
        next.journeyRuns.removeValue(forKey: state.board)
        next.journeyRunSavedAt.removeValue(forKey: state.board)
        if next.firstPlayRun?.board == state.board { next.firstPlayRun = nil }
        if completedTutorial, state.board % 10 != 0 {
            next.journeyRuns.removeValue(forKey: state.board + 1)
            next.journeyRunSavedAt.removeValue(forKey: state.board + 1)
        }
        next.savedAt = Date().timeIntervalSince1970
        do { try store.save(next); envelope = next; resultCommitted = true; return true }
        catch { return false }
    }

    func releaseDrop(target: NativeCell?, finger: Int, now: Double) -> Bool {
        guard !moveInFlight else { return false }
        let result = engine.drop(target: target, pointerID: finger, now: now)
        if result.accepted {
            moveInFlight = true
            moveContact = false
            wildArrivals = []
            nextTntImpact = 0
        } else {
            finishMoveBoundary()
        }
        return result.accepted
    }

    /// The board keeps its donor and receiver in their old poses before this
    /// callback. Only their actual contact may deliver the captured face.
    func contact() -> Bool {
        guard moveInFlight, !moveContact else { return false }
        if let wild = engine.pendingDirectWild {
            let result = engine.commitDirectWildGameplay(transactionID: wild.id)
            guard result.accepted else { return false }
            wildArrivals = result.events.filter { $0.kind == .spawned }.flatMap(\.tileIDs)
        } else if let special = engine.pendingSpecial {
            if special.archetype == .tnt {
                let activation = engine.commitSpecialActivation(transactionID: special.id)
                guard activation.accepted else { return false }
                wildArrivals = activation.events.filter { $0.kind == .spawned }.flatMap(\.tileIDs)
            } else {
                let result = engine.commitSpecialBoard(transactionID: special.id)
                guard result.accepted else { return false }
                wildArrivals = result.events.filter { $0.kind == .spawned }.flatMap(\.tileIDs)
            }
        } else if let plan = engine.pendingOrdinaryStack,
           let face = engine.pendingSourceOrdinaryStackFaces.first(where: { $0.ordinaryMoveID == plan.id }) {
            guard engine.commitSourceOrdinaryStackFace(receiptID: face.id, generation: plan.generation).accepted,
                  engine.finishOrdinaryStackAbsorb(receiptID: plan.id, generation: plan.generation).accepted else { return false }
        } else if let plan = engine.pendingOrdinarySix {
            let result = engine.commitOrdinarySix(receiptID: plan.id, generation: plan.generation)
            guard result.accepted else { return false }
            ordinaryArrivalOrder = result.events.filter { $0.kind == .spawned }.flatMap(\.tileIDs)
        } else {
            return false
        }
        registerCoinJobs()
        moveContact = true
        return true
    }

    func tntImpact(index: Int, cell: NativeCell) -> Bool {
        guard moveContact, let plan = engine.pendingSpecial, plan.archetype == .tnt,
              index == nextTntImpact, plan.targets.indices.contains(index),
              plan.targets[index].cell == cell else { return false }
        let hit = engine.commitSpecialImpact(transactionID: plan.id, tileID: plan.targets[index].id)
        guard hit.accepted else { return false }
        nextTntImpact += 1
        registerCoinJobs()
        return true
    }

    func reserveTntImpacts() -> Bool {
        guard moveContact, let plan = engine.pendingSpecial, plan.archetype == .tnt,
              engine.reserveTntTargets(transactionID: plan.id).accepted else { return false }
        registerCoinJobs()
        return true
    }

    func tntMeterArrival(index: Int) -> Bool {
        guard moveContact, let receipt = engine.pendingMeterRewards.first(where: { $0.impactIndex == index }),
              receipt.transactionID == engine.pendingSpecial?.id else { return false }
        return engine.commitMeterReward(receiptID: receipt.id, generation: receipt.generation).accepted
    }

    func laserLayout(width: Double, height: Double, left: Double, top: Double, pitch: Double) -> UnsafeMutablePointer<CChar>? {
        guard width > 0, height > 0, pitch > 0,
              [width, height, left, top, pitch].allSatisfy(\.isFinite),
              let plan = engine.pendingSpecial, plan.variant == "laser-gun" else { return nil }
        let shots = engine.pendingLaserShots
        let viewport = CGSize(width: width, height: height)
        var leftPositions = NativeLaserGunGeometry.sidePositions(count: shots.filter { $0.shooter == .left }.count,
                                                                height: height, side: .left)
        var rightPositions = NativeLaserGunGeometry.sidePositions(count: shots.filter { $0.shooter == .right }.count,
                                                                 height: height, side: .right)
        var layout: [[Double]] = []
        for (index, shot) in shots.enumerated() {
            guard let target = plan.targets.first(where: { $0.id == shot.tileID }) else { return nil }
            let point = CGPoint(x: left + pitch * Double(target.cell.column), y: top + pitch * Double(target.cell.row))
            let leftShooter = shot.shooter == .left
            let nominal = leftShooter ? leftPositions.removeFirst() : rightPositions.removeFirst()
            let pose = NativeLaserGunGeometry.solve(side: shot.shooter, target: point, viewport: viewport,
                                                   scale: [1, 0.875, 0.75][index % 3], nominalY: nominal)
            layout.append([leftShooter ? 1 : 0, pose.center.x, pose.center.y, pose.aim, pose.scale,
                           pose.width, pose.offscreen, point.x, point.y])
        }
        guard let data = try? JSONEncoder().encode(layout) else { return nil }
        return strdup(String(decoding: data, as: UTF8.self))
    }

    private func registerCoinJobs() {
        let captured = engine.pendingHUDStars.filter { coinJobs[$0.id] == nil }
        let batches = Dictionary(grouping: captured) { $0.id.dropLast(2) }
        for group in batches.values {
            guard let job = engine.registerSourceHUDStarJob(receiptIDs: group.map(\.id),
                generation: engine.state.generation) else { continue }
            for receipt in group { coinJobs[receipt.id] = job }
        }
    }

    private func retireCoinJobs() {
        for job in coinJobs.values {
            _ = engine.retireSourceHUDStarJob(job: job)
        }
        coinJobs.removeAll()
    }

    func coinArrived(_ id: String) -> Int32 {
        guard !retired, let job = coinJobs[id],
              engine.commitSourceHUDStarArrival(job: job, receiptID: id).accepted else { return -1 }
        coinJobs.removeValue(forKey: id)
        if !coinJobs.values.contains(job) { _ = engine.retireSourceHUDStarJob(job: job) }
        if coinJobs.isEmpty { finishMoveBoundary() }
        return Int32(engine.state.score)
    }

    /// Each stack's postcheck outlives its absorb and can finish during a new drag.
    /// The caller delivers these in order after the captured Source wait.
    func postcheck() -> Bool {
        guard let receipt = engine.pendingOrdinaryPostchecks.first,
              engine.commitOrdinaryPostcheck(receiptID: receipt.id, generation: receipt.generation).accepted
        else { return false }
        finishMoveBoundary()
        return true
    }

    func settle() -> Bool {
        guard moveContact else { return false }
        if let plan = engine.pendingSpecial, plan.archetype == .tnt {
            guard nextTntImpact == plan.targets.count, engine.pendingMeterRewards.isEmpty,
                  engine.commitSpecialBoard(transactionID: plan.id).accepted else { return false }
        }
        if let plan = engine.pendingOrdinarySix {
            for tileID in ordinaryArrivalOrder {
                guard engine.commitOrdinarySpawnArrival(receiptID: plan.id, generation: plan.generation,
                                                        tileID: tileID).accepted else { return false }
            }
            guard engine.releaseOrdinarySixHandoff(receiptID: plan.id, generation: plan.generation).accepted else { return false }
        }
        if let wild = engine.pendingDirectWild {
            guard engine.releaseDirectWildPresentation(transactionID: wild.id, generation: wild.generation).accepted else { return false }
        }
        for receipt in engine.pendingMeterRewards {
            guard engine.commitMeterReward(receiptID: receipt.id, generation: receipt.generation).accepted else { return false }
        }
        ordinaryArrivalOrder = []
        wildArrivals = []
        moveContact = false
        moveInFlight = false
        finishMoveBoundary()
        return true
    }

    func cancelDrag() {
        dragSource = nil
        engine.cancelDrag()
        finishMoveBoundary()
    }

    func retireForExit() {
        guard !retired else { return }
        retired = true
        guard entryCommitted, moveInFlight || engine.isDragging || !engine.pendingOrdinaryPostchecks.isEmpty
                || !coinJobs.isEmpty else { return }
        if moveInFlight, !moveContact, engine.pendingOrdinaryStack != nil {
            _ = contact()
        }
        dragSource = nil
        // The release cancels an interrupted wall wait without debiting a move.
        // Keep the accepted face and use the same canonical interruption for its other owners.
        engine.cancelForBackground()
        registerCoinJobs()
        retireCoinJobs()
        moveInFlight = false
        moveContact = false
        if engine.state.terminal != nil { _ = commitResult() }
        else { checkpoint() }
    }

    private func finishMoveBoundary() {
        guard entryCommitted, !moveInFlight, !engine.isDragging, engine.pendingOrdinaryPostchecks.isEmpty else { return }
        settleTutorialResolution()
        if engine.state.terminal?.kind == .fail { retireCoinJobs() }
        if engine.state.terminal != nil { _ = commitResult() }
        else { checkpoint() }
    }

    func settleTutorialResolution() {
        let resolution = engine.resolve()
        if resolution.reason == "tutorial_final_chance_pending" {
            _ = engine.claimTutorialFinalChance()
        } else if resolution.reason == "wild_continuation_pending",
                  engine.state.tutorial?.active != true, engine.pendingMeterOpen == nil {
            _ = engine.claimMeterReward()
        } else if let signature = engine.beginNoMovesConfirmation() {
            _ = engine.confirmNoMoves(signature: signature, generation: engine.state.generation)
        }
    }

    func openBackpack() -> Bool {
        // Arcade does not admit a meter claim until dismissal requests its one
        // practice Special, even though its visible bar has already filled.
        guard delivery == nil, NativeWildMeterRules.isReady(engine.state.wildMeter),
              let tutorial = engine.state.tutorial, tutorial.active, tutorial.specialBarAcknowledged == true,
              engine.dismissTutorialFreePlayGuide().accepted,
              engine.claimMeterReward().accepted else { return false }
        return prepareMeterReward()
    }

    func prepareMeterReward() -> Bool {
        guard delivery == nil, let request = engine.pendingMeterOpen,
              engine.completeMeterOpen(id: request.id, generation: request.generation,
                                       receipt: .created(tileID: request.expectedHolderID ?? request.tile.id)).accepted,
              let reservation = engine.meterDropReservations.values.first,
              engine.applyMeterDropReceipt(id: reservation.id, generation: reservation.generation,
                                           receipt: .assetsPrepared).accepted else { return false }
        delivery = reservation
        return true
    }

    func landBackpackReward() -> Bool {
        guard let delivery else { return false }
        for receipt: NativeMeterDropReceipt in [.revealed, .impact, .boardFallbackRestored,
                         .selectedWarmupCompleted, .dropPromiseCompleted, .wallHandoffUnlocked] {
            guard engine.applyMeterDropReceipt(id: delivery.id, generation: delivery.generation,
                                               receipt: receipt).accepted else { return false }
        }
        self.delivery = nil
        finishMoveBoundary()
        return true
    }

    private var backpackProgression: NativeProgressionState {
        let board = engine.state
        var progression = envelope.progression
        // Isolated tutorial replays still own their landed die without a store.
        for id in board.earnedJourneyDice ?? [] { _ = progression.announceJourneyDie(id, board: board.board) }
        return progression
    }

    private var hasUnreadBackpackDie: Bool {
        guard arcadeVariant == nil else { return false }
        let world = NativeJourneyContent.worldRewardPool(board: engine.state.board)
        return !backpackProgression.unreadJourneyDice.isDisjoint(with: world)
    }

    private func backpackSection(_ progression: NativeProgressionState) -> NativeBackpackCatalog.Section? {
        NativeBackpackCatalog.sections(progression).first {
            $0.dice.contains { ($0.board - 1) / 10 == (engine.state.board - 1) / 10 }
        }
    }

    func projectBackpack() -> UnsafeMutablePointer<CChar>? {
        if arcadeVariant != nil { return projectBox(envelope.progression) }
        guard let section = backpackSection(backpackProgression) else { return nil }
        return projectCollection(section.dice, unlocked: section.unlocked, unread: section.unread)
    }

    func readBackpackDie(_ id: String) -> Bool {
        guard arcadeVariant == nil else { return false }
        let progression = backpackProgression
        guard backpackSection(progression)?.unread.contains(id) == true else { return false }
        var next = envelope
        next.progression = progression
        next.progression.readJourneyDie(id)
        next.savedAt = Date().timeIntervalSince1970
        do {
            try store?.save(next)
            // Future board checkpoints inherit the read receipt.
            envelope = next
            return true
        } catch { return false }
    }

    func projectHistory(combo: Bool) -> UnsafeMutablePointer<CChar>? {
        struct History: Encodable {
            let current: Int
            let subtitle: String?
            let currentRounds: Int?
            let points: [NativeJourneyStatPoint]
        }
        let state = engine.state
        guard state.terminal == nil,
              state.tutorial?.shouldLockHUD != true || state.tutorial?.encouragementAcknowledged == true else { return nil }
        let points: [NativeJourneyStatPoint]
        if let arcadeVariant {
            let records = envelope.progression.arcadeRecords(for: arcadeVariant)
            let saved = combo ? (records.completedComboHistory ?? [])
                : (records.scoreHistory ?? (records.highScore > 0 ? [.init(value: records.highScore, date: nil)] : []))
            let ordered = saved.sorted { lhs, rhs in
                lhs.value == rhs.value ? (lhs.date ?? 0) > (rhs.date ?? 0) : lhs.value > rhs.value
            }
            points = Array(ordered.prefix(2))
        } else if combo {
            let board = envelope.progression.boardStats[state.board] ?? NativeBoardStats()
            let saved = board.comboHistory ?? (board.longestCombo > 0 ? [.init(value: board.longestCombo, date: nil)] : [])
            points = Array(saved.sorted {
                $0.value != $1.value ? $0.value > $1.value : ($0.date ?? 0) > ($1.date ?? 0)
            }.prefix(2))
        } else {
            points = envelope.progression.latestJourneyResults(limit: 3).map(\.point)
        }
        guard let data = try? JSONEncoder().encode(History(current: combo ? state.combo : state.score, subtitle: arcadeVariant?.title,
                currentRounds: arcadeVariant != nil && !combo ? max(0, state.board - 1) : nil, points: points))
        else { return nil }
        return strdup(String(decoding: data, as: UTF8.self))
    }

    func project() -> UnsafeMutablePointer<CChar>? {
        struct Coin: Encodable {
            let id: String
            let origin: NativeCell
            let ordinal: Int
            let gentleLaunch: Bool
        }
        struct Snapshot: Encodable {
            let state: NativeBoardState
            let rotations: [Double]
            let entrySeconds: Double
            let entryHapticBeats: [Double]
            let ordinaryArrivals: [String]
            let deliveryCell: NativeCell?
            let deliveryArchetype: String?
            let deliveryVariant: String?
            let meterOpenPending: Bool
            let idleHintEligible: Bool
            let specialGuideTarget: String?
            let specialTargets: [String]?
            let specialVariant: String?
            let specialArchetype: String?
            let ordinarySixFinal: Bool
            let finalWildArchetype: String?
            let finalWildVariant: String?
            let directWildArchetype: String?
            let directWildVariant: String?
            let tutorialRun: Bool
            let comboExpirationDeadline: Double?
            let backpackUnread: Bool
            let restored: Bool
            let arcadeVariant: Int?
            let carriesArcadeMeter: Bool
            let resultScore: Int
            let resultEfficiency: Int
            let resultCombo: Int
            let resultStars: Int
            let resultArcadeReached: Bool
            let roundsWon: Int
            let resultNewRecord: Bool
            let resultPresentationReady: Bool
            let coins: [Coin]
            let resultContinue: Bool
            let resultReward: String?
            let resultRewardName: String?
            let resultRewardStars: Int
            let nextBoard: Int?
        }
        let tutorial = engine.state.tutorial
        let guideTarget: String?
        if tutorial?.active == true && tutorial?.step == .special {
            let state = engine.state
            let preferred = NativeTutorialRules.sourceFourthTarget(state: state, wildID: tutorial?.wildTileID)?.id
            let playable = state.activeTiles.filter { NativeTutorialRules.isSpecialTarget($0, rows: state.rows) }
            guideTarget = playable.contains(where: { $0.id == preferred }) ? preferred : playable.first?.id
        } else {
            guideTarget = nil
        }
        let finalWild = engine.pendingDirectWild.flatMap { $0.isFinal ? $0 : nil }
        let rewardStars = resultFirstClear == true ? max(
            envelope.progression.journeyStars(board: engine.state.board),
            NativeJourneyContent.earnedStars(score: resultScore, board: engine.state.board)
        ) : 0
        guard let data = try? JSONEncoder().encode(Snapshot(state: engine.state, rotations: rotations, entrySeconds: (entry.map(\.end).max() ?? 0) + 0.03, entryHapticBeats: entryHapticBeats, ordinaryArrivals: ordinaryArrivalOrder + wildArrivals,
                                                            deliveryCell: delivery?.cell,
                                                            deliveryArchetype: delivery?.archetype.rawValue,
                                                            deliveryVariant: delivery?.variant,
                                                            meterOpenPending: engine.pendingMeterOpen != nil,
                                                            idleHintEligible: !engine.navigationLocked && !engine.flags.busyEnding &&
                                                                NativeSourceEndgameChecker.idleHintEligible(state: engine.state, runtime: [:]),
                                                            specialGuideTarget: guideTarget,
                                                            specialTargets: engine.pendingSpecial?.targets.map(\.id),
                                                            specialVariant: engine.pendingSpecial?.variant,
                                                            specialArchetype: engine.pendingSpecial?.archetype.rawValue,
                                                            ordinarySixFinal: engine.pendingOrdinarySix?.isFinal == true,
                                                            finalWildArchetype: finalWild?.archetype.rawValue,
                                                            finalWildVariant: finalWild?.variant,
                                                            directWildArchetype: engine.pendingDirectWild?.archetype.rawValue,
                                                            directWildVariant: engine.pendingDirectWild?.variant,
                                                            tutorialRun: tutorialRun,
                                                            comboExpirationDeadline: engine.comboExpirationDeadline,
                                                            backpackUnread: hasUnreadBackpackDie,
                                                            restored: restored,
                                                            arcadeVariant: arcadeVariant.flatMap { androidArcadeVariants.firstIndex(of: $0) },
                                                            carriesArcadeMeter: pendingRound?.meterProgress != nil,
                                                            resultScore: resultScore,
                                                            resultEfficiency: resultEfficiency,
                                                            resultCombo: resultCombo,
                                                            resultStars: resultAwardsBonus
                                                                ? NativeJourneyContent.earnedStars(score: resultScore, board: engine.state.board) : 0,
                                                            resultArcadeReached: resultArcadeReached,
                                                            roundsWon: arcadeVariant == nil || tutorialRun ? 0 : engine.state.board - 1,
                                                            resultNewRecord: resultNewRecord,
                                                            resultPresentationReady: !moveInFlight && engine.pendingHUDStars.isEmpty,
                                                            coins: engine.pendingHUDStars.filter { coinJobs[$0.id] != nil }.map {
                                                                Coin(id: $0.id, origin: $0.origin, ordinal: $0.ordinal,
                                                                     gentleLaunch: $0.archetype == .tnt)
                                                            },
                                                            resultContinue: arcadeVariant != nil ? (!tutorialRun && resultCommitted && envelope.pendingArcadeRound != nil)
                                                                : (resultFirstClear == true && !tutorialRun && engine.state.board % 10 != 0),
                                                            resultReward: resultFirstClear == true
                                                                ? NativeJourneyContent.cardAsset(board: engine.state.board, stars: rewardStars, doubleDensity: true) : nil,
                                                            resultRewardName: resultFirstClear == true
                                                                ? NativeJourneyContent.cardName(board: engine.state.board) : nil,
                                                            resultRewardStars: rewardStars,
                                                            nextBoard: arcadeVariant != nil ? (resultCommitted && !tutorialRun ? envelope.pendingArcadeRound?.round : nil)
                                                                : (resultCommitted && engine.state.terminal?.kind == .complete
                                                                && engine.state.board % 10 != 0
                                                                && envelope.progression.isPlayable(board: engine.state.board + 1)
                                                                ? engine.state.board + 1 : nil))) else { return nil }
        return strdup(String(decoding: data, as: UTF8.self))
    }
}

private func projectCollection(_ dice: [NativeBackpackCatalog.Die], unlocked: Set<String>,
                               unread: Set<String> = [], catalogTotal: Int? = nil) -> UnsafeMutablePointer<CChar>? {
    struct Card: Encodable {
        let id: String
        let title: String
        let copy: String
        let artwork: String
        let unlocked: Bool
        let unread: Bool
        let world: Int
    }
    let cards = dice.map { die in
        let artwork: String
        switch die.id {
        case "wild-star": artwork = "assets/wild.png"
        case "wild-juice": artwork = "assets/wild-juice.png"
        case "wild-magnet": artwork = "assets/wild-magnet.png"
        case "tnt": artwork = "assets/shop/explosion pack/tnt.png"
        case "barell": artwork = "assets/shop/barell/barell.png"
        case "kanta": artwork = "assets/shop/kanta/kanta.png"
        default: artwork = NativeSpecialDiceRegistry.variants[die.id]?.texture ?? ""
        }
        return Card(id: die.id, title: die.title, copy: die.copy, artwork: artwork,
                    unlocked: unlocked.contains(die.id), unread: unread.contains(die.id),
                    world: die.board == 0 ? 0 : (die.board - 1) / 10 + 1)
    }
    struct BoxCatalog: Encodable {
        let items: [Card]
        let total: Int
    }
    let encoder = JSONEncoder()
    let data: Data?
    if let catalogTotal {
        data = try? encoder.encode(BoxCatalog(items: cards, total: catalogTotal))
    } else {
        data = try? encoder.encode(cards)
    }
    guard let data else { return nil }
    return strdup(String(decoding: data, as: UTF8.self))
}

private func projectBox(_ progression: NativeProgressionState, includesCatalogTotal: Bool = false) -> UnsafeMutablePointer<CChar>? {
    let dice = NativeBackpackCatalog.box(progression)
    let total = includesCatalogTotal ? NativeArcadeBoxContent.baseIDs.count + NativeArcadeBoxContent.journeyIDs.count : nil
    return projectCollection(dice, unlocked: Set(dice.map(\.id)), catalogTotal: total)
}

@_cdecl("sts_android_journey_backpack")
public func projectJourneyBackpack(_ directory: UnsafePointer<CChar>?, _ world: Int32) -> UnsafeMutablePointer<CChar>? {
    guard let directory, (0...3).contains(world) else { return nil }
    let store = NativeSaveStore(directory: URL(fileURLWithPath: String(cString: directory), isDirectory: true))
    guard let profile = try? (store.load() ?? NativeSaveEnvelope()) else { return nil }
    let sections = NativeBackpackCatalog.sections(profile.progression, prioritizingWorld: world == 0 ? nil : Int(world))
    return projectCollection(sections.flatMap(\.dice), unlocked: Set(sections.flatMap(\.unlocked)),
                             unread: Set(sections.flatMap(\.unread)))
}

@_cdecl("sts_android_journey_backpack_read")
public func markJourneyBackpackRead(_ directory: UnsafePointer<CChar>?, _ idsJSON: UnsafePointer<CChar>?) -> Int32 {
    guard let directory, let idsJSON,
          let ids = try? JSONDecoder().decode([String].self, from: Data(String(cString: idsJSON).utf8)) else { return 0 }
    let store = NativeSaveStore(directory: URL(fileURLWithPath: String(cString: directory), isDirectory: true))
    guard var profile = try? (store.load() ?? NativeSaveEnvelope()) else { return 0 }
    let visibleUnread = profile.progression.unreadJourneyDice.intersection(ids)
    guard !visibleUnread.isEmpty else { return 1 }
    for id in visibleUnread { profile.progression.readJourneyDie(id) }
    profile.savedAt = Date().timeIntervalSince1970
    do { try store.save(profile); return 1 }
    catch { return 0 }
}

@_cdecl("sts_android_arcade_box")
public func projectArcadeBox(_ directory: UnsafePointer<CChar>?) -> UnsafeMutablePointer<CChar>? {
    guard let directory else { return nil }
    let store = NativeSaveStore(directory: URL(fileURLWithPath: String(cString: directory), isDirectory: true))
    guard let profile = try? (store.load() ?? NativeSaveEnvelope()) else { return nil }
    return projectBox(profile.progression, includesCatalogTotal: true)
}

@_cdecl("sts_stage_create")
public func createStage(_ columns: Int32, _ seed: UInt64, _ fixture: Int32) -> UnsafeMutableRawPointer? {
    guard let opening = StageOpening(columns: Int(columns), seed: seed, fixture: fixture) else { return nil }
    return Unmanaged.passRetained(opening).toOpaque()
}

@_cdecl("sts_journey_stage_create")
public func createJourneyStage(_ columns: Int32, _ seed: UInt64, _ fixture: Int32,
                               _ board: Int32, _ directory: UnsafePointer<CChar>?, _ restarting: Int32 = 0,
                               _ tablet: Int32 = 0) -> UnsafeMutableRawPointer? {
    let store = directory.map { NativeSaveStore(directory: URL(fileURLWithPath: String(cString: $0), isDirectory: true)) }
    guard let stage = StageOpening(columns: Int(columns), seed: seed, fixture: fixture,
                                    board: Int(board), store: store, restarting: restarting != 0, tablet: tablet != 0) else { return nil }
    return Unmanaged.passRetained(stage).toOpaque()
}

@_cdecl("sts_arcade_stage_create")
public func createArcadeStage(_ columns: Int32, _ seed: UInt64, _ variant: Int32,
                              _ directory: UnsafePointer<CChar>?, _ restarting: Int32,
                              _ tablet: Int32) -> UnsafeMutableRawPointer? {
    guard androidArcadeVariants.indices.contains(Int(variant)), let directory else { return nil }
    let store = NativeSaveStore(directory: URL(fileURLWithPath: String(cString: directory), isDirectory: true))
    guard let stage = StageOpening(columns: Int(columns), seed: seed, fixture: 0, store: store,
                                   restarting: restarting != 0, arcadeVariant: androidArcadeVariants[Int(variant)],
                                   tablet: tablet != 0) else { return nil }
    return Unmanaged.passRetained(stage).toOpaque()
}

@_cdecl("sts_android_arcade_card")
public func projectArcadeCard(_ variant: Int32, _ directory: UnsafePointer<CChar>?) -> UnsafeMutablePointer<CChar>? {
    guard androidArcadeVariants.indices.contains(Int(variant)), let directory else { return nil }
    let store = NativeSaveStore(directory: URL(fileURLWithPath: String(cString: directory), isDirectory: true))
    guard var envelope = try? (store.load() ?? NativeSaveEnvelope()) else { return nil }
    let variant = androidArcadeVariants[Int(variant)]
    envelope.activeArcadeVariant = variant
    let records = envelope.progression.arcadeRecords(for: variant)
    struct Card: Encodable {
        let continueAvailable: Bool
        let points: [NativeJourneyStatPoint]
        let bestCombo: Int
    }
    let continuing: Bool
    if !envelope.progression.firstPlayTutorialComplete {
        continuing = envelope.firstPlayRun?.mode == .arcade && envelope.firstPlayRun?.terminal == nil
    } else {
        let hasPending = envelope.pendingArcadeRound.map { $0.round > 1 || $0.score > 0 } ?? false
        continuing = hasPending || envelope.arcadeRun.flatMap { envelope.resumedRun(mode: .arcade, board: $0.board) } != nil
    }
    let saved = records.scoreHistory ?? []
    let points = saved.isEmpty && records.highScore > 0
        ? [NativeJourneyStatPoint(value: records.highScore, date: nil)] : saved
    let best = points.sorted { lhs, rhs in
        lhs.value == rhs.value ? (lhs.date ?? 0) > (rhs.date ?? 0) : lhs.value > rhs.value
    }.prefix(2)
    guard let data = try? JSONEncoder().encode(Card(continueAvailable: continuing,
        points: Array(best), bestCombo: records.longestCombo)) else { return nil }
    return strdup(String(decoding: data, as: UTF8.self))
}

@_cdecl("sts_stage_project")
public func projectStage(_ pointer: UnsafeMutableRawPointer?, _ action: Int32) -> UnsafeMutablePointer<CChar>? {
    guard let pointer else { return nil }
    let stage = Unmanaged<StageOpening>.fromOpaque(pointer).takeUnretainedValue()
    guard !stage.retired || action == 0 else { return nil }
    switch action {
    case 0: break
    case 1: guard stage.activate() else { return nil }
    case 2:
        guard stage.engine.acknowledgeTutorialObjective().accepted else { return nil }
    case 3:
        guard stage.engine.acknowledgeTutorialSpecialBar().accepted else { return nil }
    case 4: guard stage.openBackpack() else { return nil }
    case 5: guard stage.landBackpackReward() else { return nil }
    case 6:
        stage.engine.acknowledgeTutorialEncouragement()
        stage.engine.setTutorialComboPaused(true, now: ProcessInfo.processInfo.systemUptime)
    case 7:
        guard stage.engine.acknowledgeTutorialCollectionLesson().accepted,
              stage.engine.beginTutorialComboLesson().accepted else { return nil }
    case 8: stage.engine.acknowledgeTutorialComboLesson()
    case 9:
        guard stage.engine.acknowledgeTutorialCompletionLesson().accepted else { return nil }
        stage.engine.setTutorialComboPaused(false, now: ProcessInfo.processInfo.systemUptime)
        stage.settleTutorialResolution()
    case 10:
        guard stage.prepareMeterReward() else { return nil }
    case 11:
        guard stage.commitResult() else { return nil }
        if stage.engine.state.tutorial?.guideCompleted == true {
            _ = stage.engine.acknowledgeTutorialResult()
        }
    case 12, 13: return stage.projectHistory(combo: action == 13)
    case 14: return stage.projectBackpack()
    default: return nil
    }
    if (1...9).contains(action) { stage.checkpoint() }
    return stage.project()
}

@_cdecl("sts_stage_expire_combo")
public func stageExpireCombo(_ pointer: UnsafeMutableRawPointer?, _ now: Double) -> Int32 {
    guard let pointer, now.isFinite else { return 0 }
    let stage = Unmanaged<StageOpening>.fromOpaque(pointer).takeUnretainedValue()
    guard !stage.retired, stage.engine.comboExpirationDeadline != nil else { return 0 }
    stage.engine.expireCombo(now: now)
    return stage.engine.state.combo == 0 ? 1 : 0
}

@_cdecl("sts_stage_backpack_read")
public func stageBackpackRead(_ pointer: UnsafeMutableRawPointer?, _ id: UnsafePointer<CChar>?) -> Int32 {
    guard let pointer, let id else { return 0 }
    let stage = Unmanaged<StageOpening>.fromOpaque(pointer).takeUnretainedValue()
    return stage.readBackpackDie(String(cString: id)) ? 1 : 0
}

@_cdecl("sts_stage_hud_coin_arrived")
public func stageHUDCoinArrived(_ pointer: UnsafeMutableRawPointer?, _ id: UnsafePointer<CChar>?) -> Int32 {
    guard let pointer, let id else { return -1 }
    let stage = Unmanaged<StageOpening>.fromOpaque(pointer).takeUnretainedValue()
    return stage.coinArrived(String(cString: id))
}

@_cdecl("sts_stage_laser_layout")
public func stageLaserLayout(_ pointer: UnsafeMutableRawPointer?, _ width: Double, _ height: Double,
                             _ left: Double, _ top: Double, _ pitch: Double) -> UnsafeMutablePointer<CChar>? {
    guard let pointer else { return nil }
    let stage = Unmanaged<StageOpening>.fromOpaque(pointer).takeUnretainedValue()
    return stage.laserLayout(width: width, height: height, left: left, top: top, pitch: pitch)
}

@_cdecl("sts_stage_release")
public func releaseStage(_ pointer: UnsafeMutableRawPointer?) {
    guard let pointer else { return }
    Unmanaged<StageOpening>.fromOpaque(pointer).release()
}

/// One frame samples every authored holder on the Activity timeline into a reusable array.
@_cdecl("sts_stage_entry_frame")
public func stageEntryFrame(_ pointer: UnsafeMutableRawPointer?, _ seconds: Double,
                            _ buffer: UnsafeMutablePointer<Float>?, _ count: Int32) -> Int32 {
    guard let pointer, let buffer, seconds.isFinite, seconds >= 0 else { return 0 }
    let stage = Unmanaged<StageOpening>.fromOpaque(pointer).takeUnretainedValue()
    guard stage.entry.count * 5 == Int(count) else { return 0 }
    for track in stage.entry {
        let index = track.tileIndex
        let tile = stage.entryTiles[index]
        let pose = NativeSourceBoardEntryPose.sample(track, rest: .zero, rotation: stage.rotations[index],
                                                    locked: tile.locked, value: tile.value, seconds: seconds)
        let offset = index * 5
        buffer[offset] = Float(pose.x)
        buffer[offset + 1] = Float(pose.y)
        buffer[offset + 2] = Float(pose.rotation * 180 / .pi)
        buffer[offset + 3] = Float(pose.scale)
        buffer[offset + 4] = Float(pose.alpha)
    }
    return 1
}

@_cdecl("sts_stage_gesture")
public func stageGesture(_ pointer: UnsafeMutableRawPointer?, _ action: Int32,
                         _ column: Int32, _ row: Int32, _ finger: Int32, _ now: Double) -> Int32 {
    guard let pointer else { return 0 }
    let stage = Unmanaged<StageOpening>.fromOpaque(pointer).takeUnretainedValue()
    if action == 7 { stage.retireForExit(); return 1 }
    guard !stage.retired else { return 0 }
    if action == 8 {
        // The serialized board has the accepted face. The live wait can resume,
        // or the saved face can survive a stopped process without inventing a debit.
        stage.checkpoint(savedAtSuspension: true)
        return 1
    }
    let engine = stage.engine
    if action == 3 { return stage.contact() ? 1 : 0 }
    if action == 4 { return stage.settle() ? 1 : 0 }
    if action == 5 { return stage.postcheck() ? 1 : 0 }
    if action == 2 { stage.cancelDrag(); return 1 }
    if action == 9 { return stage.tntImpact(index: Int(finger), cell: .init(column: Int(column), row: Int(row))) ? 1 : 0 }
    if action == 10 { return stage.tntMeterArrival(index: Int(finger)) ? 1 : 0 }
    if action == 11 { return stage.reserveTntImpacts() ? 1 : 0 }
    if action == 12 {
        let leftCenter = Double(column) / 100, pitch = Double(row) / 100
        guard now.isFinite, now > 0, pitch > 0 else { return 0 }
        engine.laserViewportWidth = now
        engine.laserTargetX = { leftCenter + Double($0.cell.column) * pitch }
        return 1
    }
    let tutorial = engine.state.tutorial
    if stage.fixture == 0, stage.tutorialRun {
        guard let tutorial else { return 0 }
        if tutorial.active {
            guard tutorial.objectiveAcknowledged == true,
                  tutorial.step == .stack || tutorial.step == .mergeSix || tutorial.step == .special ||
                  (tutorial.step == .freePlay && tutorial.specialBarAcknowledged == true && !NativeWildMeterRules.isReady(engine.state.wildMeter))
            else { return 0 }
        } else {
            guard tutorial.completionLessonAcknowledged == true, engine.state.terminal == nil else { return 0 }
        }
    }
    let cell = NativeCell(column: Int(column), row: Int(row))
    if action == 0, let tile = engine.state.tile(at: cell) {
        guard !stage.moveInFlight, engine.beginDrag(tileID: tile.id, pointerID: Int(finger)) else { return 0 }
        stage.dragSource = tile
        return 1
    }
    if action == 6, let source = stage.dragSource, let tile = engine.state.tile(at: cell) {
        let deliveryBlocksTarget = engine.meterDropReservations.values.contains {
            $0.tileID == tile.id && !$0.bookkeepingCommitted
        }
        return !deliveryBlocksTarget && !tile.transientSpawn && NativeGameplayResolver.canDrop(source, onto: tile)
            && NativeTutorialRules.allowsDrop(source: source, destination: tile, tutorial: tutorial,
                                              rows: engine.state.rows) ? 1 : 0
    }
    guard action == 1 else { return 0 }
    stage.dragSource = nil
    let target = column >= 0 && row >= 0 ? cell : nil
    return stage.releaseDrop(target: target, finger: Int(finger), now: now) ? 1 : 0
}
