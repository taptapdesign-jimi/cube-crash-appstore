import AndroidWorldBridge
import Foundation
import StackToSixGameplay
import StackToSixNativeState

private struct StageSnapshot: Decodable {
    struct Coin: Decodable { let id: String; let origin: NativeCell; let gentleLaunch: Bool }
    let coins: [Coin]
    let resultPresentationReady: Bool
    let state: NativeBoardState
    let deliveryCell: NativeCell?
    let specialGuideTarget: String?
    let specialArchetype: String?
    let directWildArchetype: String?
    let directWildVariant: String?
    let specialVariant: String?
    let specialTargets: [String]?
    let meterOpenPending: Bool
    let comboExpirationDeadline: Double?
    let backpackUnread: Bool
    let deliveryVariant: String?
    let restored: Bool
    let resultScore: Int
    let nextBoard: Int?
    let resultArcadeReached: Bool
    let resultContinue: Bool
    let resultEfficiency: Int
    let resultCombo: Int
    let resultReward: String?
}

private final class StageSession {
    private let pointer: UnsafeMutableRawPointer
    private var now = 0.0
    private let offBoard = NativeCell(column: -1, row: -1)

    init(columns: Int32, fixture: Int32 = 0, board: Int32 = 1, directory: URL? = nil,
         restarting: Bool = false, arcadeVariant: Int32? = nil, seed: UInt64 = 1, tablet: Bool = false) {
        let opened: UnsafeMutableRawPointer?
        if let directory {
            opened = directory.path.withCString {
                if let arcadeVariant {
                    return createArcadeStage(columns, seed, arcadeVariant, $0, restarting ? 1 : 0, tablet ? 1 : 0)
                }
                return createJourneyStage(columns, seed, fixture, board, $0, restarting ? 1 : 0, tablet ? 1 : 0)
            }
        } else {
            opened = createStage(columns, seed, fixture)
        }
        guard let pointer = opened else {
            preconditionFailure("Stage bridge could not open board \(board), fixture \(fixture)")
        }
        self.pointer = pointer
        let pitch = columns == 7 ? 98 : 74
        precondition(stageGesture(pointer, 12, 4_800, Int32(pitch * 100), 0, columns == 7 ? 820 : 390) == 1)
    }

    deinit { releaseStage(pointer) }

    func snapshot(_ action: Int32 = 0) throws -> StageSnapshot {
        guard let bytes = projectStage(pointer, action) else {
            preconditionFailure("Stage bridge refused projection action \(action)")
        }
        defer { free(bytes) }
        return try JSONDecoder().decode(StageSnapshot.self, from: Data(String(cString: bytes).utf8))
    }

    func backpackUnlocks() throws -> [String: Bool] {
        struct Card: Decodable { let id: String; let unlocked: Bool }
        guard let bytes = projectStage(pointer, 14) else { preconditionFailure("Missing Backpack projection") }
        defer { free(bytes) }
        let cards = try JSONDecoder().decode([Card].self, from: Data(String(cString: bytes).utf8))
        return Dictionary(uniqueKeysWithValues: cards.map { ($0.id, $0.unlocked) })
    }

    func backpackUnread() throws -> Set<String> {
        struct Card: Decodable { let id: String; let unread: Bool }
        let projection = try requireProjection(projectStage(pointer, 14))
        let cards = try JSONDecoder().decode([Card].self, from: projection)
        return Set(cards.filter(\.unread).map(\.id))
    }

    func expireCombo(at now: Double) -> Bool {
        stageExpireCombo(pointer, now) == 1
    }

    func readBackpackDie(_ id: String) -> Bool {
        id.withCString { stageBackpackRead(pointer, $0) == 1 }
    }

    func gesture(_ action: Int32, at cell: NativeCell? = nil, time: Double? = nil, finger: Int32 = 0) -> Bool {
        let cell = cell ?? offBoard
        return stageGesture(pointer, action, Int32(cell.column), Int32(cell.row), finger, time ?? now) == 1
    }

    func coinArrived(_ id: String) -> Int32 {
        id.withCString { stageHUDCoinArrived(pointer, $0) }
    }

    func admitResult() -> Bool {
        guard let result = projectStage(pointer, 11) else { return false }
        free(result)
        return true
    }

    func settleTntImpacts() throws {
        guard try snapshot().specialArchetype == "wild-tnt" else { return }
        precondition(gesture(11), "TNT target reservation failed after contact")
        let reserved = try snapshot()
        let targets = reserved.specialTargets ?? []
        if reserved.specialVariant == nil {
            let eligible = NativeTntRules.eligibleTargets(reserved.state.tiles)
            precondition(targets.count == min(NativeTntRules.maximumTargets, eligible.count),
                         "Core TNT dropped eligible bonus targets")
        }
        if reserved.specialVariant == "laser-gun" {
            guard let json = stageLaserLayout(pointer, 390, 844, 48, 191, 74)
            else { preconditionFailure("Missing Laser pose for reserved targets") }
            defer { free(json) }
            let layout = try JSONDecoder().decode([[Double]].self, from: Data(String(cString: json).utf8))
            precondition(layout.count == targets.count && layout.allSatisfy { $0.count == 9 && $0.allSatisfy(\.isFinite) })
        }
        if !targets.isEmpty { precondition(!gesture(4), "TNT committed ahead of its first target") }
        for (index, id) in targets.enumerated() {
            guard let before = try snapshot().state.tiles.first(where: { $0.id == id })
            else { preconditionFailure("Missing unpainted TNT target") }
            if index > 1 {
                precondition(stageGesture(pointer, 10, 0, 0, Int32(index), 0) == 0,
                             "Meter receipt existed ahead of its impact")
            }
            let column = Int32(before.cell.column), row = Int32(before.cell.row)
            precondition(stageGesture(pointer, 9, column, row, Int32(index + 1), 0) == 0)
            precondition(stageGesture(pointer, 9, column, row, Int32(index), 0) == 1)
            precondition(stageGesture(pointer, 9, column, row, Int32(index), 0) == 0)
            let after = try snapshot()
            let replacement = after.state.tile(at: before.cell)
            precondition(replacement != nil && replacement?.value != before.value)
            if reserved.specialVariant == "laser-gun" { precondition(replacement?.id == id) }
            precondition(after.coins.contains { $0.origin == before.cell && $0.gentleLaunch })
            for otherID in targets.dropFirst(index + 1) {
                let original = reserved.state.tiles.first { $0.id == otherID }
                precondition(original == after.state.tiles.first { $0.id == otherID },
                             "An unhit tile changed during a different impact")
            }
            if index > 1 {
                precondition(stageGesture(pointer, 10, 0, 0, Int32(index), 0) == 1)
                precondition(stageGesture(pointer, 10, 0, 0, Int32(index), 0) == 0)
            }
        }
    }

