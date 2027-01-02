import Foundation
import AndroidWorldBridge
import StackToSixGameplay
import StackToSixNativeState

if CommandLine.arguments.count == 3, CommandLine.arguments[1] == "--developer-card-tools" {
    let directory = URL(fileURLWithPath: CommandLine.arguments[2], isDirectory: true)
    try checkDeveloperCardTools(in: directory)
    exit(0)
}

let source = NativeTile(id: "source", cell: .init(column: 0, row: 0), value: 1)
let target = NativeTile(id: "target", cell: .init(column: 1, row: 0), value: 2)
let blocker = NativeTile(id: "blocker", cell: .init(column: 2, row: 0), value: 4)
let engine = NativeGameplayEngine(state: .init(tiles: [source, target, blocker], rngState: 42))

precondition(engine.beginDrag(tileID: target.id))
let rejected = engine.drop(target: target.cell, now: 1)
precondition(!rejected.accepted && rejected.state.moves == 50 && rejected.state.tiles.count == 3)

precondition(engine.beginDrag(tileID: source.id))
let result = engine.drop(target: target.cell, now: 2)
precondition(result.accepted)
precondition(result.state.tiles.first(where: { $0.id == target.id })?.value == 3)

let opening = NativeBoardFactory.make(mode: .journey, board: 1, generation: 1, seed: 42, tutorial: true)
precondition(opening.columns == 5 && opening.rows == 9 && opening.tiles.count == 45)
guard CommandLine.arguments.count == 2 else {
    fatalError("Pass a dedicated directory for the Android engine probe save")
}
let directory = URL(fileURLWithPath: CommandLine.arguments[1], isDirectory: true)
let store = NativeSaveStore(directory: directory)
let written = try store.save(NativeSaveEnvelope(journeyRuns: [1: opening]))
let restored = try store.load()?.journeyRuns[1]
precondition(written && restored == opening)
let layouts = try NativeWorldLayouts()
try checkWorldAmbientBridge(layouts)
let forest = try layouts.snapshot(world: 1, width: 390, height: 844, generation: 1, progression: .init())
let forestUnits = forest["units"] as? [[String: Any]]
precondition(forestUnits?.count == 10)

try checkStageBridge(in: directory)
try checkDeveloperCardTools(in: directory)
try checkTntSuspendedCheckpoint(in: directory)
try checkArcadeBridge(in: directory)
try checkHUDCoinBridge(in: directory)
try checkMeterDeliveryInput(in: directory)

struct MoveTrace: Encodable {
    let opening: NativeBoardState
    let forestUnits: Int
    let savedOpeningRestored: Bool
    let rejectedSelfDrop: Bool
    let moves: Int
    let score: Int
    let combo: Int
    let meter: Double
    let tiles: [NativeTile]
    let events: [String]
}

let trace = MoveTrace(
    opening: opening,
    forestUnits: forestUnits?.count ?? 0,
    savedOpeningRestored: restored == opening,
    rejectedSelfDrop: !rejected.accepted,
    moves: result.state.moves,
    score: result.state.score,
    combo: result.state.combo,
    meter: result.state.wildMeter,
    tiles: result.state.tiles.sorted { $0.id < $1.id },
    events: result.events.map { $0.kind.rawValue }
)
let writer = JSONEncoder()
writer.outputFormatting = [.sortedKeys]
print(String(decoding: try writer.encode(trace), as: UTF8.self))
