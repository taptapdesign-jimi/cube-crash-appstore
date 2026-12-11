#if DEBUG
import SceneKit
import UIKit

/// A closed, rounded mesh traced from the approved sprite's silhouette. Its
/// texture coordinates and pip wells share the same source-pixel coordinates.
@MainActor
enum NativeDeveloperReferenceWoodGeometry {
    private static let pipCenters: [[[CGFloat]]] = [
        [[74.8, 65.2]],
        [[48.2, 39.9], [101.9, 89.3]],
        [[49, 39.1], [75.1, 64.7], [102.9, 89.5]],
        [[47.7, 39.1], [102.1, 39.1], [48.8, 90.8], [101.6, 90.8]],
        [[47.2, 38.7], [101.6, 38.5], [75, 65], [47.6, 90.9], [101.7, 91.2]],
        [[47.7, 39.1], [102.1, 39.1], [47.8, 63.9], [102.3, 63.8], [48.8, 90.8], [101.6, 90.8]]
    ]

    static func make(value: Int) -> SCNGeometry? {
        guard (1...6).contains(value), let art = NativeDeveloperWoodDice.referenceArtwork(for: value),
              let image = art.cgImage else { return nil }
        let w = image.width, h = image.height
        guard let raster = CGContext(data: nil, width: w, height: h, bitsPerComponent: 8,
                                     bytesPerRow: w * 4, space: CGColorSpaceCreateDeviceRGB(),
                                     bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue |
                                                 CGBitmapInfo.byteOrder32Big.rawValue),
              let pixels = raster.data?.assumingMemoryBound(to: UInt8.self) else { return nil }
        raster.draw(image, in: CGRect(x: 0, y: 0, width: w, height: h))

        let center = CGPoint(x: CGFloat(w) / 2, y: CGFloat(h) / 2)
        let sectors = 96, faceRings = 36
        let imageScale = CGFloat(min(w, h)) / 152
        let units = 135 * imageScale
        var vertices: [SCNVector3] = []
        var texturePoints: [CGPoint] = []
        var triangles: [Int32] = []

        let bevelStart = (CGFloat(h) * NativeDeveloperWoodDice.bevelStartFraction).rounded()
        func append(pixel: CGPoint, depth: CGFloat, taper: CGFloat = 1, uvPixel: CGPoint? = nil) {
            let x = (pixel.x - center.x) / units
            // The texture includes the lower bevel. Compress its mesh footprint
            // too, while the face UVs and pip positions stay on their original grid.
            let bevelInset = max(0, pixel.y - bevelStart) * (1 - NativeDeveloperWoodDice.depthScale)
            let y = (center.y - pixel.y + bevelInset) / units
            // Tighten the shoulder only where both axes approach a corner.
            // Central UVs and the carved pips retain their original positions.
            let corner = min(1, max(0, (min(abs(x), abs(y)) - 0.26) / 0.19))
            let squareness = 1 + 0.095 * corner * corner
            vertices.append(SCNVector3(Float(x * taper * squareness),
                                       Float(y * taper * squareness), Float(depth)))
            let uv = uvPixel ?? pixel
            texturePoints.append(CGPoint(x: uv.x / CGFloat(w), y: uv.y / CGFloat(h)))
        }

        let contour = (0..<sectors).map { sector -> CGPoint in
            let angle = CGFloat(sector) * 2 * .pi / CGFloat(sectors)
            let dx = cos(angle), dy = -sin(angle)
            var lo: CGFloat = 0, hi = max(center.x, center.y)
            for _ in 0..<10 {
                let r = (lo + hi) / 2
                let x = max(0, min(w - 1, Int((center.x + dx * r).rounded())))
                let y = max(0, min(h - 1, Int((center.y + dy * r).rounded())))
                if pixels[(y * w + x) * 4 + 3] >= 175 { lo = r } else { hi = r }
            }
            return CGPoint(x: center.x + dx * lo, y: center.y + dy * lo)
        }

        func depth(at pixel: CGPoint, radius: CGFloat) -> CGFloat {
            let cheek = 0.12 + 0.14 * max(0, 1 - pow(radius, 5))
            let baseCurve = 0.15 * pow(max(0, (pixel.y / CGFloat(h) - 0.68) / 0.32), 1.7)
            let well = pipCenters[value - 1].reduce(CGFloat.zero) { depth, pip in
                let d = hypot(pixel.x - pip[0] * imageScale, pixel.y - pip[1] * imageScale)
                return max(depth, 0.055 * pow(max(0, 1 - (d / (9 * imageScale)) * (d / (9 * imageScale))), 2))
            }
            return cheek - baseCurve - well
        }

        func join(inner: Int, outer: Int) {
            for j in 0..<sectors {
                let next = (j + 1) % sectors
                let a = Int32(inner + j), b = Int32(outer + j)
                let c = Int32(outer + next), d = Int32(inner + next)
                triangles += [a, b, c, a, c, d]
            }
        }

        append(pixel: center, depth: depth(at: center, radius: 0))
        for ring in 1...faceRings {
            let r = CGFloat(ring) / CGFloat(faceRings)
            for edge in contour {
                let p = CGPoint(x: center.x + (edge.x - center.x) * r,
                                y: center.y + (edge.y - center.y) * r)
                // Keep the pips aligned and pull only the outer UVs away from the pale source fringe.
                let sampleRadius = r - 0.065 * max(0, (r - 0.83) / 0.17)
                let uv = CGPoint(x: center.x + (edge.x - center.x) * sampleRadius,
                                 y: center.y + (edge.y - center.y) * sampleRadius)
                append(pixel: p, depth: depth(at: p, radius: r), uvPixel: uv)
            }
            if ring == 1 {
                for j in 0..<sectors { triangles += [0, Int32(j + 1), Int32((j + 1) % sectors + 1)] }
            } else {
                join(inner: 1 + (ring - 2) * sectors, outer: 1 + (ring - 1) * sectors)
            }
        }

        var lastRing = 1 + (faceRings - 1) * sectors
        for (ring, z, taper) in [(0, CGFloat(0.045), CGFloat(0.99)), (1, -0.075, 0.985), (2, -0.118, 0.95)] {
            let start = vertices.count
            for edge in contour {
                let p = CGPoint(x: center.x + (edge.x - center.x) * 0.975,
                                y: center.y + (edge.y - center.y) * 0.975)
                let uvRadius = 0.935 - CGFloat(ring) * 0.01
                let uv = CGPoint(x: center.x + (edge.x - center.x) * uvRadius,
                                 y: center.y + (edge.y - center.y) * uvRadius)
                append(pixel: p, depth: ring == 0 ? depth(at: edge, radius: 1) - z : z, taper: taper, uvPixel: uv)
            }
            join(inner: lastRing, outer: start)
            lastRing = start
        }
        let back = Int32(vertices.count)
        append(pixel: center, depth: -0.118)
        for j in 0..<sectors {
            triangles += [back, Int32(lastRing + (j + 1) % sectors), Int32(lastRing + j)]
        }

        let geometry = SCNGeometry(sources: [SCNGeometrySource(vertices: vertices),
                                             SCNGeometrySource(textureCoordinates: texturePoints)],
                                   elements: [SCNGeometryElement(indices: triangles, primitiveType: .triangles)])
        let material = SCNMaterial()
        material.diffuse.contents = art
        material.lightingModel = .constant
        material.specular.contents = UIColor.black
        material.diffuse.wrapS = .clamp
        material.diffuse.wrapT = .clamp
        geometry.firstMaterial = material
        return geometry
    }
}
#endif