    func move(_ source: NativeTile, to target: NativeTile, deliverCoins: Bool = true) {
        now += 1
        precondition(gesture(0, at: source.cell), "Could not pick up \(source.id)")
        precondition(gesture(6, at: target.cell), "Target \(target.id) was not admitted")
        precondition(gesture(1, at: target.cell), "The bridge rejected an admitted release")
        if source.variant == "bee" || target.variant == "bee" {
            let reservation = try! snapshot()
            precondition(reservation.directWildArchetype == "wild" && reservation.directWildVariant == "bee",
                         "Wee Bee presentation requires the canonical release identity before contact")
        }
        precondition(gesture(3), "The bridge rejected visual contact for \(source.variant ?? source.archetype?.rawValue ?? source.id)")
        try! settleTntImpacts()
        _ = gesture(5)
        precondition(gesture(4), "The bridge rejected presentation handoff")
        if deliverCoins, let pending = try? snapshot().coins {
            for coin in pending { precondition(coinArrived(coin.id) >= 0) }
        }
    }
}

private func strongestOrdinaryMove(_ state: NativeBoardState) -> (NativeTile, NativeTile)? {
    let tiles = state.activeTiles.filter { !$0.isWild }
    let pairs = tiles.flatMap { source in
        tiles.filter { NativeGameplayResolver.canDrop(source, onto: $0) }.map { (source, $0) }
    }
    return pairs.max { a, b in
        let aValue = a.0.value + a.1.value
        let bValue = b.0.value + b.1.value
        return aValue == bValue ? a.0.stackDepth + a.1.stackDepth < b.0.stackDepth + b.1.stackDepth
            : aValue < bValue
    }
}

private func checkRapidStackChaining(in directory: URL) throws {
    let store = NativeSaveStore(directory: directory)
    var profile = NativeSaveEnvelope()
    profile.progression.firstPlayTutorialComplete = true
    _ = try store.save(profile)
    let stage = StageSession(columns: 5, directory: directory)
    let before = try stage.snapshot(1).state
    guard let three = before.activeTiles.first(where: { $0.value == 3 }),
          let two = before.activeTiles.first(where: { $0.value == 2 }),
          let one = before.activeTiles.first(where: { $0.value == 1 }) else {
        preconditionFailure("Seeded standard board must contain a 3, 2 and 1")
    }
    precondition(stage.gesture(0, at: three.cell, time: 1))
    precondition(stage.gesture(1, at: two.cell, time: 1.05))
    precondition(!stage.gesture(0, at: two.cell, time: 1.10), "The donor still owns this contact")
    precondition(stage.gesture(3, time: 1.13) && stage.gesture(4, time: 1.13))
    let firstContact = try stage.snapshot()
    let contact = firstContact.state
    precondition(contact.tile(at: two.cell)?.value == 5 && contact.moves == before.moves)
    precondition(stage.gesture(0, at: two.cell, time: 1.14),
                 "The settled five must be available during impact and before the delayed debit")
    precondition(stage.gesture(6, at: one.cell, time: 1.15))
    precondition(stage.gesture(1, at: one.cell, time: 1.21),
                 "The next merge must be admitted while the first move's postcheck is pending")
    precondition(stage.gesture(5, time: 1.23))
    precondition(!stage.gesture(5, time: 1.23), "The delayed debit can only be delivered once")
    precondition(stage.gesture(3, time: 1.29) && stage.gesture(4, time: 1.66))
    let settled = try stage.snapshot().state
    precondition(settled.moves == before.moves - 2 && settled.score > contact.score)
    let saved = try store.load()?.journeyRuns[1]
    precondition(saved?.moves == settled.moves && saved?.tiles == settled.tiles)
    guard let firstDeadline = firstContact.comboExpirationDeadline,
          let secondDeadline = try stage.snapshot().comboExpirationDeadline else {
        preconditionFailure("Accepted stacks must publish their live combo deadline")
    }
    precondition(secondDeadline > firstDeadline && !stage.expireCombo(at: firstDeadline + 0.001),
                 "A superseded wake cannot expire the newer streak")
    precondition(!stage.expireCombo(at: secondDeadline - 0.001))
    precondition(stage.expireCombo(at: secondDeadline + 0.001))
    let expired = try stage.snapshot()
    precondition(expired.state.combo == 0 && expired.comboExpirationDeadline == nil)
    precondition(expired.state.score == settled.score && expired.state.moves == settled.moves
        && expired.state.earnedComboBonus == settled.earnedComboBonus && expired.state.longestCombo == settled.longestCombo)
    FileHandle.standardError.write(Data("PASS combo deadline expires live streak without another move or changing earned counters\n".utf8))
    FileHandle.standardError.write(Data("PASS rapid 3+2 then 5+1 during stack feedback, one debit per move, coherent save\n".utf8))

    let restored = StageSession(columns: 5, directory: directory)
    let resumed = try restored.snapshot(1).state
    guard let (source, target) = resumed.activeTiles.lazy.compactMap({ candidate in
        resumed.activeTiles.first {
            $0.id != candidate.id && candidate.value + $0.value < 6
                && NativeGameplayResolver.canDrop(candidate, onto: $0)
        }.map { (candidate, $0) }
    }).first else { preconditionFailure("Resumed board needs one more sub-six stack") }
    precondition(restored.gesture(0, at: source.cell) && restored.gesture(1, at: target.cell))
    precondition(restored.gesture(3) && restored.gesture(4))
    precondition(restored.gesture(8), "A stopped existing run must preserve its accepted face")
    let suspended = try store.load()?.journeyRuns[1]
    precondition(suspended?.moves == resumed.moves && suspended?.tile(at: target.cell)?.value == source.value + target.value)
    precondition(restored.gesture(0, at: target.cell))
    precondition(restored.gesture(7) && restored.gesture(7))
    precondition(!restored.gesture(5) && !restored.gesture(0, at: target.cell))
    let interrupted = try store.load()?.journeyRuns[1]
    precondition(interrupted?.moves == resumed.moves && interrupted?.score == resumed.score + source.value + target.value)
    precondition(interrupted?.tile(at: target.cell)?.value == source.value + target.value)
    precondition(interrupted?.tile(at: source.cell) == nil)
    FileHandle.standardError.write(Data("PASS interrupted stack preserves accepted face without a cancelled debit\n".utf8))
}

