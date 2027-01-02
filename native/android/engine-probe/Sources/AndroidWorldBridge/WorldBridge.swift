import Foundation
import StackToSixGameplay
import StackToSixNativeState

@_cdecl("sts_android_world_layout")
public func worldLayout(
    _ bytes: UnsafeRawPointer?,
    _ count: Int32,
    _ world: Int32,
    _ width: Double,
    _ height: Double
) -> UnsafeMutablePointer<CChar>? {
    projectWorld(bytes, count: count, world: world, width: width, height: height,
                 profile: nil, returnBoard: nil)
}

@_cdecl("sts_android_saved_world_layout")
public func savedWorldLayout(
    _ bytes: UnsafeRawPointer?,
    _ count: Int32,
    _ world: Int32,
    _ width: Double,
    _ height: Double,
    _ directory: UnsafePointer<CChar>?,
    _ returnBoard: Int32
) -> UnsafeMutablePointer<CChar>? {
    do {
        let saved = try loadJourneyProfile(directory)
        let board = (1...30).contains(returnBoard) ? Int(returnBoard) : nil
        return projectWorld(bytes, count: count, world: world, width: width, height: height,
                            profile: saved, returnBoard: board)
    } catch { return nil }
}

/// Retain the same planner that produced the snapshot's first ambient flights.
@_cdecl("sts_android_world_session_layout")
public func worldSessionLayout(
    _ bytes: UnsafeRawPointer?, _ count: Int32, _ world: Int32, _ width: Double, _ height: Double,
    _ directory: UnsafePointer<CChar>?, _ returnBoard: Int32,
    _ session: UnsafeMutablePointer<UnsafeMutableRawPointer?>?
) -> UnsafeMutablePointer<CChar>? {
    do {
        let saved = try loadJourneyProfile(directory)
        let board = (1...30).contains(returnBoard) ? Int(returnBoard) : nil
        return projectWorld(bytes, count: count, world: world, width: width, height: height,
                            profile: saved, returnBoard: board, session: session)
    } catch { return nil }
}

@_cdecl("sts_android_world_ambient_next")
public func nextWorldAmbient(_ pointer: UnsafeMutableRawPointer?, _ world: Int32,
                             _ top: Double, _ bottom: Double, _ mask: Int32) -> UnsafeMutablePointer<CChar>? {
    guard let pointer, (1...3).contains(world), top.isFinite, bottom.isFinite, bottom > top,
          mask > 0, mask < (1 << 10) else { return nil }
    let layout = Unmanaged<NativeWorldLayouts>.fromOpaque(pointer).takeUnretainedValue()
    let ids = (0..<10).filter { (mask & (1 << $0)) != 0 }
    let plans = world == 1 ? layout.nextBees(ids: ids)
        : layout.nextAmbient(world: Int(world), top: top, bottom: bottom, ids: ids)
    guard let plans, plans.count == ids.count,
          let encoded = try? JSONSerialization.data(withJSONObject: plans) else { return nil }
    return strdup(String(decoding: encoded, as: UTF8.self))
}

@_cdecl("sts_android_world_ambient_release")
public func releaseWorldAmbient(_ pointer: UnsafeMutableRawPointer?) {
    if let pointer { Unmanaged<NativeWorldLayouts>.fromOpaque(pointer).release() }
}

@_cdecl("sts_android_journey_count")
public func savedJourneyCount(_ directory: UnsafePointer<CChar>?) -> UnsafeMutablePointer<CChar>? {
    do {
        let completed = try loadJourneyProfile(directory)?.progression.completedJourneyBoards ?? []
        let worlds = (1...3).map { world in
            ((world * 10 - 9)...(world * 10)).filter(completed.contains).count
        }
        let bytes = try JSONEncoder().encode(worlds)
        return strdup(String(decoding: bytes, as: UTF8.self))
    } catch { return nil }
}

