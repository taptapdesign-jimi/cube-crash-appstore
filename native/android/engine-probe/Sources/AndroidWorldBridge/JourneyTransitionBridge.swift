import Foundation

/// Snapshot the existing release plans once on the render preparation worker.
private struct JourneyTransitionProjection {
    let width: Double, height: Double, viewport: CGSize, zoom: Double
    let origin: CGPoint, scene: CGRect, sceneryZoom: Double, tablet: Bool
    init(width: Double, height: Double, theme: NativeBoardTransitionPlan.Theme) {
        self.width = width; self.height = height
        tablet = width >= 600 && height >= 850 && height > width
        let projection = tablet ? width / 390 : 1
        viewport = CGSize(width: width / projection, height: height / projection)
        let artworkScale = theme == .beach ? 0.85 : theme == .area55 ? 0.90 : 1
        let compositionScale = 0.7 * 1.15 * artworkScale
        let drop = theme == .forest ? 50.0 / 1180 : 0.20 + (theme == .beach ? 60.0 : 40.0) / 1180
        zoom = projection * (tablet ? compositionScale : 1)
        origin = CGPoint(x: (width - viewport.width * zoom) / 2,
                         y: (height - viewport.height * zoom) / 2 + (tablet ? height * drop : 0))
        scene = NativeTransitionSceneGeometry.sceneFrame(viewport: viewport)
        sceneryZoom = tablet && theme == .forest ? 1.05 * 1.05 * 1.05 : 1
    }
    func point(_ x: Double, _ y: Double) -> CGPoint {
        CGPoint(x: origin.x + x * zoom, y: origin.y + y * zoom)
    }
    func scenePoint(_ x: Double, _ y: Double) -> CGPoint {
        let bottom = scene.maxY + (tablet && sceneryZoom > 1 ? height * (1 - 0.7 * 1.15) / (2 * zoom) : 0)
        return CGPoint(x: viewport.width / 2 + (x - viewport.width / 2) * sceneryZoom,
                       y: bottom + (y - scene.height) * sceneryZoom)
    }
}

private struct JourneyPaint {
    let asset: Int, depth: Int
    let center: CGPoint
    let width: Double, height: Double, angle: Double, opacity: Double
    let pitch: Double, yaw: Double, z: Double
    init(_ asset: Int, _ depth: Int, _ center: CGPoint, _ width: Double, _ height: Double,
         _ angle: Double, _ opacity: Double, pitch: Double = 0, yaw: Double = 0, z: Double = 0) {
        self.asset = asset; self.depth = depth; self.center = center
        self.width = width; self.height = height; self.angle = angle; self.opacity = opacity
        self.pitch = pitch; self.yaw = yaw; self.z = z
    }
    var values: [Float] {
        [Float(asset), Float(center.x), Float(center.y), Float(width), Float(height),
         Float(angle), Float(opacity), Float(pitch), Float(yaw), Float(z)]
    }
}

