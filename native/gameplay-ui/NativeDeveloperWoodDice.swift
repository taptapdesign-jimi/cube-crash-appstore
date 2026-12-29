import SpriteKit
import UIKit

/// Paints the approved wood dice. The gameplay tile still owns position,
/// input, and stack depth.
@MainActor
final class NativeDeveloperWoodDice: SKNode {
    static let depthScale: CGFloat = 1.0
    // Visible bounds measured at the original shared Wood presentation scale.
    private static let visibleFaceSizes = [
        CGSize(width: 128, height: 128), CGSize(width: 128, height: 125.75),
        CGSize(width: 127, height: 125.75), CGSize(width: 128, height: 126.25),
        CGSize(width: 126, height: 125.5), CGSize(width: 128, height: 126.25)
    ]

    static func outlineScale(for value: Int) -> CGSize {
        let visibleSize = visibleFaceSizes[value - 1]
        return CGSize(width: (128.0 / 123.0) * (128.0 / visibleSize.width),
                      height: (128.0 / 129.0) * (128.0 / visibleSize.height))
    }

    static func faceSpriteSize(for value: Int) -> CGSize {
        let scale = outlineScale(for: value)
        return CGSize(width: 136 * scale.width, height: 136 * scale.height)
    }
    private static let visibleBottom: CGFloat = 148
    private static let lowerBandScale: CGFloat = 0.90
    private static let bevelStart = visibleBottom - (visibleBottom - faceY[3]) * lowerBandScale
    static let bevelStartFraction = bevelStart / 152
    static let transparentFace = SKShader(source: "void main() { gl_FragColor = vec4(0.0); }")
    // Match the warm tint and normalized lower fade of home-shadow@3x.png.
    // The existing drag and contact owners supply the overall opacity.
    static let dividerShadowArtwork: UIImage = {
        let size = CGSize(width: 128, height: 128)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: size, format: format).image { output in
            let tint = UIColor(red: 214 / 255, green: 150 / 255, blue: 109 / 255, alpha: 1)
            let colors = [1.0, 0.94, 0.62, 0.37, 0.15, 0].map {
                tint.withAlphaComponent($0).cgColor
            }
            guard let ramp = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(),
                                        colors: colors as CFArray,
                                        locations: [0, 0.40, 0.58, 0.73, 0.87, 1]) else { return }
            let center = CGPoint(x: 64, y: 64)
            output.cgContext.drawRadialGradient(ramp, startCenter: center, startRadius: 0,
                                                endCenter: center, endRadius: 64, options: [])
        }
    }()
    static let dividerShadowTexture = SKTexture(image: dividerShadowArtwork)

    private static let pipCenters: [[[CGFloat]]] = [
        [[74.8, 65.2]],
        [[48.2, 39.9], [101.9, 89.3]],
        [[49, 39.1], [75.1, 64.7], [102.9, 89.5]],
        [[47.7, 39.1], [102.1, 39.1], [48.8, 90.8], [101.6, 90.8]],
        [[47.2, 38.7], [101.6, 38.5], [75, 65], [47.6, 90.9], [101.7, 91.2]],
        [[47.7, 39.1], [102.1, 39.1], [47.8, 63.9], [102.3, 63.8], [48.8, 90.8], [101.6, 90.8]]
    ]

    // Stretch the pip-bearing face while fixing the outer bounds. Lowering
    // the bevel break keeps more of the die readable as a single face.
    private static let xCuts: [CGFloat] = [0, 30, 122, 152]
    private static let faceX: [CGFloat] = [0, 27.7, 124.3, 152]
    private static let yCuts: [CGFloat] = [0, 24, 104, 123, 152]
    private static let faceY: [CGFloat] = [0, 20, 107.2, 128, 152]

    static func pipCenters(for value: Int, imageScale scale: CGFloat) -> [CGPoint] {
        let grid = [[4], [0, 8], [0, 4, 8], [0, 2, 6, 8], [0, 2, 4, 6, 8], [0, 2, 3, 5, 6, 8]]
        // Convert the Classic board spacing into the wood artwork coordinates.
        let spriteSize = faceSpriteSize(for: value)
        let spacingX = 25.6 * 152 / spriteSize.width
        let spacingY = 25.6 * 152 / spriteSize.height
        return grid[value - 1].map { index in
            CGPoint(x: (75.5 + CGFloat(index % 3 - 1) * spacingX) * scale,
                    // Four pixels on the approved 640 px preview map to ~1.04 source units.
                    y: (68.63 + CGFloat(index / 3 - 1) * spacingY) * scale)
        }
    }

    // Match the Classic 15-point pip relative to its 128-point face.
    private static let pipDiameterScale: CGFloat = (15.0 / 128.0 * 133.0) / 17.7
    static let pipWellRadius: CGFloat = 9 * pipDiameterScale

    private static let grainAngles: [CGFloat] = [8, 37, 66, 98, 127, 158]
    static let grainVariantCount = grainAngles.count

    static func grainVariant(for tileID: String) -> Int {
        let hash = tileID.utf8.reduce(UInt64(14_695_981_039_346_656_037)) {
            ($0 ^ UInt64($1)) &* 1_099_511_628_211
        }
        return Int((hash ^ (hash >> 32)) % UInt64(grainVariantCount))
    }

    private static let faces: [[UIImage]]? = {
        let images = (1...6).compactMap { UIImage(named: "DeveloperHoneyBrownWood\($0)") }
        guard images.count == 6 else { return nil }
        return images.enumerated().map { index, image in
            let scale = image.size.width / 152
            let format = UIGraphicsImageRendererFormat()
            format.scale = image.scale
            let renderer = UIGraphicsImageRenderer(size: image.size, format: format)
            // Clear the baked-in pits with wood from the same coordinates on
            // faces that have no pip at that grid position.
            let value = index + 1
            let clean = renderer.image { _ in
                image.draw(at: .zero)
                for position in pipCenters[index] {
                    let isCenter = (65...85).contains(position[0])
                    let donor = isCenter ? images[3] : images[0]
                    let center = CGPoint(x: position[0] * scale, y: position[1] * scale)
                    let patch = pipPatch(from: donor, at: center, radius: 19 * scale,
                                         solidFraction: 0.75, format: format)
                    let origin = CGPoint(x: center.x - patch.size.width / 2,
                                         y: center.y - patch.size.height / 2)
                    patch.draw(at: origin)
                }
            }
            let base = renderer.image { output in
                let context = output.cgContext
                context.setShouldAntialias(false)
                for row in 0..<(yCuts.count - 1) {
                    for column in 0..<(xCuts.count - 1) {
                        let x = faceX[column] * scale
                        let y = faceY[row] * scale
                        let width = (faceX[column + 1] - faceX[column]) * scale
                        let height = (faceY[row + 1] - faceY[row]) * scale
                        let sx = width / (xCuts[column + 1] - xCuts[column])
                        let sy = height / (yCuts[row + 1] - yCuts[row])
                        context.saveGState()
                        context.clip(to: CGRect(x: x, y: y, width: width, height: height))
                        clean.draw(in: CGRect(x: x - xCuts[column] * sx, y: y - yCuts[row] * sy,
                                              width: 152 * sx, height: 152 * sy))
                        context.restoreGState()
                    }
                }
                context.setShouldAntialias(true)
            }
            let centers = pipCenters(for: value, imageScale: scale)
            let rim = softRoundRim(for: base, spriteSize: faceSpriteSize(for: value), renderer: renderer)
            let lowerBand = thinnerLowerBand(from: base, renderer: renderer, scale: scale)
            return grainAngles.enumerated().map { variant, angle in
                renderer.image { output in
                    let context = output.cgContext
                    base.draw(at: .zero)
                    lowerBand.draw(at: .zero, blendMode: .sourceAtop, alpha: 1)
                    paintWoodGrain(angle: angle, variant: variant, in: context, scale: scale)
                    // Light oat takes a little yellow out of the wood while
                    // retaining the original grain, shading, and silhouette.
                    context.saveGState()
                    context.setBlendMode(.sourceAtop)
                    context.setFillColor(UIColor(red: 0.90, green: 0.89, blue: 0.89, alpha: 0.17).cgColor)
                    context.fill(CGRect(origin: .zero, size: image.size))
                    context.restoreGState()
                    drawCenteredPips(from: image, value: value, centers: centers,
                                     scale: scale, format: format, in: context)
                    shadeLowerSidewall(in: context, size: image.size)
                    for band in rim {
                        band.draw(at: .zero, blendMode: .sourceAtop, alpha: 1)
                    }
                }
            }
        }
    }()

    static func referenceArtwork(for value: Int, grain: Int) -> UIImage? {
        faces?[value - 1][grain]
    }

    /// Reuse the board's prepared face, including its recessed pips, in finite effects.
    static func debrisArtwork(for value: Int, index: Int) -> UIImage? {
        guard (1...6).contains(value) else { return nil }
        return referenceArtwork(for: value, grain: index % grainVariantCount)
    }

    private static func thinnerLowerBand(from base: UIImage, renderer: UIGraphicsImageRenderer,
                                        scale: CGFloat) -> UIImage {
        let sourceCuts = [faceY[2], faceY[3], visibleBottom]
        let targetCuts = [faceY[2], bevelStart, visibleBottom]
        let width = base.size.width
        return renderer.image { output in
            let context = output.cgContext
            for index in 0..<(sourceCuts.count - 1) {
                let top = targetCuts[index] * scale
                let height = (targetCuts[index + 1] - targetCuts[index]) * scale
                let stretch = (targetCuts[index + 1] - targetCuts[index])
                    / (sourceCuts[index + 1] - sourceCuts[index])
                context.saveGState()
                context.clip(to: CGRect(x: 0, y: top, width: width, height: height))
                base.draw(in: CGRect(x: 0, y: top - sourceCuts[index] * scale * stretch,
                                     width: width, height: base.size.height * stretch))
                context.restoreGState()
            }
            // Fade into the existing rounded sides so the outside contour stays fixed.
            let mask = [UIColor.clear.cgColor, UIColor.white.cgColor,
                        UIColor.white.cgColor, UIColor.clear.cgColor]
            if let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(),
                                         colors: mask as CFArray, locations: [0.08, 0.26, 0.74, 0.92]) {
                context.setBlendMode(.destinationIn)
                context.drawLinearGradient(gradient, start: .zero, end: CGPoint(x: width, y: 0),
                                           options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])
            }
        }
    }

    private static func softRoundRim(for base: UIImage, spriteSize: CGSize,
                                     renderer: UIGraphicsImageRenderer) -> [UIImage] {
        let bounds = CGRect(origin: .zero, size: base.size)
        let scaleX = bounds.width / spriteSize.width
        let scaleY = bounds.height / spriteSize.height
        let brown = UIColor(red: 0.62, green: 0.40, blue: 0.26, alpha: 1)
        let light = UIColor(red: 0.96, green: 0.86, blue: 0.73, alpha: 1)
        let rimWidthScale: CGFloat = 0.70

        func band(radius: CGFloat, lowerDepth: CGFloat, color: UIColor, opacity: CGFloat) -> UIImage {
            let interior = renderer.image { _ in
                base.draw(in: bounds)
                for index in 0..<12 {
                    let angle = CGFloat(index) * .pi / 6
                    let vertical = sin(angle)
                    let depth = vertical > 0 ? lowerDepth : radius
                    let shifted = bounds.offsetBy(dx: cos(angle) * radius * rimWidthScale * scaleX,
                                                  dy: -vertical * depth * rimWidthScale * scaleY)
                    base.draw(in: shifted, blendMode: .destinationIn, alpha: 1)
                }
            }
            return renderer.image { output in
                base.draw(in: bounds)
                interior.draw(in: bounds, blendMode: .destinationOut, alpha: 1)
                output.cgContext.setBlendMode(.sourceIn)
                output.cgContext.setFillColor(color.withAlphaComponent(opacity).cgColor)
                output.cgContext.fill(bounds)
            }
        }

        // The soft falloff, rim and highlight share one silhouette per face.
        // Cache them here so the six grain variants reuse the same edge work.
        return [
            band(radius: 3.63, lowerDepth: 5.075, color: brown, opacity: 0.0406),
            band(radius: 2.2, lowerDepth: 3.5, color: brown, opacity: 0.14),
            band(radius: 0.902, lowerDepth: 0.902, color: light, opacity: 0.10)
        ]
    }

    private static func paintWoodGrain(angle: CGFloat, variant: Int, in context: CGContext, scale: CGFloat) {
        context.saveGState()
        context.setBlendMode(.sourceAtop)
        context.translateBy(x: 76 * scale, y: 76 * scale)
        context.rotate(by: angle * .pi / 180)
        context.scaleBy(x: scale, y: scale)
        context.setLineCap(.round)
        var seed = UInt64(variant + 1)
        func sample() -> CGFloat {
            seed = seed &* 6_364_136_223_846_793_005 &+ 1
            return CGFloat((seed >> 40) & 0xFFFF) / 65_535
        }
        var x: CGFloat = -107
        while x < 107 {
            x += 2.0 + sample() * 4.5
            let startY = -112 + sample() * 138
            let length = 28 + sample() * 173
            let drift = (sample() - 0.5) * 13
            context.setLineWidth(0.35 + sample() * 0.51)
            context.setStrokeColor(UIColor(red: 0.52, green: 0.37, blue: 0.26,
                                           alpha: 0.03 + sample() * 0.05).cgColor)
            context.move(to: CGPoint(x: x, y: startY))
            context.addCurve(to: CGPoint(x: x + drift, y: startY + length),
                             control1: CGPoint(x: x + drift * 0.45, y: startY + length * 0.28),
                             control2: CGPoint(x: x - drift * 0.35, y: startY + length * 0.68))
            context.strokePath()
        }
        context.restoreGState()
    }

    private static func pipPatch(from image: UIImage, at point: CGPoint, radius: CGFloat,
                                 solidFraction: CGFloat, format: UIGraphicsImageRendererFormat) -> UIImage {
        let center = CGPoint(x: radius, y: radius)
        let colors = [UIColor.white.cgColor, UIColor.white.cgColor, UIColor.clear.cgColor]
        let renderer = UIGraphicsImageRenderer(size: CGSize(width: 2 * radius, height: 2 * radius), format: format)
        return renderer.image { output in
            image.draw(at: CGPoint(x: radius - point.x, y: radius - point.y))
            guard let feather = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(),
                                           colors: colors as CFArray, locations: [0, solidFraction, 1]) else { return }
            let context = output.cgContext
            context.setBlendMode(.destinationIn)
            context.drawRadialGradient(feather, startCenter: center, startRadius: 0,
                                       endCenter: center, endRadius: radius, options: [.drawsAfterEndLocation])
        }
    }

    private static func drawCenteredPips(from image: UIImage, value: Int, centers: [CGPoint],
                                         scale: CGFloat, format: UIGraphicsImageRendererFormat,
                                         in context: CGContext) {
        let radius = 14 * scale
        let drawnRadius = radius * pipDiameterScale
        let darkBrown = UIColor.black.withAlphaComponent(0.05).cgColor
        let interiorShade = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(),
                                       colors: [darkBrown, darkBrown, UIColor.clear.cgColor] as CFArray,
                                       locations: [0, 0.8, 1])
        for (original, center) in zip(pipCenters[value - 1], centers) {
            let originalPoint = CGPoint(x: original[0] * scale, y: original[1] * scale)
            let patch = pipPatch(from: image, at: originalPoint, radius: radius,
                                 solidFraction: 0.7, format: format)
            patch.draw(in: CGRect(x: center.x - drawnRadius, y: center.y - drawnRadius,
                                  width: 2 * drawnRadius, height: 2 * drawnRadius))
            // Shade the carved brown interior while preserving the light rim.
            if let interiorShade {
                context.drawRadialGradient(interiorShade, startCenter: center, startRadius: 0,
                                           endCenter: center, endRadius: pipWellRadius * scale, options: [])
            }
        }
    }

    private static func shadeLowerSidewall(in context: CGContext, size: CGSize) {
        let scale = size.width / 152
        let tint = UIColor(red: 105.0 / 255, green: 66.0 / 255, blue: 43.0 / 255, alpha: 0.008)
        context.saveGState()
        context.setBlendMode(.sourceAtop)
        // Follow the curved face edge. Five translucent bands soften the
        // transition and retain the highlight where the face meets the wall.
        context.setFillColor(tint.cgColor)
        for offset in 1...5 {
            let wall = CGMutablePath()
            wall.move(to: CGPoint(x: 0, y: size.height))
            for x in 0...152 {
                let edgeDistance = abs(CGFloat(x) - 75.5) / 62
                let y = bevelStart + 1 - 26 * pow(edgeDistance, 6) + CGFloat(offset)
                wall.addLine(to: CGPoint(x: CGFloat(x) * scale, y: y * scale))
            }
            wall.addLine(to: CGPoint(x: size.width, y: size.height))
            wall.closeSubpath()
            context.addPath(wall)
            context.fillPath()
        }
        context.restoreGState()
    }

    private static let lowerFaces: [[UIImage]]? = faces?.map { variants in
        variants.map { image in
            let format = UIGraphicsImageRendererFormat()
            format.scale = image.scale
            return UIGraphicsImageRenderer(size: image.size, format: format).image { output in
                image.draw(at: .zero)
                let context = output.cgContext
                let wood = UIColor(red: 0.91, green: 0.835, blue: 0.735, alpha: 1)
                let colors = [0.03, 0.08, 0.22].map { wood.withAlphaComponent($0).cgColor }
                guard let tint = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(),
                                            colors: colors as CFArray, locations: [0, 0.72, 1]) else { return }
                context.setBlendMode(.sourceAtop)
                context.drawLinearGradient(tint, start: .zero, end: CGPoint(x: 0, y: image.size.height), options: [])
            }
        }
    }

    static func lowerArtwork(for value: Int, grain: Int) -> UIImage? {
        lowerFaces?[value - 1][grain]
    }

    static func debrisTexture(for value: Int, index: Int) -> SKTexture? {
        guard (1...6).contains(value) else { return nil }
        return artwork?[value - 1][index % grainVariantCount]
    }

    private static let artwork: [[SKTexture]]? = faces?.map { $0.map { SKTexture(image: $0) } }
    private static let lowerTextures: [[SKTexture]]? = lowerFaces?.map { $0.map { SKTexture(image: $0) } }
    static var isAvailable: Bool { artwork != nil }

    private static let lowerLayerAngles: [CGFloat] = [-0.22, 0.245, -0.19]
    static let lowerLayerOffsets: [CGFloat] = [-9, 7, -5]
    static let lowerLayerStep: CGFloat = 13

    static func lowerLayerFootprintScale(angle: CGFloat) -> CGFloat {
        // A turned square projects wider at diagonal angles. Tuck those
        // corners in while retaining a small, readable lower lip.
        let span = abs(cos(angle)) + abs(sin(angle))
        return 1 / (1 + 0.75 * (span - 1))
    }

    /// Keep a stack's pose stable as it moves between the board and live mesh.
    static func lowerLayerRotationScale(for tileID: String) -> CGFloat {
        let seed = tileID.utf8.reduce(UInt64(5381)) { ($0 &* 33) &+ UInt64($1) }
        let magnitude: CGFloat = seed & 1 == 0 ? 1.2 : 1.5
        return seed & 2 == 0 ? magnitude : -magnitude
    }

    static func defaultLowerLayerAngles(for tileID: String) -> [CGFloat] {
        let scale = lowerLayerRotationScale(for: tileID)
        return lowerLayerAngles.map { $0 * scale }
    }

    static func topStackAngle(for tileID: String) -> CGFloat {
        lowerLayerRotationScale(for: tileID) * .pi / 45
    }

    private var topStackAngle: CGFloat { displayedDepth > 1 ? stackedTopAngle : 0 }
    private var topStackOffset: CGPoint {
        guard displayedDepth > 1 else { return .zero }
        return CGPoint(x: stackedTopAngle > 0 ? 3 : -3, y: 2)
    }
    private var topStackHeight: CGFloat { displayedDepth > 1 ? 0.97 : 1 }

    static func visualDepth(for tileID: String, value: Int, gameplayDepth: Int) -> Int {
        // The preview opens with both poses available to pick up. The
        // samples are visual only and use the standard board's stack rules.
        let isSample = value == 5 && (tileID == "dev-wood-0-1" || tileID == "dev-wood-5-1")
        return isSample ? max(2, gameplayDepth) : gameplayDepth
    }

    private(set) var restingLayerAngles: [CGFloat]
    private let stackedTopAngle: CGFloat
    private let grain: Int
    private let contents = SKNode()
    private let sprite = SKSpriteNode()
    private let stackLayers = (1...3).map { index in
        let layer = SKSpriteNode()
        layer.position = CGPoint(x: lowerLayerOffsets[index - 1], y: -CGFloat(index) * lowerLayerStep * depthScale)
        layer.zPosition = -CGFloat(index)
        layer.isHidden = true
        return layer
    }
    private var displayedValue = 0
    private var displayedDepth = 0

    init(tileID: String) {
        restingLayerAngles = Self.defaultLowerLayerAngles(for: tileID)
        stackedTopAngle = Self.topStackAngle(for: tileID)
        grain = Self.grainVariant(for: tileID)
        super.init()
        addChild(contents)
        contents.addChild(sprite)
        for layer in stackLayers { contents.addChild(layer) }
    }

    required init?(coder: NSCoder) { fatalError("Use Developer dice initializer") }

    private static let postStackAccentKey = "wood.postStackAccent"
    private static let dragPullKey = "wood.dragPull"
    private var dragPullDestination: CGPoint?

    func pullToward(_ localPoint: CGPoint) {
        guard !UIAccessibility.isReduceMotionEnabled else { return }
        let distance = hypot(localPoint.x, localPoint.y)
        let fraction = distance > 0 ? min(14, distance) / distance : 0
        let destination = CGPoint(x: localPoint.x * fraction, y: localPoint.y * fraction)
        guard dragPullDestination.map({ hypot($0.x - destination.x, $0.y - destination.y) > 0.4 }) ?? true else { return }
        dragPullDestination = destination
        let move = SKAction.move(to: destination, duration: 0.085)
        move.timingMode = .easeOut
        let lift = NativeBoardMotion.scale(from: CGPoint(x: contents.xScale, y: contents.yScale),
                                           to: CGPoint(x: 1.04, y: 1.04), duration: 0.12, ease: .backOut(2))
        contents.run(.group([move, lift]), withKey: Self.dragPullKey)
    }

    func releaseDragPull(animated: Bool) {
        guard animated else {
            dragPullDestination = nil
            contents.removeAction(forKey: Self.dragPullKey)
            contents.position = .zero
            contents.setScale(1)
            return
        }
        guard dragPullDestination != nil else { return }
        dragPullDestination = nil
        let move = NativeBoardMotion.move(from: contents.position, to: .zero, duration: 0.14, ease: .sineInOut)
        let settle = NativeBoardMotion.scale(from: CGPoint(x: contents.xScale, y: contents.yScale),
                                             to: CGPoint(x: 1, y: 1), duration: 0.14, ease: .sineInOut)
        contents.run(.group([move, settle]), withKey: Self.dragPullKey)
    }

    func dragPullPose(in canvas: SKNode) -> (offset: CGPoint, scale: CGFloat) {
        let start = convert(CGPoint.zero, to: canvas)
        let pulled = contents.convert(CGPoint.zero, to: canvas)
        return (CGPoint(x: pulled.x - start.x, y: pulled.y - start.y), contents.xScale)
    }

    func measureWithoutDragPull(_ measure: () -> CGRect) -> CGRect {
        let offset = contents.position, scaleX = contents.xScale, scaleY = contents.yScale
        guard offset != .zero || scaleX != 1 || scaleY != 1 else { return measure() }
        contents.position = .zero
        contents.setScale(1)
        defer { contents.position = offset; contents.xScale = scaleX; contents.yScale = scaleY }
        return measure()
    }

    func show(_ value: Int, depth: Int) {
        if displayedValue != value || displayedDepth != depth {
            cancelPostStackAccent()
            releaseDragPull(animated: false)
        }
        if displayedValue != value {
            displayedValue = value
            sprite.texture = Self.artwork?[value - 1][grain]
            sprite.size = Self.faceSpriteSize(for: value)
            let outlineScale = Self.outlineScale(for: value)
            for (index, layer) in stackLayers.enumerated() {
                let side = CGFloat(136 - (index + 1) * 3)
                layer.size = CGSize(width: side * outlineScale.width, height: side * outlineScale.height)
                layer.texture = Self.lowerTextures?[value - 1][grain]
            }
        }
        if displayedDepth != depth {
            let addedLayer = displayedDepth > 0 && depth > displayedDepth
            displayedDepth = depth
            restoreTopStackPose()
            for (index, layer) in stackLayers.enumerated() {
                let active = index + 1 < depth
                layer.isHidden = !active
                layer.removeAction(forKey: "wood.layerSettle")
                let rest = restingLayerAngles[index]
                layer.setScale(Self.lowerLayerFootprintScale(angle: active ? rest : 0))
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

    @discardableResult
    func playPostStackAccent() -> Bool {
        guard displayedDepth > 1, !isHidden, contents.alpha > 0,
              !UIAccessibility.isReduceMotionEnabled else { return false }
        cancelPostStackAccent()
        let rear = stackLayers[0]
        rear.removeAction(forKey: "wood.layerSettle")
        let startAngle = rear.zRotation
        let direction: CGFloat = Bool.random() ? 1 : -1
        let base = rear.position
        let side: CGFloat = base.x < 0 ? -1 : 1
        let lowestIndex = min(displayedDepth - 2, stackLayers.count - 1)
        let lowest = lowestIndex > 0 ? stackLayers[lowestIndex] : nil
        lowest?.removeAction(forKey: "wood.layerSettle")
        let lowestStart = lowest?.zRotation ?? restingLayerAngles[lowestIndex]
        let lowestBase = lowest?.position ?? .zero
        func sampleTurn() -> CGFloat {
            // Keep the full range while favoring a more visible turn.
            (10 + 80 * sqrt(CGFloat.random(in: 0...1))) * .pi / 180
        }
        let rearTurn = direction * sampleTurn()
        let lowestTurn = lowest.map { _ in -direction * sampleTurn() } ?? 0
        let topAngle = CGFloat.random(in: 6...10) * .pi / 180
        let topDirection: CGFloat = Bool.random() ? 1 : -1
        let duration = 0.50
        let motion = SKAction.customAction(withDuration: duration) { [weak self] _, elapsed in
            guard let self else { return }
            let progress = min(1, max(0, elapsed / CGFloat(duration)))
            let topProgress = min(1, progress * 1.6)
            func pulse(at phase: CGFloat, from start: CGFloat, to end: CGFloat) -> CGFloat {
                sin(.pi * min(1, max(0, (phase - start) / (end - start))))
            }
            let frontHop = pulse(at: topProgress, from: 0, to: 0.72)
            let rearHop = pulse(at: progress, from: 0, to: 1)
            let turn = NativeBoardMotion.Ease.sineInOut.sample((progress - 0.08) / (0.39 / 1.68))
            let rock = pulse(at: topProgress, from: 0, to: 0.40)
                - 0.72 * pulse(at: topProgress, from: 0.40, to: 0.73)
            let stretch = pulse(at: topProgress, from: 0, to: 0.56)
            let squash = pulse(at: topProgress, from: 0.68, to: 0.84)
            let rebound = pulse(at: topProgress, from: 0.82, to: 1)
            self.sprite.position.y = self.topStackOffset.y + 11 * frontHop
            self.sprite.zRotation = self.topStackAngle + topDirection * topAngle * rock
            self.sprite.xScale = 1 - 0.06 * stretch + 0.12 * squash + 0.12 * rebound
            self.sprite.yScale = self.topStackHeight * (1 + 0.14 * stretch - 0.18 * squash + 0.12 * rebound)
            rear.position = CGPoint(x: base.x + side * 11 * rearHop, y: base.y + 11 * rearHop)
            rear.zRotation = startAngle + rearTurn * turn
            rear.setScale(Self.lowerLayerFootprintScale(angle: rear.zRotation))
            if let lowest {
                lowest.position = CGPoint(x: lowestBase.x - side * 7 * rearHop, y: lowestBase.y + 5 * rearHop)
                lowest.zRotation = lowestStart + lowestTurn * turn
                lowest.setScale(Self.lowerLayerFootprintScale(angle: lowest.zRotation))
            }
        }
        let landing = SKAction.run { [weak self] in
            guard let self else { return }
            self.restingLayerAngles[0] = startAngle + rearTurn
            if lowest != nil { self.restingLayerAngles[lowestIndex] = lowestStart + lowestTurn }
            self.restorePostStackAccentPose()
        }
        run(.sequence([motion, landing]), withKey: Self.postStackAccentKey)
        return true
    }

    func cancelPostStackAccent() {
        guard action(forKey: Self.postStackAccentKey) != nil else { return }
        removeAction(forKey: Self.postStackAccentKey)
        restorePostStackAccentPose()
    }

    private func restoreTopStackPose() {
        sprite.position = topStackOffset
        sprite.zRotation = topStackAngle
        sprite.xScale = 1
        sprite.yScale = topStackHeight
    }

    private func restorePostStackAccentPose() {
        restoreTopStackPose()
        let lowestIndex = min(displayedDepth - 2, stackLayers.count - 1)
        for index in 0...max(0, lowestIndex) where index == 0 || index == lowestIndex {
            let layer = stackLayers[index]
            layer.position = CGPoint(x: Self.lowerLayerOffsets[index], y: -CGFloat(index + 1) * Self.lowerLayerStep * Self.depthScale)
            layer.zRotation = restingLayerAngles[index]
            layer.setScale(Self.lowerLayerFootprintScale(angle: layer.zRotation))
        }
    }

    func setFusionCovered(_ covered: Bool) {
        if covered { cancelPostStackAccent() }
        contents.alpha = covered ? 0 : 1
    }
}