func checkStageBridge(in root: URL) throws {
    try checkRapidStackChaining(in: root.appendingPathComponent("journey-rapid", isDirectory: true))
    for columns: Int32 in [5, 7] {
        let profile = root.appendingPathComponent("journey-\(columns)", isDirectory: true)
        let store = NativeSaveStore(directory: profile)
        var stage = StageSession(columns: columns, directory: profile)
        _ = try stage.snapshot(1)
        let entry = try stage.snapshot(2)
        let cells = NativeTutorialRules.guidedCells(columns: Int(columns), rows: entry.state.rows)
        stage.move(entry.state.tile(at: cells.three)!, to: entry.state.tile(at: cells.two)!)
        if columns == 5 {
            let before = try stage.snapshot().state
            stage = StageSession(columns: 7, directory: profile)
            let resume = try stage.snapshot(1)
            precondition(resume.restored && resume.state.generation > before.generation)
            precondition(resume.state.columns == 5 && resume.state.tiles == before.tiles)
            precondition(resume.state.moves == before.moves && resume.state.tutorial?.step == .mergeSix)
        }
        let stack = try stage.snapshot()
        stage.move(stack.state.tile(at: cells.two)!, to: stack.state.tile(at: cells.one)!)
        var current = try stage.snapshot(3)
        var chargeMoves: [(NativeCell, NativeCell)] = []
        while current.state.wildMeter < 0.999999 && chargeMoves.count < 30 {
            guard let (source, target) = strongestOrdinaryMove(current.state) else {
                preconditionFailure("Tutorial charge has no legal move")
            }
            stage.move(source, to: target)
            chargeMoves.append((source.cell, target.cell))
            current = try stage.snapshot()
        }
        precondition(current.state.wildMeter >= 0.999999)
        let reserved = try stage.snapshot(4)
        precondition(reserved.deliveryCell != nil && reserved.deliveryVariant == "bee"
            && !reserved.state.activeTiles.contains { $0.variant == "bee" })
        let landed = try stage.snapshot(5)
        let unreadOnLanding = try stage.backpackUnread()
        precondition(!reserved.backpackUnread && landed.backpackUnread && unreadOnLanding == ["bee"],
                     "The Backpack alert belongs to the new die's landing")
        guard let bee = landed.state.activeTiles.first(where: { $0.variant == "bee" }),
              let target = landed.state.activeTiles.first(where: { $0.id == landed.specialGuideTarget }) else {
            preconditionFailure("WeeBee and its guided target must both be playable after landing")
        }
        stage.move(bee, to: target)
        let encouragement = try stage.snapshot()
        precondition(encouragement.state.tutorial?.needsEncouragement == true)
        let readingLesson = try stage.snapshot(6)
        precondition(readingLesson.comboExpirationDeadline == nil && !stage.expireCombo(at: 1000),
                     "The Backpack lesson must keep its tutorial combo pause")
        _ = try stage.snapshot(7)
        _ = try stage.snapshot(8)
        var completed = try stage.snapshot(9)
        precondition(completed.state.tutorial?.completionLessonAcknowledged == true)
        let route = (chargeMoves + [(bee.cell, target.cell)]).map { source, target in
            "\(source.column),\(source.row)>\(target.column),\(target.row)"
        }.joined(separator: " ")
        FileHandle.standardError.write(Data("PASS Forest tutorial \(columns) columns, seed 1: \(route)\n".utf8))
        var finishingMoves: [(NativeCell, NativeCell)] = []
        while completed.state.terminal == nil && finishingMoves.count < 50 {
            if completed.meterOpenPending {
                _ = try stage.snapshot(10)
                completed = try stage.snapshot(5)
            }
            let active = completed.state.activeTiles
            let wild = active.first(where: \.isWild)
            let target = active.first { tile in wild.map { NativeGameplayResolver.canDrop($0, onto: tile) } ?? false }
            let pair: (NativeTile, NativeTile)?
            if let wild, let target {
                pair = (wild, target)
            } else {
                pair = strongestOrdinaryMove(completed.state)
            }
            guard let (source, receiver) = pair else {
                preconditionFailure("Tutorial stalled with \(active.map(\.value)), meter \(completed.state.wildMeter), \(completed.state.moves) moves, \(completed.state.tutorial?.finalChanceSpawnCount ?? -1) rescues after \(finishingMoves.count) moves")
            }
            stage.move(source, to: receiver)
            finishingMoves.append((source.cell, receiver.cell))
            completed = try stage.snapshot()
        }
        precondition(completed.state.terminal?.kind == .complete, "Tutorial replay did not clear the board")
        let result = try stage.snapshot(11)
        precondition(result.state.tutorial?.done == true && result.nextBoard == 2)
        let persisted = try store.load()
        precondition(persisted?.progression.firstPlayTutorialComplete == true)
        precondition(persisted?.progression.completedJourneyBoards.contains(1) == true)
        precondition(persisted?.progression.boardStats[1]?.highScore == result.resultScore)
        precondition(persisted?.firstPlayRun == nil)
        try verifyTutorialFarewellReceipt(in: profile, store: store)
        let finishingRoute = finishingMoves.map { source, target in
            "\(source.column),\(source.row)>\(target.column),\(target.row)"
        }.joined(separator: " ")
        FileHandle.standardError.write(Data("PASS Forest result \(columns) columns: \(finishingRoute)\n".utf8))

        var next = StageSession(columns: columns, board: 2, directory: profile)
        let opened = try next.snapshot(1)
        precondition(opened.state.board == 2 && opened.state.tutorial == nil && !opened.restored)
        guard let (source, target) = strongestOrdinaryMove(opened.state) else {
            preconditionFailure("Forest 02 opening lacks a legal move")
        }
        next.move(source, to: target)
        let played = try next.snapshot().state
        next = StageSession(columns: columns == 5 ? 7 : 5, board: 2, directory: profile)
        let resumed = try next.snapshot(1)
        precondition(resumed.restored && resumed.state.columns == Int(columns))
        precondition(resumed.state.tiles == played.tiles && resumed.state.moves == played.moves
            && resumed.state.score == played.score && resumed.state.generation > played.generation)
        guard let beforeRestart = try store.load() else { preconditionFailure("Missing restart fixture") }
        let restart = StageSession(columns: columns, board: 2, directory: profile, restarting: true)
        let beforeActivation = try restart.snapshot()
        precondition(!beforeActivation.restored && beforeActivation.state.score == 0)
        guard let beforeCommit = try store.load() else { preconditionFailure("Missing saved attempt") }
        precondition(beforeCommit.journeyRuns == beforeRestart.journeyRuns)
        let restarted = try restart.snapshot(1)
        guard let afterRestart = try store.load() else { preconditionFailure("Missing restart receipt") }
        precondition(restarted.state.board == 2 && restarted.state.moves == restarted.state.maxMoves)
        precondition(afterRestart.journeyRuns[2] == nil)
        precondition(afterRestart.progression.boardStats[1] == beforeRestart.progression.boardStats[1])
        let locked = profile.path.withCString { createJourneyStage(columns, 1, 0, 4, $0) }
        precondition(locked == nil)
        for starter: Int32 in [11, 21] {
            let opening = try StageSession(columns: columns, board: starter, directory: profile).snapshot(1)
            precondition(opening.state.board == Int(starter) && opening.state.tutorial == nil)
        }
    }
    let transfer = root.appendingPathComponent("journey-transfer", isDirectory: true)
    let first = StageSession(columns: 5, directory: transfer)
    _ = try first.snapshot(1)
    _ = try first.snapshot(2)
    let island = StageSession(columns: 5, board: 11, directory: transfer)
    let transferred = try island.snapshot(1)
    precondition(transferred.restored && transferred.state.board == 11)
    precondition(transferred.state.tutorial?.objectiveAcknowledged == true
        && transferred.state.tutorial?.lessonTransferred == true)
    let completedProfile = root.appendingPathComponent("journey-all-units", isDirectory: true)
    var completed = NativeSaveEnvelope()
    completed.progression.firstPlayTutorialComplete = true
    _ = completed.progression.announceJourneyDie("bee", board: 1)
    _ = completed.progression.announceJourneyDie("wild-star", board: 2)
    for board in 1...30 {
        completed.progression.beginAttempt(mode: .journey, board: board)
        completed.progression.finishAttempt(mode: .journey, board: board, score: 100,
                                            longestCombo: 3, cubesCracked: 12, clean: true)
    }
    _ = try NativeSaveStore(directory: completedProfile).save(completed)
    let forestBackpack = try StageSession(columns: 5, directory: completedProfile).backpackUnlocks()
    precondition(forestBackpack.count == 6 && forestBackpack["bee"] == true
        && forestBackpack["wild-star"] == true && forestBackpack.values.filter { $0 }.count == 2)
    do {
        let store = NativeSaveStore(directory: completedProfile)
        let stage = StageSession(columns: 5, directory: completedProfile)
        let initial = try stage.snapshot(1)
        let firstVisit = try stage.backpackUnread()
        let nextVisit = try stage.backpackUnread()
        precondition(initial.backpackUnread && firstVisit == ["bee", "wild-star"] && nextVisit == firstVisit)
        let beach = StageSession(columns: 7, board: 11, directory: completedProfile)
        let beachSnapshot = try beach.snapshot()
        precondition(!beachSnapshot.backpackUnread, "Forest receipts must not light the Beach gameplay Backpack")
        precondition(!stage.readBackpackDie("flower"), "Locked dice cannot consume an unread receipt")
        precondition(stage.readBackpackDie("bee"))
        let remaining = try stage.backpackUnread()
        precondition(remaining == ["wild-star"], "Reading Wee Bee must not clear Star")
        precondition(stage.gesture(8), "Unable to checkpoint on suspension")
        let afterCheckpoint = try store.load()
        precondition(afterCheckpoint?.progression.unreadJourneyDice == ["wild-star"])
        precondition(afterCheckpoint?.progression.announcedJourneyDice.contains("bee") == true)
        let reopened = StageSession(columns: 5, directory: completedProfile)
        let preserved = try reopened.backpackUnread()
        precondition(preserved == remaining)
        precondition(reopened.readBackpackDie("wild-star"))
        let settled = try reopened.snapshot()
        precondition(!settled.backpackUnread)
        FileHandle.standardError.write(Data("PASS Backpack receipts persist per opened die through board checkpoints and reopen\n".utf8))
    }
    let beachBackpack = try StageSession(columns: 7, board: 11, directory: completedProfile).backpackUnlocks()
    precondition(beachBackpack.count == 6 && beachBackpack["wild-juice"] == false && beachBackpack["bee"] == nil)
    for board in 1...30 {
        let stage = StageSession(columns: 5, board: Int32(board), directory: completedProfile)
        let opening = try stage.snapshot(1)
        precondition(opening.state.mode == .journey && opening.state.board == board)
        precondition(opening.state.tutorial == nil && strongestOrdinaryMove(opening.state) != nil)
    }
    FileHandle.standardError.write(Data("PASS all 30 Journey openings, disk checkpoints, result unlock, Continue, Restart and tutorial transfer\n".utf8))

    for (name, values, replay) in [("failed", [2, 2, 5], false),
                                     ("first-clear", [2, 4], false), ("replay", [2, 4], true)] {
        let directory = root.appendingPathComponent("journey-result-" + name, isDirectory: true)
        let store = NativeSaveStore(directory: directory)
        var profile = replay ? completed : NativeSaveEnvelope()
        profile.progression.firstPlayTutorialComplete = true
        var state = try StageSession(columns: 5, directory: directory).snapshot(1).state
        state.moves = 1
        state.tutorial = nil
        state.score = 1053
        state.earnedComboBonus = 75
        state.tiles = values.enumerated().map { index, value in
            NativeTile(id: "result-\(index)", cell: NativeCell(column: index + 1, row: 4), value: value)
        }
        profile.recordPlayableRun(state, now: Date().timeIntervalSince1970)
        try store.save(profile)
        let stage = StageSession(columns: 5, directory: directory)
        let fixture = try stage.snapshot(1)
        precondition(fixture.restored)
        let opening = fixture.state.activeTiles
        stage.move(opening[0], to: opening[1])
        let result = try stage.snapshot(11)
        let clean = values.count == 2
        precondition(result.state.terminal?.kind == (clean ? .complete : .fail))
        precondition(result.resultContinue == (clean && !replay))
        precondition((result.resultReward != nil) == (clean && !replay))
        precondition(result.resultScore == (clean ? NativeRewardMath.finalScore(currentScore: result.state.score,
            comboBonus: result.resultCombo, efficiencyBonus: result.resultEfficiency) : result.state.score))
        let saved = try store.load()
        precondition(saved?.journeyRuns[1] == nil)
        precondition(clean || saved?.progression.boardStats[1]?.highScore == profile.progression.boardStats[1]?.highScore)
        let repeated = try stage.snapshot(11)
        let savedAgain = try store.load()
        precondition(repeated.resultScore == result.resultScore && savedAgain == saved)
    }
    FileHandle.standardError.write(Data("PASS Journey fail, first clear, replay and idempotent terminal result receipts\n".utf8))

    let wildCount = NativeWildArchetype.allCases.count + NativeSpecialDiceRegistry.variants.count
    for (columns, wildIsDonor) in [(5, true), (5, false), (7, true), (7, false)] {
        for index in 0..<wildCount {
            let stage = StageSession(columns: Int32(columns), fixture: 3)
            let state = try stage.snapshot(1).state
            let variants = state.activeTiles.filter(\.isWild)
            precondition(variants.count == wildCount)
            let wild = variants[index]
            guard let ordinary = state.activeTiles.first(where: {
                !$0.isWild && NativeGameplayResolver.canDrop(wild, onto: $0)
            }) else { preconditionFailure("Developer Wild has no ordinary target") }
            let source = wildIsDonor ? wild : ordinary
            let target = wildIsDonor ? ordinary : wild
            precondition(stage.gesture(0, at: source.cell) && stage.gesture(2))
            let cancelled = try stage.snapshot().state
            precondition(cancelled == state, "Cancelling a Wild gesture changed board state")
            stage.move(source, to: target)
            let resolved = try stage.snapshot().state
            precondition(!resolved.activeTiles.contains { $0.id == wild.id && $0.isWild })
        }
    }
    FileHandle.standardError.write(Data("PASS \(wildCount) Wild identities in both directions on both widths, including phased impacts and cancellation\n".utf8))
}

