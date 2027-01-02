#!/usr/bin/env python3
"""Emit a source inventory from the built Android catalog for the iOS parity audit."""

import argparse
import csv
import json
from pathlib import Path
import re
import sys
import zipfile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("apk", type=Path)
args = parser.parse_args()
repo = Path(__file__).resolve().parents[3]
android = repo / "native/android/app/src/main/java/com/taptapdesign/stacktosix"
ios = repo / "native/gameplay-app"
prefix = "assets/release-audio/"
with zipfile.ZipFile(args.apk) as archive:
    manifest = json.loads(archive.read(prefix + "catalog.json"))
    packaged = {
        file.removeprefix(prefix) for file in archive.namelist()
        if file.startswith(prefix + "assets/sound/")
    }


def literal_sites(files):
    sites = {}
    for path in files:
        for index, line in enumerate(path.read_text().splitlines(), 1):
            for literal in re.findall(r'"([^"\\]+)"', line):
                sites.setdefault(literal, set()).add(f"{path.name}:{index}")
    return sites


native_sites = literal_sites([
    ios / "NativeGameplayAudioOwner.swift",
    ios / "NativeRecordedSceneSpeech.swift",
    ios / "NativeBootstrap.swift",
    repo / "native/gameplay-ambient/NativeJourneyAmbientOwner.swift",
])
android_sites = literal_sites(sorted(android.glob("*.java")))
writer = csv.writer(sys.stdout, delimiter="\t", lineterminator="\n")
writer.writerow(("family", "group_or_asset", "voice", "original", "gain", "rate",
                 "delay_seconds", "stop_after_seconds", "fade_seconds",
                 "iOS_literal_sites", "Android_literal_sites", "coverage"))
listed = set()


def emit(family, group, clip, voice="", gain="", rate="", delay="", stop="", fade=""):
    listed.add(clip)
    ios_matches = native_sites.get(group, set()) | native_sites.get(clip, set())
    android_matches = android_sites.get(group, set()) | android_sites.get(clip, set())
    writer.writerow((family, group, voice, clip, gain, rate, delay, stop, fade,
                     ", ".join(sorted(ios_matches)), ", ".join(sorted(android_matches)),
                     "Needs interaction proof" if clip in packaged else "Asset missing from APK"))


for group, cues in sorted(manifest["catalog"].items()):
    for cue in cues:
        emit("Cue", group, cue["source"], cue["voice"], cue["gain"], cue["rate"],
             cue["delay"], cue["stopAfter"], cue["fadeOut"])
for scene, clips in sorted(manifest["speech"].items()):
    for clip in clips:
        emit("Recorded speech", scene, clip)
for clip in sorted(packaged - listed):
    emit("Other packaged audio", clip, clip)
