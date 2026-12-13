import ImageIO
import UIKit

@MainActor
final class NativePortraitPromptView: UIView {
    private static let animationPath = "assets/ui/ipad-rotation/turn-ipad.gif"
    private static let maximumFrames = 60
    private let animationSource: CGImageSource?
    private let illustration = UIImageView()

    init(resourceRoot: URL?) {
        animationSource = resourceRoot.flatMap {
            CGImageSourceCreateWithURL($0.appendingPathComponent(Self.animationPath) as CFURL, nil)
        }
        super.init(frame: .zero)
        backgroundColor = .black
        accessibilityIdentifier = "native.startup.portraitPrompt"

        let artwork = resourceRoot.map { JimiV9Artwork(resourceRoot: $0) }
        let font = artwork?.font(size: 32, weight: "ExtraBold") ?? .boldSystemFont(ofSize: 32)
        let heading = UILabel()
        heading.text = "Turn your iPad upright to play"
        heading.textColor = .white
        heading.font = UIFontMetrics(forTextStyle: .title2).scaledFont(for: font)
        heading.adjustsFontForContentSizeCategory = true
        heading.textAlignment = .center
        heading.numberOfLines = 0
        heading.accessibilityTraits = .header

        if let source = animationSource, CGImageSourceGetCount(source) > 0 {
            let portraitFrame = min(38, CGImageSourceGetCount(source) - 1)
            illustration.image = CGImageSourceCreateImageAtIndex(source, portraitFrame, nil).map { UIImage(cgImage: $0) }
        }
        illustration.contentMode = .scaleAspectFit
        illustration.animationRepeatCount = 0
        illustration.animationDuration = 2.4

        let instruction = UIStackView(arrangedSubviews: [illustration, heading])
        instruction.axis = .vertical
        instruction.alignment = .center
        instruction.spacing = 12
        instruction.translatesAutoresizingMaskIntoConstraints = false
        addSubview(instruction)

        let preferredWidth = illustration.widthAnchor.constraint(equalToConstant: illustration.image == nil ? 0 : 266)
        preferredWidth.priority = .defaultHigh
        let center = safeAreaLayoutGuide
        NSLayoutConstraint.activate([
            instruction.centerXAnchor.constraint(equalTo: center.centerXAnchor),
            instruction.centerYAnchor.constraint(equalTo: center.centerYAnchor),
            instruction.leadingAnchor.constraint(greaterThanOrEqualTo: center.leadingAnchor, constant: 24),
            instruction.trailingAnchor.constraint(lessThanOrEqualTo: center.trailingAnchor, constant: -24),
            instruction.topAnchor.constraint(greaterThanOrEqualTo: center.topAnchor, constant: 16),
            instruction.bottomAnchor.constraint(lessThanOrEqualTo: center.bottomAnchor, constant: -16),
            illustration.widthAnchor.constraint(lessThanOrEqualTo: center.widthAnchor, multiplier: 0.6),
            illustration.heightAnchor.constraint(equalTo: illustration.widthAnchor),
            preferredWidth
        ])
    }

    required init?(coder: NSCoder) { nil }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        let notifications = NotificationCenter.default
        notifications.removeObserver(self)
        guard window != nil else {
            stopMotion(nil)
            return
        }
        notifications.addObserver(
            self, selector: #selector(refreshMotion(_:)), name: UIApplication.didBecomeActiveNotification, object: nil
        )
        notifications.addObserver(
            self, selector: #selector(stopMotion(_:)), name: UIApplication.willResignActiveNotification, object: nil
        )
        notifications.addObserver(
            self, selector: #selector(refreshMotion(_:)), name: UIAccessibility.reduceMotionStatusDidChangeNotification, object: nil
        )
        refreshMotion(nil)
    }

    @objc private func refreshMotion(_ notification: Notification?) {
        guard window != nil, UIApplication.shared.applicationState == .active, !UIAccessibility.isReduceMotionEnabled else {
            stopMotion(nil)
            return
        }
        guard illustration.animationImages == nil, let source = animationSource else { return }
        let count = CGImageSourceGetCount(source)
        guard count > 1, count <= Self.maximumFrames else { return }
        let frames = (0..<count).compactMap { index in
            CGImageSourceCreateImageAtIndex(source, index, nil).map { UIImage(cgImage: $0) }
        }
        guard frames.count == count else { return }

        illustration.animationImages = frames
        illustration.startAnimating()
    }

    @objc private func stopMotion(_ notification: Notification?) {
        illustration.stopAnimating()
        illustration.animationImages = nil
    }
}