func checkTntSuspendedCheckpoint(in root: URL) throws {
    let directory = root.appendingPathComponent("tnt-suspended", isDirectory: true)
    let store = NativeSaveStore(directory: directory)
    let laser = NativeTile(id: "laser", cell: .init(column: 0, row: 0), value: 6,
                           archetype: .tnt, variant: "laser-gun")
    let receiver = NativeTile(id: "receiver", cell: .init(column: 1, row: 0), value: 2)
    let targets = (0..<4).map { NativeTile(id: "protected-\($0)", cell: .init(column: $0, row: 4), value: 1) }
    var opening = NativeBoardState(tiles: [laser, receiver] + targets)
    opening.moves -= 1
    var profile = NativeSaveEnvelope()
    profile.progression.firstPlayTutorialComplete = true
    profile.recordPlayableRun(opening, now: Date().timeIntervalSince1970)
    try store.save(profile)
    let stage = StageSession(columns: 5, directory: directory)
    let baseline = try stage.snapshot(1)
    precondition(baseline.restored && baseline.state.tiles == opening.tiles)
    let checkpoint = directory.appendingPathComponent("state-v1.json")
    let before = try Data(contentsOf: checkpoint)
    precondition(stage.gesture(0, at: laser.cell) && stage.gesture(1, at: receiver.cell) && stage.gesture(3))
    let activated = try stage.snapshot()
    precondition(activated.coins.isEmpty && activated.specialTargets?.isEmpty == true)
    precondition(stage.gesture(11))
    let armed = try stage.snapshot()
    precondition(armed.specialTargets?.count == targets.count && armed.coins.isEmpty)
    guard let firstID = armed.specialTargets?.first,
          let first = armed.state.tiles.first(where: { $0.id == firstID }) else {
        preconditionFailure("Missing first reserved Laser target")
    }
    precondition(stage.gesture(9, at: first.cell))
    precondition(stage.gesture(8))
    let after = try Data(contentsOf: checkpoint)
    precondition(after == before, "Suspension persisted a partial Laser relay")
    let reopened = StageSession(columns: 5, directory: directory)
    let resumed = try reopened.snapshot(1)
    precondition(resumed.restored && resumed.state.tiles == opening.tiles)
    FileHandle.standardError.write(Data("PASS Laser suspension retains the pre-merge checkpoint and restores the whole board\n".utf8))
}

