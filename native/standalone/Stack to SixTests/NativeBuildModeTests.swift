import XCTest
import UIKit
import StackToSixNativeState
@testable import Stack_to_Six

@MainActor
final class NativeBuildModeTests: XCTestCase {
    func testBuildCapabilityControlsSettingsAndDurableDeveloperMutation() async throws {
        #if DEBUG
        XCTAssertTrue(NativeBuildMode.developerToolsAvailable)
        #else
        XCTAssertFalse(NativeBuildMode.developerToolsAvailable)
        #endif
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent("build-mode-\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: directory) }
        let store = NativeSaveStore(directory: directory)
        var seed = NativeSaveEnvelope(settings: .init(gameSoundsEnabled: false, musicEnabled: false, hapticsEnabled: false))
        seed.progression.firstPlayTutorialComplete = true
        try store.save(seed)
        let bootstrap = try NativeBootstrap(root: NativeTestResources.root, store: store, showStudioIntro: false)
        let host = UIViewController()
        let window = UIWindow(frame: CGRect(x: 0, y: 0, width: 390, height: 844))
        window.rootViewController = host; window.makeKeyAndVisible()
        bootstrap.start(in: host)
        defer { bootstrap.dispose(); window.isHidden = true; window.rootViewController = nil }
        let app = try XCTUnwrap(host.children.first as? NativeAppController)
        XCTAssertEqual(app.settingsView.developer.isHidden, !NativeBuildMode.developerToolsAvailable)
        app.navigate(.settings, interrupt: true)
        let deadline = Date().addingTimeInterval(5)
        while app.transitioning && Date() < deadline { try await Task.sleep(for: .milliseconds(20)) }
        XCTAssertEqual(app.route, .settings); XCTAssertFalse(app.transitioning)
        XCTAssertEqual(app.settingsView.developer.isHidden, !NativeBuildMode.developerToolsAvailable)
        try bootstrap.applyDeveloperProgress(.show, values: ["2"])
        let saved = try XCTUnwrap(store.load())
        XCTAssertEqual(saved.progression.completedJourneyBoards.contains(2), NativeBuildMode.developerToolsAvailable)
        XCTAssertEqual(saved.settings, seed.settings)
        #if !DEBUG
        app.settingsView.onDeveloper?(app.settingsView.presentationEpoch)
        XCTAssertFalse(app.settingsView.developerPanelVisible)
        XCTAssertFalse(app.admitsDeveloperAction(epoch: app.settingsView.presentationEpoch))
        app.settingsView.setDeveloperPanelVisible(true)
        XCTAssertFalse(app.settingsView.developerPanelVisible)
        bootstrap.launchDeveloperBoard(2)
        XCTAssertEqual(app.route, .settings)
        try bootstrap.applyDeveloperProgress(.reset, values: ["arcade"])
        XCTAssertEqual(try store.load(), saved)
        #endif
    }
}
