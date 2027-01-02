#!/usr/bin/env python3
"""Refresh the Android Wood atlas from the checked-out iOS UIKit renderer."""
from pathlib import Path
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[3]
if len(sys.argv) != 2:
    raise SystemExit("Pass the already-booted iOS simulator UDID.")
src=(root / 'native/gameplay-ui/NativeDeveloperWoodDice.swift').read_text()
s=src[:src.index('    static func debrisTexture')]+ '}\n'
s=s.replace('UIImage(named: "DeveloperHoneyBrownWood\\($0)")','UIImage(contentsOfFile: CommandLine.arguments[1] + "/DeveloperHoneyBrownWood\\($0).imageset/reference.png")')
s += '''
@main struct Export {
    @MainActor static func main() throws {
        let out = URL(fileURLWithPath: CommandLine.arguments[2], isDirectory: true)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let image = UIGraphicsImageRenderer(size: CGSize(width: 912, height: 1824), format: format).image { _ in
            for value in 1...6 {
                for grain in 0..<6 {
                    let x = grain * 152
                    let y = (value - 1) * 152
                    NativeDeveloperWoodDice.referenceArtwork(for: value, grain: grain)!.draw(at: CGPoint(x:x,y:y))
                    NativeDeveloperWoodDice.lowerArtwork(for: value, grain: grain)!.draw(at: CGPoint(x:x,y:y+912))
                }
            }
        }
        try image.pngData()!.write(to: out.appendingPathComponent("release_wood_faces.png"))
    }
}
'''
ios = root / "native/standalone/Stack to Six/Assets.xcassets"
out = root / "native/android/app/src/main/res/drawable-nodpi"
sdk = subprocess.check_output(["xcrun", "--sdk", "iphonesimulator", "--show-sdk-path"], text=True).strip()
arch = subprocess.check_output(["uname", "-m"], text=True).strip()
with tempfile.TemporaryDirectory(prefix="stack-to-six-wood-") as work:
    source, binary = Path(work) / "Export.swift", Path(work) / "Export"
    source.write_text(s)
    subprocess.run(["xcrun", "--sdk", "iphonesimulator", "swiftc", "-parse-as-library", "-target",
                    f"{arch}-apple-ios26.0-simulator", "-sdk", sdk, str(source), "-o", str(binary)], check=True)
    subprocess.run(["xcrun", "simctl", "spawn", sys.argv[1], str(binary), str(ios), str(out)], check=True)