private func requireProjection(_ bytes: UnsafeMutablePointer<CChar>?) throws -> Data {
    guard let bytes else { throw CocoaError(.fileReadCorruptFile) }
    defer { free(bytes) }
    return Data(String(cString: bytes).utf8)
}

func checkWorldAmbientBridge(_ layouts: NativeWorldLayouts) throws {
    struct Frame: Decodable {
        let time: Double
        let y: Double
        let asset: String
        let opacity: Double?
    }
    struct Plan: Decodable {
        let id: Int
        let duration: Double
        let frames: [Frame]
    }
    let pointer = Unmanaged.passRetained(layouts).toOpaque()
    defer { releaseWorldAmbient(pointer) }
    for (world, expected) in [(1, 9), (2, 8), (3, 2)] {
        let snapshot = try layouts.snapshot(world: world, width: 390, height: 844,
                                            generation: world, progression: NativeProgressionState())
        let field = world == 1 ? "beePlans" : "ambientPlans"
        let initialData = try JSONSerialization.data(withJSONObject: snapshot[field] ?? [])
        let plans = try JSONDecoder().decode([Plan].self, from: initialData)
        precondition(plans.count == expected && Set(plans.map(\.id)).count == expected)
        let chosen = plans[0]
        precondition(chosen.duration == 11 && chosen.frames.count == 331)
        let updatedData = try requireProjection(nextWorldAmbient(pointer, Int32(world), 900, 1550, 1 << Int32(chosen.id)))
        let updated = try JSONDecoder().decode([Plan].self, from: updatedData)
        precondition(updated.count == 1 && updated[0].id == chosen.id)
        let frames = updated[0].frames
        precondition(frames.first?.time == 0 && frames.last?.time == 11)
        switch world {
        case 1:
            precondition(Set(plans.map(\.id)) == Set(NativeForestBeePlanning.retainedIDs))
            precondition(frames.first?.asset.contains("/honey/bee") == true)
        case 2:
            precondition(frames.first?.asset.contains("/bottle animation pack/bubble") == true)
            precondition(frames.first?.y == chosen.frames.last?.y, "A bubble batch must continue its existing flight")
        default:
            let visible = frames.filter { ($0.opacity ?? 0) > 0 }
            precondition(!visible.isEmpty && visible.allSatisfy {
                $0.y > 825 && $0.asset.hasSuffix("/ship1@2x.png")
            }, "Ship renewal must follow the scrolled viewport")
        }
    }
    precondition(nextWorldAmbient(pointer, 3, 10, 5, 1) == nil)
    FileHandle.standardError.write(Data("PASS all three World ambient plans, subset renewal, Beach continuity and scrolled ship lanes\n".utf8))
}