@_cdecl("sts_journey_transition_frames")
public func journeyTransitionFrames(_ width: Double, _ height: Double, _ glyphWidth: Double,
                                    _ seed: UInt64, _ board: Int32, _ variationFlag: Int32) -> UnsafeMutablePointer<CChar>? {
    guard width > 0, height > 0, glyphWidth > 0, (1...30).contains(board) else { return nil }
    let theme = NativeBoardTransitionPlan.Theme(board: Int(board))
    let p = JourneyTransitionProjection(width: width, height: height, theme: theme)
    let viewport = p.viewport
    var state = UInt32(truncatingIfNeeded: seed)
    func random() -> Double {
        state = 1664525 &* state &+ 1013904223
        return Double(state) / 4294967296
    }
    let direction = variationFlag == 0 ? 1 : -1
    let variation = NativeTransitionSceneGeometry.Variation(beachSwapped: variationFlag != 0,
                                                            frontDirection: direction, walkerDirection: -direction)
    let layers = NativeTransitionSceneGeometry.layers(theme: theme, viewport: viewport, variation: variation)
    guard let plan = try? NativeTransitionScenePlan(theme: theme, layers: layers,
        viewportWidth: viewport.width, viewportHeight: viewport.height, variation: variation, random: random)
    else { return nil }
    let clouds = NativeTransitionCloudPlan.make(theme: theme, width: viewport.width, random: random)
    let rotations = [-8 + random() * 16, 8 - random() * 16]
    let digitY = viewport.height * 0.29 - 4
    let centers = [-0.5, 0.5].map { CGPoint(x: viewport.width / 2 + $0 * glyphWidth, y: digitY) }
    var bees = theme == .forest ? NativeForestTransitionBeeMotion.make(viewport: viewport, digitCenters: centers,
        initialDigitHeights: [166, 166], randomizeRoutes: true, random: random).map(NativeForestTransitionBeeMotion.Runtime.init) : []
    let combat = theme == .area55 ? NativeTransitionRoboCombatPlan(viewport: viewport, sceneFrame: p.scene,
                                                                   exitStart: plan.exitAt, random: random) : nil
    let combatKeys = ["robo-fighter-left", "robo-fighter-right", "robo-beam-hit", "robo-beam-final"]
    let renderLayers = layers.filter { !$0.definition.key.hasPrefix("robo-beam") || combatKeys.contains($0.definition.key) }
    let paths = renderLayers.map { $0.definition.asset } + NativeTransitionCloudPlan.assets
        + (theme == .forest ? (1...7).map { "./assets/shop/honey/bee\($0)@2x.png" } : [])
    var listed: Set<String> = []
    let assets = paths.filter { listed.insert($0).inserted }
    let assetIndices = Dictionary(uniqueKeysWithValues: assets.enumerated().map { ($0.element, $0.offset) })
    let frameRate = 120.0
    let duration = plan.exitAt + plan.exitDuration
    let highClouds = clouds.indices.filter { clouds[$0].depth != 415 && clouds[$0].yPercent < 32 }

    var shake: [NativeTransitionInterpolation.Frame] = []
    for index in 0..<20 {
        let intensity = 15 * (1 - Double(index) / 20)
        shake.append(.init(duration: 0.025,
            to: .init(x: (random() - 0.5) * intensity * 2, y: (random() - 0.5) * intensity * 2), ease: .linear))
    }
    shake.append(.init(duration: 0.1, to: .init(), ease: .powerOut(2)))
    let shakeTrack = NativeTransitionInterpolation.Track(initial: .init(), frames: shake)

    var frames: [[Float]] = []
    for frame in 0...Int(ceil(duration * frameRate)) {
        let time = Double(frame) / frameRate
        let wobble = shakeTrack.sample(time)
        var sprites: [JourneyPaint] = []
        var mountain: CGRect?
        for layer in renderLayers {
            let key = layer.definition.key
            let asset = assetIndices[layer.definition.asset]!
            if let combat, key.hasPrefix("robo-fighter") {
                let left = key == "robo-fighter-left"
                let fighter = combat.fighter(side: left ? .left : .right, seconds: time)
                let pose = fighter.outer
                let angle = pose.rotation * .pi / 180
                let dx = fighter.inner.x * pose.scale, dy = fighter.inner.y * pose.scale
                let drop = p.tablet ? layer.height * (left ? 0.40 : 0.15) : 0
                sprites.append(JourneyPaint(asset, fighter.depth * 10, p.point(
                    layer.frame.midX + pose.x + pose.hoverX + dx * cos(angle) - dy * sin(angle),
                    p.scene.minY + layer.frame.midY + drop + pose.y + pose.hoverY + dx * sin(angle) + dy * cos(angle)),
                    layer.width * pose.scale * p.zoom, layer.height * pose.scale * p.zoom, pose.rotation, pose.opacity,
                    pitch: pose.skewX + fighter.inner.skewX))
                continue
            }
            if let beam = combat?.beam(key: key, seconds: time) {
                let angle = beam.rotation * .pi / 180
                let w = layer.width * beam.scaleX, h = layer.height * beam.scaleY
                let dx = (0.5 - beam.originX) * w, dy = (0.5 - beam.originY) * h
                let center = p.scenePoint(beam.anchorX + dx * cos(angle) - dy * sin(angle),
                                          beam.anchorY + dx * sin(angle) + dy * cos(angle))
                sprites.append(JourneyPaint(asset, 400 + beam.depth, p.point(center.x, center.y),
                                             w * p.zoom, h * p.zoom, beam.rotation, beam.opacity))
                continue
            }
            guard let pose = plan.pose(key: key, seconds: time), pose.opacity > 0 else { continue }
            var bottom = p.scene.height - layer.bottom + pose.y
            if p.tablet && key.hasPrefix("fence") { bottom -= p.height * 30 / 1180 / p.zoom / p.sceneryZoom }
            if p.tablet && key == "mountain" { bottom += 60 / p.zoom / p.sceneryZoom }
            let isProp = theme == .beach && layer.definition.motion == "float"
            let phoneBall = !p.tablet && key == "beach-ball"
            let centered = isProp && time >= (key == "beach-bottle" ? 0.7115 : 0.79655)
            if p.tablet && isProp { bottom -= 32 / p.zoom }
            if phoneBall { bottom += 16 }
            let tabletSea = p.tablet && layer.definition.motion == "sea"
            let size = tabletSea ? 1.20 : 1
            let w = layer.width * pose.sx * size, h = layer.height * pose.sy * size
            let rotation = pose.rotation * (phoneBall ? 0.50 : 1)
            let angle = rotation * .pi / 180
            let centerX = layer.left + pose.x * (phoneBall ? 0.65 : 1)
            let position = centered ? p.scenePoint(centerX, bottom - layer.height / 2)
                : p.scenePoint(centerX + h * sin(angle) / 2, bottom - h * cos(angle) / 2)
            if key == "mountain" {
                mountain = CGRect(x: position.x - w * p.sceneryZoom / 2, y: position.y - h * p.sceneryZoom / 2,
                                  width: w * p.sceneryZoom, height: h * p.sceneryZoom)
            }
            sprites.append(JourneyPaint(asset, 400 + layer.definition.depth, p.point(position.x, position.y),
                w * p.zoom * p.sceneryZoom, h * p.zoom * p.sceneryZoom, rotation, pose.opacity))
        }
        for (index, cloud) in clouds.enumerated() {
            let pose = cloud.sample(seconds: time, exitAt: plan.cloudExitAt)
            guard pose.opacity > 0, pose.scaleX > 0 else { continue }
            var x = viewport.width * cloud.xPercent / 100 + pose.wrapperX
            var y = viewport.height * cloud.yPercent / 100 + pose.imageY
            let lower = cloud.depth == 415
            let scale = lower ? p.sceneryZoom : 1
            if lower {
                let position = p.scenePoint(x, p.scene.height * cloud.yPercent / 100 + pose.imageY)
                x = position.x; y = position.y
            }
            var center = p.point(x, y)
            let w = cloud.width * pose.scaleX * scale * p.zoom, h = cloud.height * pose.scaleY * scale * p.zoom
            if p.tablet && theme == .beach {
                let spread = min(98, max(2, 50 + (cloud.xPercent - 50) * 1.2))
                center = CGPoint(x: p.width * spread / 100 + pose.wrapperX * p.zoom,
                                 y: p.height * (0.16 + cloud.yPercent * 0.002) + pose.imageY * p.zoom)
            } else if p.tablet && theme == .area55 {
                center.y -= p.height * 0.35
            } else if p.tablet, let laneIndex = highClouds.firstIndex(of: index) {
                let lane = Double(laneIndex) / Double(max(1, highClouds.count - 1))
                let drift = lane < 0.25 ? -0.32 : lane > 0.75 ? 0.32 : cloud.driftDistance < 0 ? -0.08 : 0.08
                center.x = p.width * (0.04 + 0.92 * lane + drift * pose.wrapperX / cloud.driftDistance)
                let clearance = 40 + p.height * (lane < 0.25 ? 0 : lane > 0.75 ? 0.045 : 0.10)
                let angle = cloud.rotation * .pi / 180
                let halfInk = (abs(sin(angle)) * w + abs(cos(angle)) * h) / 2
                center.y = max(center.y - p.height * 0.20, clearance + halfInk - wobble.y)
            }
            sprites.append(JourneyPaint(assetIndices[NativeTransitionCloudPlan.assets[cloud.asset]]!, lower ? 415 : cloud.depth * 100,
                center, w, h, cloud.rotation, pose.opacity))
        }
        for index in centers.indices {
            let exit = plan.exitAt + 0.35 + Double(index) * 0.4
            let pose = time >= exit
                ? NativeBoardTransitionPlan.digitExit(time - exit, index: index, rotation: rotations[index])
                : NativeBoardTransitionPlan.digitEnter(time - NativeBoardTransitionPlan.digitEnterStart(theme: theme, index: index), rotation: rotations[index])
            let tabletDigitY = (p.height - viewport.height * p.zoom) / 2 + digitY * p.zoom - 24
            let center = p.tablet ? CGPoint(x: p.point(centers[index].x, 0).x, y: tabletDigitY) : p.point(centers[index].x, digitY)
            sprites.append(JourneyPaint(-1 - index, 1000, center,
                glyphWidth * pose.scale * p.zoom, 166 * pose.scale * p.zoom, pose.rotation, pose.alpha,
                pitch: pose.rotationX, yaw: pose.rotationY, z: pose.z))
        }
        for index in bees.indices {
            let bee = bees[index].sample(seconds: time, mountainBounds: mountain)
            guard !bee.hidden else { continue }
            let point = p.point(bee.point.x, bee.point.y)
            let side = NativeForestTransitionBeeMotion.beeWidth * p.zoom
            let center = CGPoint(x: point.x + side / 2, y: point.y + side / 2)
            sprites.append(JourneyPaint(assetIndices["./assets/shop/honey/bee\(bee.asset)@2x.png"]!, bee.behindMountain ? 300 : index.isMultiple(of: 2) ? 1100 : 900,
                center, side * bee.scaleX, side * bee.scaleY, bee.rotation, 1))
        }
        let sorted = sprites.enumerated().sorted { ($0.element.depth, $0.offset) < ($1.element.depth, $1.offset) }
        frames.append([Float(wobble.x), Float(wobble.y)] + sorted.flatMap { $0.element.values })
    }
    var audio: [(Double, String)] = []
    if theme == .forest { audio.append((0, "forestTransition")) }
    if theme == .area55 { audio.append((0, "area55Start")) }
    for index in 0..<2 {
        let start = NativeBoardTransitionPlan.digitEnterStart(theme: theme, index: index)
        audio.append((start, "transitionDigit\(index)"))
        if index == 0 { audio.append((start, "transitionDigitExit")) }
    }
    for cue in combat?.cues ?? [] { audio.append((cue.seconds, "transitionBeam\(cue.index)")) }
    guard let data = try? JSONSerialization.data(withJSONObject: [
        "audio": audio.sorted { $0.0 < $1.0 }.map { ["seconds": $0.0, "group": $0.1] as [String: Any] },
        "assets": assets, "fps": frameRate, "duration": duration, "frames": frames,
        "haptics": (0..<2).map { NativeBoardTransitionPlan.enterHaptic(theme: theme, index: $0) }
            + (0..<2).map { plan.exitAt + NativeBoardTransitionPlan.exitHaptic(index: $0) }
    ]), let string = String(data: data, encoding: .utf8) else { return nil }
    return strdup(string)
}
