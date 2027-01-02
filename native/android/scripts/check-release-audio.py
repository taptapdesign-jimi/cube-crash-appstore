#!/usr/bin/env python3
"""Verify Android packages the original iOS cue and speech assets seekably."""

import io
import json
from pathlib import Path
import sys
import wave
import zipfile

repo = Path(__file__).resolve().parents[3]
masters = Path(sys.argv[2]) if len(sys.argv) > 2 else repo
prefix = "assets/release-audio/"
with zipfile.ZipFile(sys.argv[1]) as apk:
    bundle = json.loads(apk.read(prefix + "catalog.json"))
    catalog = json.loads((repo / "native/gameplay-state/NativeAudioCatalog.json").read_text())["catalog"]
    assert bundle["catalog"] == catalog, "Android cue data differs from iOS"
    sources = {cue["source"] for cues in catalog.values() for cue in cues}
    sources.update(path for pool in bundle["speech"].values() for path in pool)
    for kind, bank in bundle["resultTitles"].items():
        swift = (repo / f"native/gameplay-results/Native{kind.capitalize()}BoardTitleVoice.swift").read_text()
        assert bank["sources"], kind
        for title, source in bank["sources"].items():
            assert f'Entry(title:"{title}",source:"{source}")' in swift, title
            sources.add(source)
    authored = [entry for entry in apk.infolist() if entry.filename.startswith(prefix + "assets/sound/")]
    assert sources <= {entry.filename.removeprefix(prefix) for entry in authored}
    for entry in authored:
        assert entry.compress_type == zipfile.ZIP_STORED, entry.filename
        assert apk.read(entry) == (masters / entry.filename.removeprefix(prefix)).read_bytes(), entry.filename

    soundtrack = {
        "menu": ("theme-loop-v1/SIx-theme-runtime-intro-loop.wav", 98799, 2865171),
        "gameplay": ("taptap-gameplay-v1/taptap-gameplay-intro-loop.wav", 195122, 3317074),
    }
    for name, (source, start, end) in soundtrack.items():
        with wave.open(str(masters / "assets/sound/soundtrack" / source)) as master:
            for part, frames in (("intro", start), ("loop", end - start)):
                entry = apk.getinfo(prefix + f"{name}-{part}.wav")
                assert entry.compress_type == zipfile.ZIP_STORED, entry.filename
                with wave.open(io.BytesIO(apk.read(entry))) as clip:
                    assert clip.getparams()[:3] == master.getparams()[:3]
                    assert clip.getnframes() == frames
                    assert clip.readframes(frames) == master.readframes(frames), entry.filename
    print(f"PASS {len(authored)} original clips, {len(catalog)} cue groups, "
          f"{len(bundle['speech'])} speech pools and four exact soundtrack segments")
