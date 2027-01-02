import Foundation
import StackToSixGameplay
import StackToSixNativeState

/// Settings sends one explicit developer action to the canonical save owner.
@_cdecl("sts_android_developer_command")
public func androidDeveloperCommand(
    _ directory: UnsafePointer<CChar>?, _ request: UnsafePointer<CChar>?
) -> UnsafeMutablePointer<CChar>? {
    guard let directory, let request else { return nil }
    do {
        let data = Data(String(cString: request).utf8)
        guard let command = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let operation = command["operation"] as? String else { return nil }
        let store = NativeSaveStore(directory: URL(fileURLWithPath: String(cString: directory), isDirectory: true))
        var profile = try store.load() ?? NativeSaveEnvelope()
        let currentBoard = max(1, min(30, profile.progression.lastOpenedJourneyBoard ?? 1))
        var reply: [String: Any] = [:]
        switch operation {
        case "show", "hide":
            guard let boards = command["boards"] as? [Int], !boards.isEmpty,
                  boards.allSatisfy({ (1...30).contains($0) }) else { return nil }
            for board in Set(boards) {
                if operation == "show" {
                    profile.progression.completedJourneyBoards.insert(board)
                    if let id = NativeJourneyContent.introductionID(board: board) {
                        profile.progression.announceJourneyDie(id, board: board)
                    }
                } else {
                    profile.progression.resetDeveloperJourneyDieAnnouncement(board: board)
                    profile.progression.completedJourneyBoards.remove(board)
                    profile.progression.viewedJourneyBoards.remove(board)
                    profile.progression.boardStats.removeValue(forKey: board)
                    if profile.progression.lastOpenedJourneyBoard == board { profile.progression.lastOpenedJourneyBoard = nil }
                    if board == 3 { profile.progression.unlockedSpecialDice.remove("flower") }
                    if board == 11 { profile.progression.unlockedSpecialDice.remove("juice") }
                }
            }
            profile.progression.highestUnlockedJourneyBoard = max(1, profile.progression.completedJourneyBoards.max() ?? 1)
            if operation == "hide", boards.contains(where: { $0 <= 10 }) {
                profile.progression.reconcileDeveloperWildStarUnlock()
            }
            profile.savedAt = Date().timeIntervalSince1970
            try store.save(profile)
        case "reward":
            let score = profile.progression.boardStats[currentBoard]?.highScore ?? 0
            let stars = profile.progression.completedJourneyBoards.contains(currentBoard)
                ? profile.progression.journeyStars(board: currentBoard)
                : NativeJourneyContent.earnedStars(score: score, board: currentBoard)
            reply = ["board": currentBoard, "stars": stars,
                     "art": NativeJourneyContent.cardAsset(board: currentBoard, stars: stars, doubleDensity: true),
                     "name": NativeJourneyContent.cardName(board: currentBoard)]
        case "lastMergeChoices":
            let cores = NativeWildArchetype.allCases.map { ["label": String(describing: $0).capitalized, "id": $0.rawValue] }
            let variants = NativeSpecialDiceRegistry.variants.keys.sorted().map {
                ["label": $0 == "bloob-ball" ? "Gassy (BLOOB POD)" : $0, "id": $0]
            }
            reply = ["choices": cores + variants]
        case "lastMerge":
            guard let choice = command["choice"] as? String,
                  let previewDirectory = command["previewDirectory"] as? String else { return nil }
            let variant = NativeSpecialDiceRegistry.variants[choice]
            guard let archetype = variant?.archetype ?? NativeWildArchetype(rawValue: choice) else { return nil }
            let board = command["board"] as? Int ?? currentBoard
            guard (1...30).contains(board) else { return nil }
            let previewURL = URL(fileURLWithPath: previewDirectory, isDirectory: true).standardizedFileURL
            let liveURL = URL(fileURLWithPath: String(cString: directory), isDirectory: true).standardizedFileURL
            guard previewURL.lastPathComponent.hasPrefix("last-merge-"), previewURL != liveURL else { return nil }
            let state = NativeBoardState(columns: command["tablet"] as? Bool == true ? 7 : 5, tiles: [
                NativeTile(id: "dev-regular", cell: .init(column: 2, row: 4), value: 5),
                NativeTile(id: "dev-wild", cell: .init(column: 3, row: 4), value: 6,
                           archetype: archetype, variant: variant?.id)
            ], board: board, stage: board, moves: 49)
            var preview = NativeSaveEnvelope(settings: profile.settings, journeyRuns: [board: state])
            preview.settings.musicEnabled = false
            preview.progression.firstPlayTutorialComplete = true
            preview.progression.completedJourneyBoards = Set(1..<board)
            preview.progression.beginAttempt(mode: .journey, board: board)
            try NativeSaveStore(directory: previewURL).save(preview)
            reply = ["board": board]
        default:
            return nil
        }
        let encoded = try JSONSerialization.data(withJSONObject: reply)
        return strdup(String(decoding: encoded, as: UTF8.self))
    } catch {
        return nil
    }
}