private func loadJourneyProfile(_ directory: UnsafePointer<CChar>?) throws -> NativeSaveEnvelope? {
    guard let directory else { return nil }
    let path = String(cString: directory)
    return try NativeSaveStore(directory: URL(fileURLWithPath: path, isDirectory: true)).load()
}

/// The selection UI reads and acknowledges the same durable receipt as iOS.
@_cdecl("sts_android_tutorial_farewell")
public func tutorialFarewell(_ directory: UnsafePointer<CChar>?, _ acknowledge: Int32) -> Int32 {
    guard let directory else { return 0 }
    let store = NativeSaveStore(directory: URL(fileURLWithPath: String(cString: directory), isDirectory: true))
    do {
        guard var envelope = try store.load(), envelope.progression.firstPlayTutorialComplete,
              envelope.progression.tutorialFarewellPending else {
            return acknowledge == 0 ? 0 : 1
        }
        if acknowledge != 0 {
            envelope.progression.tutorialFarewellPending = false
            envelope.savedAt = Date().timeIntervalSince1970
            try store.save(envelope)
        }
        return 1
    } catch { return 0 }
}

private func projectWorld(
    _ bytes: UnsafeRawPointer?,
    count: Int32,
    world: Int32,
    width: Double,
    height: Double,
    profile: NativeSaveEnvelope?,
    returnBoard: Int?,
    session: UnsafeMutablePointer<UnsafeMutableRawPointer?>? = nil
) -> UnsafeMutablePointer<CChar>? {
    guard let bytes, count > 0, count <= 2_000_000, (1...3).contains(world),
          width.isFinite, height.isFinite, width > 0, height > 0 else { return nil }
    do {
        let authored = try NativeWorldLayouts(data: Data(bytes: bytes, count: Int(count)))
        let progression = profile?.progression ?? NativeProgressionState()
        var resumable = Set(profile?.journeyRuns.keys.filter { profile?.resumedRun(mode: .journey, board: $0) != nil } ?? [])
        if let firstPlay = profile?.firstPlayRun, firstPlay.mode == .journey,
           firstPlay.terminal == nil, !progression.firstPlayTutorialComplete {
            resumable.insert(firstPlay.board)
        }
        var snapshot = try authored.snapshot(
            world: Int(world), width: width, height: height, generation: 1,
            progression: progression, resumableBoards: resumable, returnBoard: returnBoard
        )
        snapshot["firstPlayTutorialComplete"] = progression.firstPlayTutorialComplete
        snapshot["resumableBoardIDs"] = resumable.sorted()
        var cardHistory: [String: [String: [[String: Any]]]] = [:]
        for board in (Int(world) * 10 - 9)...(Int(world) * 10) {
            guard progression.completedJourneyBoards.contains(board),
                  let stats = progression.boardStats[board] else { continue }
            func history(_ stored: [NativeJourneyStatPoint]?, best: Int,
                         format: (Int) -> String) -> [[String: Any]] {
                let points = stored ?? (best > 0 ? [.init(value: best, date: nil)] : [])
                return points.sorted {
                    $0.value != $1.value ? $0.value > $1.value : ($0.date ?? 0) > ($1.date ?? 0)
                }.prefix(3).map { point in
                    var row: [String: Any] = ["value": format(point.value)]
                    if let date = point.date, date.isFinite, abs(date) < 9e12 {
                        row["timestampMillis"] = Int64((date * 1_000).rounded())
                    }
                    return row
                }
            }
            cardHistory[String(board)] = [
                "scores": history(stats.scoreHistory, best: stats.highScore, format: { NativeScoreDisplay.text($0) }),
                "combos": history(stats.comboHistory, best: stats.longestCombo, format: { NativeComboDisplay.text($0) })
            ]
        }
        snapshot["journeyCardHistory"] = cardHistory
        let serialized = try JSONSerialization.data(withJSONObject: snapshot, options: [.sortedKeys])
        guard let result = strdup(String(decoding: serialized, as: UTF8.self)) else { return nil }
        if let session { session.pointee = Unmanaged.passRetained(authored).toOpaque() }
        return result
    } catch {
        return nil
    }
}
