import UIKit
import XCTest
@testable import Stack_to_Six

@MainActor
final class NativePortraitPromptTests: XCTestCase {
    func testPromptCentersTwoHandedArtworkAndWhiteInstructionOnBlack() throws {
        let prompt = NativePortraitPromptView(resourceRoot: NativeTestResources.root)
        prompt.frame = CGRect(x: 0, y: 0, width: 820, height: 1180)
        prompt.layoutIfNeeded()

        let instruction = try XCTUnwrap(prompt.subviews.compactMap { $0 as? UIStackView }.first)
        let heading = try XCTUnwrap(instruction.arrangedSubviews.compactMap { $0 as? UILabel }.first)
        let illustration = try XCTUnwrap(instruction.arrangedSubviews.compactMap { $0 as? UIImageView }.first)

        XCTAssertEqual(prompt.backgroundColor, .black)
        XCTAssertEqual(heading.textColor, .white)
        XCTAssertEqual(heading.text, "Turn your iPad upright to play")
        XCTAssertNotNil(illustration.image)
        XCTAssertLessThan(illustration.frame.maxY, heading.frame.minY)
        XCTAssertEqual(instruction.frame.midX, prompt.bounds.midX, accuracy: 1)
        XCTAssertEqual(instruction.frame.midY, prompt.bounds.midY, accuracy: 1)
        XCTAssertEqual(illustration.animationDuration, 2.4, accuracy: 0.001)
    }

    func testDetachingPromptReleasesPlaybackFrames() throws {
        let host = UIViewController()
        let window = UIWindow(frame: CGRect(x: 0, y: 0, width: 820, height: 1180))
        window.rootViewController = host
        window.makeKeyAndVisible()
        defer {
            window.isHidden = true
            window.rootViewController = nil
        }
        let prompt = NativePortraitPromptView(resourceRoot: NativeTestResources.root)
        host.view.addSubview(prompt)
        let instruction = try XCTUnwrap(prompt.subviews.compactMap { $0 as? UIStackView }.first)
        let illustration = try XCTUnwrap(instruction.arrangedSubviews.compactMap { $0 as? UIImageView }.first)
        let poster = try XCTUnwrap(illustration.image)
        illustration.animationImages = [poster, poster]
        illustration.startAnimating()

        prompt.removeFromSuperview()

        XCTAssertFalse(illustration.isAnimating)
        XCTAssertNil(illustration.animationImages)
        XCTAssertEqual(illustration.image, poster)
    }
}
