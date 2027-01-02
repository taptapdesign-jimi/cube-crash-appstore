"""Check the Android tutorial speech contract and its seekable packaged originals."""

from pathlib import Path
import json
import sys
import wave
import zipfile


ROOT = Path(__file__).resolve().parents[3]
NATIVE_BUNDLE = ROOT / "native/standalone/Stack to Six/NativeAssets.bundle"
MANIFEST = ROOT / "docs/audio/audio-runtime-owners.json"


def main() -> None:
    owners = json.loads(MANIFEST.read_text())["nativeOwners"]
    owner = next(entry for entry in owners if entry["id"] == "android-forest-tutorial-speech")
    files = [NATIVE_BUNDLE / name.removeprefix("./") for name in owner["sources"]]
    for path in files:
        with wave.open(str(path)) as clip:
            length = clip.getnframes() / clip.getframerate()
            assert 0 < length < 20, f"Unexpected recording duration {length}: {path}"
            assert clip.getnchannels() in (1, 2), f"Invalid channel count: {path}"
            assert clip.getsampwidth() in (2, 3, 4), f"Unexpected PCM width: {path}"
    if len(sys.argv) > 1:
        with zipfile.ZipFile(sys.argv[1]) as apk:
            for path in files:
                asset = apk.getinfo(f"assets/tutorial-speech/{path.name}")
                assert asset.compress_type == zipfile.ZIP_STORED, f"Asset is not seekable: {asset.filename}"
                assert apk.read(asset) == path.read_bytes(), f"Packaged sound differs: {asset.filename}"
    print(f"PASS {len(files)} release tutorial and detail voice files")


if __name__ == "__main__":
    main()