func checkArcadeBridge(in root: URL) throws {
    struct Card: Decodable {
        let continueAvailable: Bool
        let points: [NativeJourneyStatPoint]
        let bestCombo: Int
    }
    struct CollectionCard: Decodable {
        let id: String
        let world: Int
        let unlocked: Bool
        let unread: Bool
    }
    struct BoxCatalog: Decodable {
        let items: [CollectionCard]
        let total: Int
    }
    let freshDirectory = root.appendingPathComponent("arcade-no-save", isDirectory: true)
    let boxProjection = try requireProjection(freshDirectory.path.withCString(projectArcadeBox))
    let backpackProjection = try requireProjection(freshDirectory.path.withCString { projectJourneyBackpack($0, 3) })
    let freshBox = try JSONDecoder().decode(BoxCatalog.self, from: boxProjection)
    let freshBackpack = try JSONDecoder().decode([CollectionCard].self, from: backpackProjection)
    precondition(freshBox.items.map(\.id) == NativeArcadeBoxContent.baseIDs)
    precondition(freshBox.total == NativeArcadeBoxContent.baseIDs.count + NativeArcadeBoxContent.journeyIDs.count)
    precondition(freshBackpack.first?.world == 3 && freshBackpack.allSatisfy { !$0.unlocked && !$0.unread })
    precondition(!FileManager.default.fileExists(atPath: freshDirectory.path))
    let variants: [NativeArcadeVariant] = [.endurance, .slowBurn, .pureDice]
    for columns: Int32 in [5, 7] {
        let directory = root.appendingPathComponent("arcade-\(columns)", isDirectory: true)
        let store = NativeSaveStore(directory: directory)
        var profile = NativeSaveEnvelope()
        profile.progression.firstPlayTutorialComplete = true
        _ = profile.progression.announceJourneyDie("bee", board: 1)
        try store.save(profile)
        for (index, variant) in variants.enumerated() {
            let code = Int32(index)
            let tablet = columns == 7
            func card() throws -> Card {
                guard let bytes = directory.path.withCString({ projectArcadeCard(code, $0) }) else {
                    preconditionFailure("Missing Arcade card")
                }
                defer { free(bytes) }
                return try JSONDecoder().decode(Card.self, from: Data(String(cString: bytes).utf8))
            }
            let fresh = StageSession(columns: columns, directory: directory, arcadeVariant: code, tablet: tablet)
            let initial = try fresh.snapshot(1).state
            let emptyCard = try card()
            precondition(!emptyCard.continueAvailable && emptyCard.points.isEmpty)
            precondition(initial.mode == .arcade && initial.effectiveArcadeVariant == variant && initial.board == 1)
            let box = try fresh.backpackUnlocks()
            precondition(box.count == 5 && box["bee"] == true && box["baloon"] == true)
            guard let (source, target) = strongestOrdinaryMove(initial) else { preconditionFailure("Missing opening pair") }
            fresh.move(source, to: target)
            let played = try fresh.snapshot().state
            let resume = StageSession(columns: columns, directory: directory, arcadeVariant: code, tablet: tablet)
            let resumed = try resume.snapshot(1)
            let resumedCard = try card()
            precondition(resumedCard.continueAvailable && resumed.restored && resumed.state.tiles == played.tiles)
            precondition(resumed.state.moves == played.moves && resumed.state.score == played.score)
            profile = try store.load()!
            profile.activeArcadeVariant = variant
            var terminalBoard = played
            terminalBoard.tiles = [
                .init(id: "clear-two", cell: .init(column: 1, row: 4), value: 2),
                .init(id: "clear-four", cell: .init(column: 2, row: 4), value: 4)
            ]
            terminalBoard.wildMeter = 0.1
            terminalBoard.longestCombo = 7
            terminalBoard.lastWildDropType = .magnet
            terminalBoard.wildDropTypeStreak = 2
            profile.recordPlayableRun(terminalBoard, now: Date().timeIntervalSince1970)
            try store.save(profile)
            let clear = StageSession(columns: columns, directory: directory, arcadeVariant: code, tablet: tablet)
            let pair = try clear.snapshot(1).state.activeTiles
            clear.move(pair[0], to: pair[1])
            let result = try clear.snapshot(11)
            precondition(result.state.terminal?.kind == .complete && result.nextBoard == 2 && result.resultContinue)
            precondition(result.resultScore == result.state.score && result.resultEfficiency == 0 && result.resultCombo == 0)
            profile = try store.load()!
            let pending = profile.pendingArcadeRound
            precondition(pending?.round == 2 && pending?.score == result.resultScore)
            precondition(pending?.lastWildDropType == .magnet && pending?.wildDropTypeStreak == 2)
            precondition(variant.carriesMeterBetweenStages ? (pending?.meterProgress ?? 0) > 0.1 : pending?.meterProgress == nil)
            let clearCard = try card()
            precondition(clearCard.continueAvailable && clearCard.points.isEmpty)
            let roundTwo = StageSession(columns: columns, directory: directory, arcadeVariant: code, tablet: tablet)
            let roundTwoOpening = try roundTwo.snapshot(1).state
            precondition(roundTwoOpening.board == 2 && roundTwoOpening.score == result.resultScore)
            precondition(roundTwoOpening.longestCombo == 7 && roundTwoOpening.lastWildDropType == .magnet)
            precondition(roundTwoOpening.wildMeter == (pending?.meterProgress ?? 0))
            let persistedPending = try store.load()?.pendingArcadeRound
            precondition(persistedPending == pending, "An untouched next round must retain its carry receipt")

            for round in [2, 1] {
                profile = try store.load()!
                var failure = roundTwoOpening
                failure.board = round
                failure.stage = round
                failure.moves = 1
                failure.earnedComboBonus = 75
                failure.tiles = [
                    .init(id: "failure-two-a", cell: .init(column: 1, row: 4), value: 2),
                    .init(id: "failure-two-b", cell: .init(column: 2, row: 4), value: 2),
                    .init(id: "failure-five", cell: .init(column: 3, row: 4), value: 5)
                ]
                profile.recordPlayableRun(failure, now: Date().timeIntervalSince1970)
                try store.save(profile)
                let end = StageSession(columns: columns, directory: directory, arcadeVariant: code, tablet: tablet)
                let dice = try end.snapshot(1).state.activeTiles
                end.move(dice[0], to: dice[1])
                let summary = try end.snapshot(11)
                let ranked = try card()
                precondition(summary.state.terminal?.kind == .fail && !summary.resultContinue)
                precondition(summary.resultArcadeReached == (round > 1))
                precondition(summary.resultScore == (round > 1 ? NativeRewardMath.finalScore(
                    currentScore: summary.state.score, comboBonus: summary.state.earnedComboBonus,
                    efficiencyBonus: NativeRewardMath.cleanEfficiencyBonus(state: summary.state)) : summary.state.score))
                if round > 1 { precondition(ranked.points.first?.value == summary.resultScore) }
                precondition(!ranked.continueAvailable && ranked.points.count == 1 && ranked.points[0].roundsWon == 1)
                precondition(ranked.bestCombo == 7)
                let beforeRepeat = try store.load()
                _ = try end.snapshot(11)
                let afterRepeat = try store.load()
                precondition(beforeRepeat == afterRepeat, "Result confirmation must not write a second Arcade receipt")
            }
        }
        let final = try store.load()!
        precondition(variants.allSatisfy { final.progression.arcadeRecords(for: $0).scoreHistory?.count == 1 })
    }
    let practice = root.appendingPathComponent("arcade-practice", isDirectory: true)
    var rewards: [NativeWildRewardChoice] = []
    for seed in 1...8 {
        let session = StageSession(columns: 5, directory: practice.appendingPathComponent(String(seed), isDirectory: true),
                                   arcadeVariant: 2, seed: UInt64(seed) << 40)
        let opening = try session.snapshot(1).state
        precondition(opening.mode == .arcade && opening.effectiveArcadeVariant == .endurance)
        guard let tutorial = opening.tutorial else { preconditionFailure("Arcade practice did not activate") }
        precondition(NativeTutorialRules.arcadeRewards.contains(tutorial.reward))
        if !rewards.contains(tutorial.reward) { rewards.append(tutorial.reward) }
        let objective = try session.snapshot(2).state
        let cells = NativeTutorialRules.guidedCells(columns: objective.columns, rows: objective.rows)
        session.move(objective.tile(at: cells.three)!, to: objective.tile(at: cells.two)!)
        let stack = try session.snapshot().state
        session.move(stack.tile(at: cells.two)!, to: stack.tile(at: cells.one)!)
        let acknowledged = try session.snapshot(3)
        precondition(acknowledged.state.wildMeter == 1)
        _ = try session.snapshot(4)
        let landed = try session.snapshot(5)
        precondition(landed.state.activeTiles.contains { $0.archetype == tutorial.reward.archetype && $0.variant == tutorial.reward.variant })
        guard let wild = landed.state.activeTiles.first(where: \.isWild),
              let receiver = landed.state.activeTiles.first(where: { $0.id == landed.specialGuideTarget }) else {
            preconditionFailure("Missing practice pair after Box delivery")
        }
        session.move(wild, to: receiver)
        let guide = try session.snapshot()
        precondition(guide.state.tutorial?.guideCompleted == true)
        precondition(guide.state.activeTiles.allSatisfy { $0.value <= 2 || landed.state.activeTiles.contains($0) })
        if seed == 1 {
            _ = try session.snapshot(6)
            _ = try session.snapshot(7)
            _ = try session.snapshot(8)
            var current = try session.snapshot(9)
            for _ in 0..<50 {
                if current.state.terminal != nil { break }
                precondition(!current.meterOpenPending)
                guard let (source, target) = strongestOrdinaryMove(current.state) else {
                    preconditionFailure("Arcade practice cannot finish its assisted board")
                }
                session.move(source, to: target)
                current = try session.snapshot()
            }
            precondition(current.state.terminal?.kind == .complete && !current.resultContinue)
            let result = try session.snapshot(11)
            precondition(result.state.tutorial?.done == true)
            let directory = practice.appendingPathComponent(String(seed))
            let store = NativeSaveStore(directory: directory)
            let persisted = try store.load()
            precondition(persisted?.progression.firstPlayTutorialComplete == true)
            precondition(persisted?.firstPlayRun == nil && persisted?.pendingArcadeRound == nil)
            precondition(persisted?.progression.arcadeStats == NativeArcadeStats())
            try verifyTutorialFarewellReceipt(in: directory, store: store)
        }
    }
    precondition(rewards.count > 1, "Arcade introductory Box must admit more than one reward identity")
    FileHandle.standardError.write(Data("PASS three Arcade modes on both board widths, split saves and rankings, round carry, Box, practice delivery and assisted clear\n".utf8))
}

