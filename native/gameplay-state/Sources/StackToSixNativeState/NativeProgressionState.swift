import Foundation
import StackToSixGameplay

public struct NativeSettingsPreferences: Codable, Equatable, Sendable {
    public var gameSoundsEnabled = true
    public var musicEnabled = true
    public var hapticsEnabled = true
    public init(gameSoundsEnabled: Bool = true, musicEnabled: Bool = true, hapticsEnabled: Bool = true) {
        self.gameSoundsEnabled = gameSoundsEnabled; self.musicEnabled = musicEnabled; self.hapticsEnabled = hapticsEnabled
    }
}
public struct NativeJourneyStatPoint: Codable, Equatable, Sendable {
    public let value:Int
    /// Nil only for a retained best imported from a save without result dates.
    public let date:TimeInterval?
    /// Completed Arcade rounds for this exact result; nil in legacy/Journey records.
    public let roundsWon:Int?
    public init(value:Int,date:TimeInterval?,roundsWon:Int?=nil){self.value=value;self.date=date;self.roundsWon=roundsWon}
    public static func recording(_ point:Self,in history:[Self]?,legacyBest:Int)->[Self] {
        var result=history ?? (legacyBest>0 ? [.init(value:legacyBest,date:nil)]:[])
        result.append(point)
        return Array(result.sorted {a,b in a.value != b.value ? a.value>b.value:(a.date ?? 0)>(b.date ?? 0)}.prefix(10))
    }
}

