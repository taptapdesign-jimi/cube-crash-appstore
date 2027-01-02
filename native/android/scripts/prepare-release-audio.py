#!/usr/bin/env python3
"""Stage Android audio from the same cue data and source masters as iOS."""

import json
from pathlib import Path
import re
import shutil
import sys
import wave

repo, original, output = map(Path, sys.argv[1:])
catalog = json.loads((repo / "native/gameplay-state/NativeAudioCatalog.json").read_text())["catalog"]
speech_source = (repo / "native/gameplay-app/NativeRecordedSceneSpeech.swift").read_text()
speech_section = speech_source.split("static let sources:[String:[String]] = [", 1)[1]
speech_section = speech_section.split("\n    ]", 1)[0]
speech = {
    key: re.findall(r'"(assets/sound/[^"]+)"', paths)
    for key, paths in re.findall(r'"([^"]+)": \[([^\]]+)\]', speech_section)
}
def speech_sources(name):
    declaration = next(line for line in speech_source.splitlines()
                       if line.startswith(f"    static let {name}:"))
    expression = speech_source.split(declaration, 1)[1].split("\n    ]", 1)[0] if declaration.endswith("[") else ""
    return re.findall(r'"(assets/sound/[^"]+)"', declaration + expression)


hints = speech_sources("legendaryHintSpeechSources")
speech_policy = {
    "stageHints": hints,
    "stageIncompleteOnly": speech_sources("incompleteStageSpeechSources"),
    "boosted": hints + speech_sources("boostedSpeechSources"),
    "fullGain": speech_sources("fullGainSpeechSources"),
    "detailScale": float(re.search(r"static let detailSpeechScale=([0-9.]+)", speech_source)[1]),
}
assert hints and speech_policy["stageIncompleteOnly"] and speech_policy["fullGain"]
assert set(hints) <= set(speech["journey-stage-open"])

result_titles = {}
for kind in ("clean", "fail"):
    swift = (repo / f"native/gameplay-results/Native{kind.capitalize()}BoardTitleVoice.swift").read_text()
    entries = dict(re.findall(r'Entry\(title:"([^"]+)",source:"(assets/sound/[^"]+)"\)', swift))
    gain_pattern = r"cleanBoardTitleSpeechGain=([0-9.]+)" if kind == "clean" else r'voice:"native-fail-title",gain:([0-9.]+)'
    gain = float(re.search(gain_pattern, speech_source if kind == "clean" else swift)[1])
    # Android currently displays only Oops! on its failed result sheet.
    result_titles[kind] = {"gain": gain, "sources": entries if kind == "clean" else {"Oops!": entries["Oops!"]}}

ambient_source = (repo / "native/gameplay-ambient/NativeJourneyAmbientOwner.swift").read_text()
ambient = set(re.findall(r'"(assets/sound/[^"]+\.wav)"', ambient_source))
extra = {
    "assets/sound/coins/final score.wav",
    "assets/sound/cjelina flip/Gentle_airy_whoosh_w_#4-1789152312787.wav",
    "assets/sound/card reveal/poof.wav",
    "assets/sound/coins/hud coin.wav",
    "assets/sound/coins/tnt coin.wav",
    "assets/sound/Board transitions/Beach/beach ambiance.wav",
}
for family in ("NativeBloobAudio", "NativeBloobBallAudio", "NativeCoconutContactAudio"):
    swift = (repo / f"native/gameplay-app/{family}.swift").read_text()
    extra.update(name for name in re.findall(r'"(assets/sound/[^"]+\.(?:wav|mp3))"', swift)
                 if "\\(" not in name)
extra.update("assets/sound/Wild and special kockice/bloob ball/" + name + ".wav"
             for name in ("paint splat", "splat", "bluub1", "bluub2", "bluub3", "bluub4",
                          "massive gas leak", "radio break", "air", "bum puf"))
extra.add("assets/sound/Board transitions/Area 55/beams.wav")
extra.update("assets/sound/Wild and special kockice/coconut/" + name + ".wav"
             for name in ("coconut shards", "coconut1", "coconut2"))
for name in ("guitar1", "guitar2", "chair", "nogomet", "kokcice", "camera", "watering",
             "paperbag", "smile", "gamer", "gemer2", "sleepy1", "sleepy2"):
    extra.add(f"assets/sound/logo transitions/{name}.wav")

root = output / "release-audio"
root.mkdir(parents=True, exist_ok=True)
paths = {cue["source"] for cues in catalog.values() for cue in cues}
paths |= {path for choices in speech.values() for path in choices} | ambient | extra
paths |= {path for title_set in result_titles.values() for path in title_set["sources"].values()}
for source in sorted(paths):
    target = root / source
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(original / source, target)

# Preserve the exact PCM frames selected by NativeSoundtrackRouteOwner.
# Separate the one-time intro from the loop so Android can repeat the loop
# without replaying the opening. The source masters remain untouched.
soundtrack = {
    "menu": ("theme-loop-v1/SIx-theme-runtime-intro-loop.wav", 98799, 2865171),
    "gameplay": ("taptap-gameplay-v1/taptap-gameplay-intro-loop.wav", 195122, 3317074),
}
for name, (source, start, end) in soundtrack.items():
    with wave.open(str(original / "assets/sound/soundtrack" / source), "rb") as master:
        assert master.getframerate() == 48000 and end <= master.getnframes()
        for part, frames in (("intro", start), ("loop", end - start)):
            with wave.open(str(root / f"{name}-{part}.wav"), "wb") as target:
                target.setnchannels(master.getnchannels())
                target.setsampwidth(master.getsampwidth())
                target.setframerate(master.getframerate())
                target.writeframes(master.readframes(frames))
(root / "catalog.json").write_text(json.dumps({"catalog": catalog, "speech": speech, "speechPolicy": speech_policy, "resultTitles": result_titles}))
print(f"Staged {len(paths)} original clips, {len(catalog)} cue groups and {len(speech)} speech pools")