private func verifyTutorialFarewellReceipt(in directory: URL, store: NativeSaveStore) throws {
    guard var expected = try store.load() else { preconditionFailure("Missing tutorial completion save") }
    precondition(expected.progression.tutorialFarewellPending)
    precondition(directory.path.withCString { tutorialFarewell($0, 0) } == 1)
    precondition(directory.path.withCString { tutorialFarewell($0, 1) } == 1)
    guard let acknowledged = try store.load() else { preconditionFailure("Missing farewell acknowledgement save") }
    expected.progression.tutorialFarewellPending = false
    expected.savedAt = acknowledged.savedAt
    precondition(acknowledged == expected, "High Five must only consume the farewell receipt")
    precondition(directory.path.withCString { tutorialFarewell($0, 0) } == 0)
    precondition(directory.path.withCString { tutorialFarewell($0, 1) } == 1)
    let afterRepeat = try store.load()
    precondition(afterRepeat == acknowledged, "Repeat acknowledgement must leave the canonical save intact")
}

func checkHUDCoinBridge(in root: URL) throws {
    let source = NativeTile(id: "final-wee-bee", cell: .init(column: 1, row: 4),
                            value: 6, archetype: .star, variant: "bee")
    let target = NativeTile(id: "final-target", cell: .init(column: 2, row: 4), value: 2)
    for shouldArrive in [true, false] {
        let directory = root.appendingPathComponent("final-coin-\(shouldArrive)", isDirectory: true)
        let store = NativeSaveStore(directory: directory)
        var profile = NativeSaveEnvelope()
        profile.progression.firstPlayTutorialComplete = true
        var state = NativeBoardState(tiles: [source, target])
        state.moves -= 1
        profile.recordPlayableRun(state, now: Date().timeIntervalSince1970)
        try store.save(profile)
        let stage = StageSession(columns: 5, directory: directory)
        _ = try stage.snapshot(1)
        stage.move(source, to: target, deliverCoins: false)
        let waiting = try stage.snapshot()
        let liveCheckpoint = try store.load()
        precondition(waiting.state.terminal?.kind == .complete && !waiting.resultPresentationReady)
        precondition(waiting.coins.count == 1 && waiting.coins[0].origin == target.cell)
        precondition(!stage.admitResult() && liveCheckpoint?.journeyRuns[1] != nil)
        let coin = waiting.coins[0].id
        if shouldArrive {
            precondition(stage.coinArrived(coin) == waiting.state.score + 100)
            precondition(stage.coinArrived(coin) == -1)
        } else {
            precondition(stage.gesture(7) && stage.gesture(7))
            precondition(stage.coinArrived(coin) == -1)
        }
        let terminal = try stage.snapshot()
        precondition(terminal.resultPresentationReady && terminal.coins.isEmpty)
        let expected = waiting.state.score + (shouldArrive ? 100 : 0)
        precondition(terminal.state.score == expected)
        let committed = try store.load()
        precondition(committed?.journeyRuns[1] == nil)
        precondition(committed?.progression.boardStats[1]?.highScore == terminal.resultScore)
    }
    FileHandle.standardError.write(Data("PASS final Wild coin blocks result commit, credits at arrival only, rejects duplicate and retired receipts\n".utf8))
}