public struct NativeBoardStats: Codable, Equatable, Sendable {
    public var highScore = 0
    public var longestCombo = 0
    /// Recent clears also retain scores that fall outside the stage's best scores.
    public var recentScoreHistory:[NativeJourneyStatPoint]?
    var recentScores:[NativeJourneyStatPoint] {
        recentScoreHistory ?? scoreHistory ?? (highScore > 0 ? [.init(value:highScore,date:nil)]:[])
    }
    public var scoreHistory:[NativeJourneyStatPoint]?
    public var comboHistory:[NativeJourneyStatPoint]?
    public var cubesCracked = 0
    public var timesPlayed = 0
    public var lastPlayed: TimeInterval = 0
    /// Durable best COMPLETION award. Nil identifies pre-ranking saves only.
    public var awardedStars: Int?
    public var starRankingVersion: Int?
    public init() {}
}
public struct NativeArcadeStats: Codable, Equatable, Sendable {
    public var highScore = 0
    public var longestCombo = 0
    public var scoreHistory:[NativeJourneyStatPoint]?
    public var comboHistory:[NativeJourneyStatPoint]?
    /// Legacy comboHistory mixes stage clears with finished runs.
    public var completedComboHistory:[NativeJourneyStatPoint]?
    public var cubesCracked = 0
    public var highestStageOpened = 1
    public var lastPlayed: TimeInterval = 0
    public init() {}
}
/// Journey `unlocked` means completed artwork; `interim` is the next playable board.
/// Each World has its own interim, exactly as reconcileJourneyWorldInterims.
public struct NativeProgressionState: Codable, Equatable, Sendable {
    public var completedJourneyBoards: Set<Int> = []
    public var viewedJourneyBoards: Set<Int> = []
    public var boardStats: [Int: NativeBoardStats] = [:]
    public var latestJourneyScores:[NativeJourneyStatPoint] {
        latestJourneyResults(limit:2).map(\.point)
    }
    public func latestJourneyResults(limit:Int)->[(board:Int,point:NativeJourneyStatPoint)] {
        let results=boardStats.flatMap { board,stats in
            stats.recentScores.map { (board:board,point:$0) }
        }
        return Array(results.sorted { lhs,rhs in
            lhs.point == rhs.point ? lhs.board > rhs.board : Self.recentScoreFirst(lhs.point,rhs.point)
        }.prefix(limit))
    }
    private static func recentScoreFirst(_ lhs:NativeJourneyStatPoint,_ rhs:NativeJourneyStatPoint)->Bool {
        let left=lhs.date ?? -.infinity,right=rhs.date ?? -.infinity
        return left == right ? lhs.value > rhs.value : left > right
    }
    public var arcadeStats = NativeArcadeStats()
    public var arcadeVariantStats: [String: NativeArcadeStats] = [:]
    public func arcadeStats(for variant: NativeArcadeVariant) -> NativeArcadeStats {
        variant == .endurance ? arcadeStats : (arcadeVariantStats[variant.rawValue] ?? NativeArcadeStats())
    }
    /// One records projection for the Arcade hub, in-game history, and best-score baseline.
    /// Old rows without proof of a cleared round remain stored until a qualifying
    /// result replaces the history, but cannot set a displayed record.
    public func arcadeRecords(for variant: NativeArcadeVariant) -> NativeArcadeStats {
        var records = arcadeStats(for: variant)
        let savedScores = records.scoreHistory ?? []
        let eligibleScores = savedScores.filter { ($0.roundsWon ?? 0) > 0 }
        let ineligibleDates = Set(savedScores.filter { ($0.roundsWon ?? 0) == 0 }.compactMap(\.date))
        var verifiedRoundsByDate: [TimeInterval: Int] = [:]
        for score in eligibleScores {
            if let date = score.date, let rounds = score.roundsWon, !ineligibleDates.contains(date) {
                verifiedRoundsByDate[date] = min(verifiedRoundsByDate[date] ?? rounds, rounds)
            }
        }
        records.scoreHistory = records.scoreHistory.map { _ in eligibleScores }
        records.completedComboHistory = records.completedComboHistory?.compactMap { combo in
            if let rounds = combo.roundsWon { return rounds > 0 ? combo : nil }
            guard let date = combo.date, let rounds = verifiedRoundsByDate[date] else { return nil }
            return NativeJourneyStatPoint(value: combo.value, date: date, roundsWon: rounds)
        }
        records.highScore = eligibleScores.map(\.value).max() ?? 0
        records.longestCombo = records.completedComboHistory?.map(\.value).max() ?? 0
        return records
    }
    public mutating func resetArcadeStats(for variant: NativeArcadeVariant) {
        if variant == .endurance { arcadeStats = .init() } else { arcadeVariantStats.removeValue(forKey: variant.rawValue) }
    }
    private mutating func setArcadeStats(_ stats: NativeArcadeStats, for variant: NativeArcadeVariant) {
        if variant == .endurance { arcadeStats = stats } else { arcadeVariantStats[variant.rawValue] = stats }
    }
    public var highestUnlockedJourneyBoard = 1
    public var lastOpenedJourneyBoard: Int?
    public var firstPlayTutorialComplete = false
    /// Nil: never enqueued (including old saves); true: pending; false: acknowledged.
    private var tutorialFarewellReceipt:Bool?
    public var tutorialFarewellPending:Bool {
        get {tutorialFarewellReceipt == true}
        set {tutorialFarewellReceipt=newValue}
    }
    public mutating func enqueueTutorialFarewell() {
        if tutorialFarewellReceipt == nil {tutorialFarewellReceipt=true}
    }
    public mutating func resetTutorialFarewell() {tutorialFarewellReceipt=nil}
    public var journeyIntroSeen = false
    /// First admitted tutorial collection visit owns the entire one-shot walkthrough.
    public var tutorialCollectionGuidanceSeen = false
    public var unlockedSpecialDice: Set<String> = []
    public private(set) var announcedJourneyDice: Set<String> = []
    public private(set) var journeyDiceUnlockOrder:[String] = []
    public private(set) var unreadJourneyDice: Set<String> = []
    /// A landed eligible Journey die is the only producer; detail opening or a completed collection visit to its visible card consumes unread state.
    @discardableResult public mutating func announceJourneyDie(_ id:String,board:Int)->Bool {
        guard NativeJourneyContent.worldRewardPool(board:board).contains(id),
              announcedJourneyDice.insert(id).inserted else{return false}
        journeyDiceUnlockOrder.append(id)
        unreadJourneyDice.insert(id);return true
    }
    public mutating func readJourneyDie(_ id:String){unreadJourneyDice.remove(id)}
    /// DEV Hide re-arms only the die introduced by the selected Unit.
    public mutating func resetDeveloperJourneyDieAnnouncement(board:Int) {
        guard let id=NativeJourneyContent.introductionID(board:board) else{return}
        announcedJourneyDice.remove(id)
        journeyDiceUnlockOrder.removeAll{$0==id}
        unreadJourneyDice.remove(id)
    }
    public private(set) var wildStarUnlocked = false
    public init() {}
    private enum CodingKeys:String,CodingKey {case journeyDiceUnlockOrder,completedJourneyBoards,viewedJourneyBoards,boardStats,arcadeStats,arcadeVariantStats,highestUnlockedJourneyBoard,lastOpenedJourneyBoard,firstPlayTutorialComplete,journeyIntroSeen,tutorialCollectionGuidanceSeen,unlockedSpecialDice,wildStarUnlocked,announcedJourneyDice,unreadJourneyDice
        case tutorialFarewellReceipt = "tutorialFarewellPending"
    }
    public init(from decoder:Decoder) throws {
        let fields=try decoder.container(keyedBy:CodingKeys.self)
        completedJourneyBoards=try fields.decode(Set<Int>.self,forKey:.completedJourneyBoards)
        viewedJourneyBoards=try fields.decode(Set<Int>.self,forKey:.viewedJourneyBoards)
        boardStats=try fields.decode([Int:NativeBoardStats].self,forKey:.boardStats)
        arcadeStats=try fields.decode(NativeArcadeStats.self,forKey:.arcadeStats)
        arcadeVariantStats=try fields.decodeIfPresent([String:NativeArcadeStats].self,forKey:.arcadeVariantStats) ?? [:]
        highestUnlockedJourneyBoard=try fields.decode(Int.self,forKey:.highestUnlockedJourneyBoard)
        lastOpenedJourneyBoard=try fields.decodeIfPresent(Int.self,forKey:.lastOpenedJourneyBoard)
        firstPlayTutorialComplete=try fields.decode(Bool.self,forKey:.firstPlayTutorialComplete)
        tutorialFarewellReceipt=try fields.decodeIfPresent(Bool.self,forKey:.tutorialFarewellReceipt)
        tutorialCollectionGuidanceSeen=try fields.decodeIfPresent(Bool.self,forKey:.tutorialCollectionGuidanceSeen) ?? firstPlayTutorialComplete
        journeyIntroSeen=try fields.decodeIfPresent(Bool.self,forKey:.journeyIntroSeen) ?? (!viewedJourneyBoards.isEmpty || !completedJourneyBoards.isEmpty || lastOpenedJourneyBoard != nil)
        unlockedSpecialDice=try fields.decodeIfPresent(Set<String>.self,forKey:.unlockedSpecialDice) ?? []
        wildStarUnlocked=try fields.decodeIfPresent(Bool.self,forKey:.wildStarUnlocked) ?? false
        unreadJourneyDice=try fields.decodeIfPresent(Set<String>.self,forKey:.unreadJourneyDice) ?? []
        if let known=try fields.decodeIfPresent(Set<String>.self,forKey:.announcedJourneyDice) {announcedJourneyDice=known}
        else {
            // Older progression fields describe eligibility, never an actual drop.
            // Retain any explicit unread receipt, but do not invent discoveries
            // from opened/completed Units or legacy special-die unlock thresholds.
            announcedJourneyDice=unreadJourneyDice
        }
        if let order=try fields.decodeIfPresent([String].self,forKey:.journeyDiceUnlockOrder) {
            journeyDiceUnlockOrder=order
        } else {
            // Legacy sets have no exact discovery chronology. Prefer the earliest
            // available introduction-board stat date, then stable introduction order.
            let introductions=(1...30).compactMap{board in NativeJourneyContent.introductionID(board:board).map{(board,$0)}}
            let ranks=Dictionary(uniqueKeysWithValues:introductions.enumerated().map{($0.element.1,$0.offset)})
            func date(_ id:String)->Double {
                guard let board=introductions.first(where:{$0.1==id})?.0,let stats=boardStats[board] else{return .greatestFiniteMagnitude}
                let dates=(stats.scoreHistory ?? []).compactMap(\.date)+(stats.comboHistory ?? []).compactMap(\.date)+(stats.lastPlayed>0 ? [stats.lastPlayed]:[])
                return dates.min() ?? .greatestFiniteMagnitude
            }
            journeyDiceUnlockOrder=announcedJourneyDice.sorted{a,b in
                let first=date(a),second=date(b)
                if first != second {return first<second}
                let ar=ranks[a] ?? Int.max,br=ranks[b] ?? Int.max
                return ar != br ? ar<br:a<b
            }
        }
        // Freeze old earned stars before the new score thresholds can reinterpret
        // a collection. Never infer an award for an unfinished/failed board.
        for board in completedJourneyBoards where (1...30).contains(board) {
            var stats=boardStats[board] ?? NativeBoardStats()
            if stats.awardedStars == nil {
                stats.awardedStars=max(1,NativeJourneyContent.legacyEarnedStars(score:stats.highScore,board:board))
                stats.starRankingVersion=0
                boardStats[board]=stats
            }
        }
    }
    public func journeyStars(board:Int)->Int {
        guard (1...30).contains(board),completedJourneyBoards.contains(board) else{return 0}
        let stats=boardStats[board] ?? NativeBoardStats()
        return max(1,min(3,stats.awardedStars ?? NativeJourneyContent.legacyEarnedStars(score:stats.highScore,board:board)))
    }
    /// Star begins at Forest Unit2; completing Unit1 reaches that unlock. Default interim Unit1,
    /// tutorial completion, Arcade progress and other Worlds do not grant Star.
    /// The optional latch preserves legacy evidence across later World changes.
    public var hasUnlockedWildStar:Bool {
        wildStarUnlocked || completedJourneyBoards.contains(where:{(1...10).contains($0)}) ||
        boardStats.contains(where:{(2...10).contains($0.key) && $0.value.timesPlayed>0}) ||
        lastOpenedJourneyBoard.map{(2...10).contains($0)} == true ||
        (2...10).contains(highestUnlockedJourneyBoard)
    }
    /// DEV card removal revokes the latch too; normal progression never does.
    public mutating func reconcileDeveloperWildStarUnlock() {
        wildStarUnlocked = false
        wildStarUnlocked = hasUnlockedWildStar
    }
    public func interimBoard(world: Int) -> Int? {
        guard (1...3).contains(world) else { return nil }
        let range = ((world - 1) * 10 + 1)...(world * 10)
        guard !range.allSatisfy(completedJourneyBoards.contains) else { return nil }
        let highest = range.filter(completedJourneyBoards.contains).max() ?? (range.lowerBound - 1)
        return range.first { !completedJourneyBoards.contains($0) && $0 > highest }
            ?? range.first { !completedJourneyBoards.contains($0) }
    }
    public func isPlayable(board: Int) -> Bool {
        (1...30).contains(board) && (completedJourneyBoards.contains(board) || interimBoard(world: (board - 1) / 10 + 1) == board)
    }
    public mutating func markViewed(board: Int) { if (1...30).contains(board) { viewedJourneyBoards.insert(board) } }
    public mutating func beginAttempt(mode: NativeRunMode, board: Int, arcadeVariant: NativeArcadeVariant = .endurance, now: TimeInterval = Date().timeIntervalSince1970) {
        guard board >= 1 else { return }
        if mode == .journey {
            guard isPlayable(board: board) else { return }
            wildStarUnlocked = hasUnlockedWildStar || (2...10).contains(board)
            lastOpenedJourneyBoard = board
            var stats = boardStats[board] ?? NativeBoardStats()
            stats.timesPlayed += 1; stats.lastPlayed = now; boardStats[board] = stats
        } else {
            wildStarUnlocked = hasUnlockedWildStar
            var stats = arcadeStats(for: arcadeVariant)
            stats.highestStageOpened = max(stats.highestStageOpened, board)
            stats.lastPlayed = now
            setArcadeStats(stats, for: arcadeVariant)
        }
    }
    /// Called once by the result owner for a committed attempt, never from animation completion.
    public mutating func finishAttempt(mode: NativeRunMode, board: Int, score: Int, longestCombo: Int, cubesCracked: Int, clean: Bool, arcadeVariant: NativeArcadeVariant = .endurance, now: TimeInterval = Date().timeIntervalSince1970) {
        guard board >= 1, score >= 0, longestCombo >= 0, cubesCracked >= 0 else { return }
        if mode == .arcade {
            wildStarUnlocked = hasUnlockedWildStar
            var stats = arcadeStats(for: arcadeVariant)
            // A real clear queues the next round. Its numbered board is the
            // run-local receipt used by the terminal Clean Board summary.
            let roundsWon = board - 1
            if !clean, roundsWon > 0 {
                let ranked = arcadeRecords(for: arcadeVariant)
                stats.scoreHistory = NativeJourneyStatPoint.recording(.init(value:score,date:now,roundsWon:roundsWon),
                    in:ranked.scoreHistory,legacyBest:0)
                stats.highScore = max(ranked.highScore, score)
                stats.completedComboHistory = NativeJourneyStatPoint.recording(
                    .init(value:longestCombo,date:now,roundsWon:roundsWon),in:ranked.completedComboHistory,legacyBest:0)
                stats.longestCombo = max(ranked.longestCombo, longestCombo)
            }
            stats.cubesCracked += cubesCracked; stats.lastPlayed = now
            if clean { stats.highestStageOpened = max(stats.highestStageOpened, board + 1) }
            setArcadeStats(stats, for: arcadeVariant)
            return
        }
        // A failed Journey attempt has no result statistics. beginAttempt already
        // records the visit; result cleanup still retires its checkpoint normally.
        guard clean,(1...30).contains(board) else { return }
        let previousStars=journeyStars(board:board)
        wildStarUnlocked = hasUnlockedWildStar || (2...10).contains(board)
        var stats = boardStats[board] ?? NativeBoardStats()
        stats.awardedStars=max(previousStars,NativeJourneyContent.earnedStars(score:score,board:board,completed:clean))
        stats.starRankingVersion=NativeJourneyContent.starRankingVersion
        let result=NativeJourneyStatPoint(value:score,date:now)
        stats.recentScoreHistory=Array(([result]+stats.recentScores).sorted(by:Self.recentScoreFirst).prefix(3))
        stats.scoreHistory=NativeJourneyStatPoint.recording(result,in:stats.scoreHistory,legacyBest:stats.highScore)
        stats.comboHistory=NativeJourneyStatPoint.recording(.init(value:longestCombo,date:now),in:stats.comboHistory,legacyBest:stats.longestCombo)
        stats.highScore = max(stats.highScore, score); stats.longestCombo = max(stats.longestCombo, longestCombo)
        stats.cubesCracked += cubesCracked; stats.lastPlayed = now; boardStats[board] = stats
        if clean {
            completedJourneyBoards.insert(board)
            highestUnlockedJourneyBoard = max(highestUnlockedJourneyBoard, board)
        }
    }
}
