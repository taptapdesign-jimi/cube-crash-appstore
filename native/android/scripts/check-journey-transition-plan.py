#!/usr/bin/env python3
"""Exercise the Android renderer's shared Journey projections on phone and tablet."""

import json
import math
from pathlib import Path
import subprocess
import tempfile

project = Path(__file__).resolve().parents[1]
bridge = project / "engine-probe" / "Sources" / "AndroidWorldBridge"
sources = [
    "JourneyTransitionBridge.swift", "NativeBoardTransitionPlan.swift",
    "NativeTransitionThemeLayers.swift", "NativeTransitionSceneGeometry.swift",
    "NativeTransitionScenePlan.swift", "NativeTransitionInterpolation.swift",
    "NativeTransitionCloudPlan.swift", "NativeForestTransitionBees.swift",
    "NativeTransitionRoboCombatPlan.swift",
]

with tempfile.TemporaryDirectory() as work:
    temporary = Path(work)
    main = temporary / "main.swift"
    main.write_text("""
import Foundation
for (width, height) in [(390.0, 844.0), (1032.0, 1376.0)] {
    for variation: Int32 in [0, 1] {
        for board: Int32 in [1, 11, 21] {
            let report = journeyTransitionFrames(width, height, 84, 17531, board, variation)!
            print(String(cString: report))
            free(report)
        }
    }
}
""")
    probe = temporary / "forest-transition-probe"
    subprocess.run(["swiftc", "-module-cache-path", str(temporary / "modules"),
                    *[str(bridge / name) for name in sources], str(main), "-o", str(probe)], check=True)
    plans = subprocess.check_output([str(probe)], text=True).splitlines()

assert len(plans) == 12
for projection, plan in enumerate(map(json.loads, plans)):
    theme = projection % 3
    assets = plan["assets"]
    frames = plan["frames"]
    rate = plan["fps"]
    assert rate == 120
    assert 3 < plan["duration"] < 6
    assert len(plan["haptics"]) == 4
    assert plan["haptics"] == sorted(plan["haptics"])
    assert len(frames) == math.ceil(plan["duration"] * rate) + 1
    assert len(assets) == len(set(assets))
    resources = project.parent / "standalone" / "Stack to Six" / "NativeAssets.bundle"
    assert all((resources / asset[2:]).is_file() for asset in assets)
    visible_at = {}
    visible_last = {}
    for index, frame in enumerate(frames):
        assert (len(frame) - 2) % 10 == 0
        assert all(math.isfinite(value) for value in frame)
        for offset in range(2, len(frame), 10):
            asset, _, _, width, height, _, alpha, *_ = frame[offset:offset + 10]
            assert -2 <= asset < len(assets)
            if width != 0 and height != 0 and alpha > 0:
                visible_at.setdefault(asset, index / rate)
                visible_last[asset] = index / rate
    start = 1.30 if theme == 2 else .30
    assert start <= visible_at[-1] < start + .02
    assert start + .30 <= visible_at[-2] < start + .32
    assert not any(frames[-1][i + 6] > 0 for i in range(2, len(frames[-1]), 10))
    if theme == 0:
        assert 3.75 < plan["duration"] < 3.9
        assert len(assets) == 21
        assert 2.53 < visible_last[-1] < 2.56
        assert 2.93 < visible_last[-2] < 2.96
        assert all(asset in visible_at for asset in range(14)), "Forest layer or cloud was never visible"
        assert any(asset in visible_at for asset in range(14, 21)), "No bee was visible"
    elif theme == 1:
        assert all(asset in visible_at for asset in range(8)), "A Beach layer was never visible"
        bottle = assets.index("./assets/journey assets/beach/bottle.png")
        ball = assets.index("./assets/journey assets/beach/lopta.png")
        first_x = {}
        for frame in frames:
            for i in range(2, len(frame), 10):
                asset = frame[i]
                if asset in (bottle, ball) and frame[i + 6] > 0:
                    first_x.setdefault(asset, frame[i + 1])
        assert (first_x[bottle] < first_x[ball]) == bool((projection // 3) % 2)
    else:
        ship = assets.index("./assets/journey assets/robo/ship1.png")
        beam = assets.index("./assets/journey assets/robo/beam3.png")
        assert ship in visible_at and beam in visible_at
        assert any(frame[i] == beam and frame[i + 4] < 0
                   for frame in frames for i in range(2, len(frame), 10)), "Missing mirrored second beam"

print("PASS: Forest, Beach and Area 55 scene, digit and exit projections on phone and tablet")