func checkMeterDeliveryInput(in root: URL) throws {
    for mode: NativeRunMode in [.journey, .arcade] {
        let directory = root.appendingPathComponent("meter-input-\(mode.rawValue)", isDirectory: true)
        let store = NativeSaveStore(directory: directory)
        let tiles = [1, 2, 1, 3, 1].enumerated().map { index, value in
            NativeTile(id: "meter-input-\(index)", cell: .init(column: index, row: 3), value: value)
        }
        let state = NativeBoardState(tiles: tiles, mode: mode, moves: 49, wildMeter: 0.99,
                                     arcadeVariant: mode == .arcade ? .endurance : nil)
        var profile = NativeSaveEnvelope()
        profile.progression.firstPlayTutorialComplete = true
        profile.recordPlayableRun(state, now: Date().timeIntervalSince1970)
        try store.save(profile)
        let stage = StageSession(columns: 5, directory: directory, arcadeVariant: mode == .arcade ? 0 : nil)
        let opening = try stage.snapshot(1)
        precondition(opening.restored)
        stage.move(tiles[0], to: tiles[1])
        let charged = try stage.snapshot()
        precondition(charged.meterOpenPending)
        let checkpoint = directory.appendingPathComponent("state-v1.json")
        let beforeDelivery = try Data(contentsOf: checkpoint)
        precondition(stage.gesture(0, at: tiles[2].cell), "The pending meter queue blocked an existing die")
        let flight = try stage.snapshot(10)
        guard let carrier = flight.deliveryCell else { preconditionFailure("Missing captured meter drop") }
        precondition(!stage.gesture(6, at: carrier), "The flying Special was admitted as a drop target")
        precondition(stage.gesture(6, at: tiles[3].cell))
        precondition(stage.gesture(1, at: tiles[3].cell) && stage.gesture(3))
        _ = stage.gesture(5)
        precondition(stage.gesture(4))
        let stacked = try stage.snapshot()
        precondition(stacked.deliveryCell == carrier && stacked.state.tile(at: tiles[3].cell)?.value == 4)
        precondition(stacked.state.moves == opening.state.moves - 2)
        precondition(stage.gesture(8))
        let duringDelivery = try Data(contentsOf: checkpoint)
        precondition(duringDelivery == beforeDelivery, "A suspended carrier must not replace the coherent save")
        precondition(!stage.gesture(0, at: carrier), "The flying Special was admitted as a drag donor")

        // Landing between pickup and release must preserve the existing pointer owner.
        precondition(stage.gesture(0, at: tiles[1].cell))
        let landed = try stage.snapshot(5)
        precondition(landed.deliveryCell == nil && landed.state.tile(at: carrier)?.isWild == true)
        precondition(stage.gesture(6, at: carrier))
        precondition(stage.gesture(1, at: tiles[4].cell) && stage.gesture(3))
        _ = stage.gesture(5)
        precondition(stage.gesture(4))
        let afterLanding = try stage.snapshot()
        precondition(afterLanding.state.tile(at: tiles[4].cell)?.value == 4)
        precondition(afterLanding.state.moves == opening.state.moves - 3)
        let saved = try store.load()
        let resumed = saved?.resumedRun(mode: mode, board: 1)
        precondition(resumed?.tile(at: carrier)?.isWild == true && resumed?.moves == afterLanding.state.moves)
        precondition(stage.gesture(0, at: carrier) && stage.gesture(2))
    }
    FileHandle.standardError.write(Data("PASS Journey Backpack and Arcade Box admit ordinary moves through pending, flight and landing phases\n".utf8))
}

func checkDeveloperCardTools(in root: URL) throws {
    let directory = root.appendingPathComponent("dev-card-profile", isDirectory: true)
    let preview = root.appendingPathComponent("last-merge-probe", isDirectory: true)
    let store = NativeSaveStore(directory: directory)
    var profile = NativeSaveEnvelope()
    profile.progression.firstPlayTutorialComplete = true
    try store.save(profile)

    func command(_ fields: [String: Any]) throws -> [String: Any] {
        let data = try JSONSerialization.data(withJSONObject: fields)
        let reply = directory.path.withCString { path in
            String(decoding: data, as: UTF8.self).withCString { androidDeveloperCommand(path, $0) }
        }
        let decoded = try JSONSerialization.jsonObject(with: requireProjection(reply))
        return decoded as! [String: Any]
    }

    _ = try command(["operation": "show", "boards": [1, 3]])
    let revealed = try store.load()!
    precondition(revealed.progression.completedJourneyBoards == [1, 3])
    precondition(revealed.progression.announcedJourneyDice.contains(NativeJourneyContent.introductionID(board: 1)!))
    _ = try command(["operation": "hide", "boards": [3]])
    let hidden = try store.load()!
    precondition(hidden.progression.completedJourneyBoards == [1])
    precondition(hidden.progression.highestUnlockedJourneyBoard == 1)
    let reward = try command(["operation": "reward"])
    precondition(reward["name"] as? String == NativeJourneyContent.cardName(board: 1))
    let choices = try command(["operation": "lastMergeChoices"])
    precondition((choices["choices"] as? [[String: String]])?.count ==
                 NativeWildArchetype.allCases.count + NativeSpecialDiceRegistry.variants.count)
    let seeded = try command(["operation": "lastMerge", "choice": "bee", "previewDirectory": preview.path])
    precondition(seeded["board"] as? Int == 1)
    let stage = StageSession(columns: 5, directory: preview)
    let opening = try stage.snapshot(1)
    precondition(opening.restored && opening.state.moves == 49 && opening.state.activeTiles.count == 2)
    let ordinary = opening.state.activeTiles.first { !$0.isWild }!
    let wild = opening.state.activeTiles.first { $0.isWild }!
    precondition(wild.variant == "bee")
    stage.move(ordinary, to: wild)
    let finished = try stage.snapshot()
    precondition(finished.state.terminal?.kind == .complete)
    precondition(stage.admitResult())
    let after = try store.load()
    precondition(after == hidden, "Reward read and LAST MERGE must preserve the main profile")
    FileHandle.standardError.write(Data("PASS DEV Show Card, Hide Card, New Card projection and isolated LAST MERGE\n".utf8))
}
