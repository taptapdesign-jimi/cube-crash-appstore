#if DEBUG
import SpriteKit
import UIKit

/// Uses the approved reference pixels as the face for the disposable
/// Developer board. The gameplay tile still owns position, input and stacks.
@MainActor
final class NativeDeveloperWoodDice: SKNode {
    static let depthScale: CGFloat = 0.8316
    static let bevelStartFraction: CGFloat = 0.81
    static let transparentFace = SKShader(source: "void main() { gl_FragColor = vec4(0.0); }")
    static func referenceArtwork(for value: Int) -> UIImage? {
        UIImage(named: "DeveloperHoneyBrownWood\(value)")
    }

    private static let artwork: [(single: SKTexture, stacked: SKTexture)]? = {
        let images = (1...6).compactMap { referenceArtwork(for: $0) }
        guard images.count == 6 else { return nil }
        return images.map { image in
            let size = image.size
            let seam = (size.height * bevelStartFraction * image.scale).rounded() / image.scale
            let format = UIGraphicsImageRendererFormat()
            format.scale = image.scale
            let renderer = UIGraphicsImageRenderer(size: size, format: format)
            func texture(bevelScale: CGFloat) -> SKTexture {
                let artwork = renderer.image { output in
                    let context = output.cgContext
                    context.saveGState()
                    context.clip(to: CGRect(x: 0, y: 0, width: size.width, height: seam))
                    image.draw(at: .zero)
                    context.restoreGState()
                    context.clip(to: CGRect(x: 0, y: seam, width: size.width, height: size.height - seam))
                    // Compress only the lower bevel. Face pixels stay on their original grid.
                    image.draw(in: CGRect(x: 0, y: seam * (1 - bevelScale),
                                          width: size.width, height: size.height * bevelScale))
                }
                return SKTexture(image: artwork)
            }
            return (texture(bevelScale: depthScale), texture(bevelScale: depthScale * 0.5))
        }
    }()
    static var isAvailable: Bool { artwork != nil }

    private static let lowerLayerAngles: [CGFloat] = [-0.22, 0.245, -0.19]
    static let lowerLayerOffsets: [CGFloat] = [-6, 6, -4]

    /// Keep a stack's pose stable as it moves between the board and live mesh.
    static func lowerLayerRotationScale(for tileID: String) -> CGFloat {
        let seed = tileID.utf8.reduce(UInt64(5381)) { ($0 &* 33) &+ UInt64($1) }
        let magnitude: CGFloat = seed & 1 == 0 ? 1.2 : 1.5
        return seed & 2 == 0 ? magnitude : -magnitude
    }

    static func lowerLayerAngle(at index: Int, rotationScale: CGFloat) -> CGFloat {
        lowerLayerAngles[index] * rotationScale
    }

    static func visualDepth(for tileID: String, value: Int, gameplayDepth: Int) -> Int {
        // The preview opens with both poses available to pick up. The
        // samples are visual only and use the standard board's stack rules.
        let isSample = value == 5 && (tileID == "dev-wood-0-1" || tileID == "dev-wood-5-1")
        return isSample ? max(2, gameplayDepth) : gameplayDepth
    }

    private let rotationScale: CGFloat
    private let contents = SKNode()
    private let sprite = SKSpriteNode()
    private let stackLayers = (1...3).map { index in
        let layer = SKSpriteNode()
        let side = CGFloat(136 - index * 3)
        layer.size = CGSize(width: side, height: side)
        layer.position = CGPoint(x: lowerLayerOffsets[index - 1], y: -CGFloat(index * 8) * NativeDeveloperWoodDice.depthScale)
        layer.zPosition = -CGFloat(index)
        layer.isHidden = true
        return layer
    }
    private var displayedValue = 0
    private var displayedDepth = 0

    init(tileID: String) {
        rotationScale = Self.lowerLayerRotationScale(for: tileID)
        super.init()
        addChild(contents)
        contents.addChild(sprite)
        for layer in stackLayers { contents.addChild(layer) }
    }

    required init?(coder: NSCoder) { fatalError("Use Developer dice initializer") }

    func show(_ value: Int, depth: Int) {
        if displayedValue != value {
            displayedValue = value
            let art = Self.artwork?[value - 1]
            sprite.texture = art?.single
            sprite.size = CGSize(width: 136, height: 136)
            for layer in stackLayers { layer.texture = art?.stacked }
        }
        if displayedDepth != depth {
            let addedLayer = displayedDepth > 0 && depth > displayedDepth
            displayedDepth = depth
            for (index, layer) in stackLayers.enumerated() {
                let active = index + 1 < depth
                layer.isHidden = !active
                layer.removeAction(forKey: "wood.layerSettle")
                let rest = Self.lowerLayerAngle(at: index, rotationScale: rotationScale)
                let direction: CGFloat = rest < 0 ? -1 : 1
                guard active, addedLayer, !UIAccessibility.isReduceMotionEnabled else {
                    layer.zRotation = active ? rest : 0
                    continue
                }
                let give = SKAction.rotate(toAngle: rest + direction * 0.035, duration: 0.085)
                give.timingMode = .easeOut
                let settle = SKAction.rotate(toAngle: rest, duration: 0.19)
                settle.timingMode = .easeInEaseOut
                layer.run(.sequence([give, settle]), withKey: "wood.layerSettle")
            }
        }
    }

    func setFusionCovered(_ covered: Bool) {
        contents.alpha = covered ? 0 : 1
    }
}
#endif
