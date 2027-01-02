#!/usr/bin/env python3
"""Check the release Home carousel and Journey entry on an installed Android build."""

import argparse
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("serial", help="ADB serial of the Android review device")
parser.add_argument("--adb", default="adb", help="Path to adb")
parser.add_argument("--screenshots", type=Path, help="Directory for verified screen captures")
parser.add_argument("--settings-only", action="store_true", help="Stop after Settings and Developer verification")
parser.add_argument("--cta-story", action="store_true",
                    help="Check shared Home CTA sizing and both Settings Story dismissal routes")
parser.add_argument("--guided-drags", action="store_true",
                    help="Exercise Forest 01 guide gestures on the 1080 × 2400 Pixel 7 review profile")
parser.add_argument("--weebee", action="store_true",
                    help="Replay the seeded WeeBee delivery, Backpack and advanced lessons on Pixel 7")
parser.add_argument("--board-entry", action="store_true",
                    help="Check isolated board entry, background return, recreation and reopen")
parser.add_argument("--journey-history", action="store_true",
                    help="Check score and combo sheets on a profile with an earned Forest 01 card")
parser.add_argument("--gameplay-history", action="store_true",
                    help="Check gameplay history on a profile with a resumable Forest 01 run")
parser.add_argument("--arcade", action="store_true",
                    help="Open all three Arcade modes and return to the Hub on an isolated review profile")
parser.add_argument("--collections", action="store_true",
                    help="Check Arcade Box and Journey Backpack from the Hub and each World")
args = parser.parse_args()
ADB = [args.adb, "-s", args.serial]
DUMP = "/data/local/tmp/stacktosix-release-home-check.xml"


def adb(*command):
    return subprocess.check_output([*ADB, *command], text=True)


def hierarchy():
    for _ in range(3):
        adb("shell", "rm", "-f", DUMP)
        result = adb("shell", "uiautomator", "dump", DUMP)
        if "dumped to:" in result:
            return list(ET.fromstring(adb("exec-out", "cat", DUMP)).iter("node"))
    raise AssertionError("Android did not return a fresh accessibility hierarchy")


def exact(nodes, attribute, value):
    node = next((node for node in nodes if node.get(attribute) == value), None)
    if node is None:
        raise AssertionError(f"Missing {attribute}={value!r} in the active screen")
    return node


def center(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.attrib["bounds"]))
    return str((x1 + x2) // 2), str((y1 + y2) // 2)


def tap(node):
    x, y = center(node)
    adb("shell", "input", "swipe", x, y, x, y, "100")


def await_node(predicate, description, timeout=15):
    deadline = time.monotonic() + timeout
    while True:
        nodes = hierarchy()
        match = next((node for node in nodes if predicate(node)), None)
        if match is not None:
            return match
        if time.monotonic() >= deadline:
            raise AssertionError(f"Timed out waiting for {description}")


def await_any_label(attribute, values, timeout=15):
    return await_node(lambda node: node.get(attribute) in values, f"{attribute} in {values!r}", timeout)


def await_label(attribute, value, timeout=15):
    return await_any_label(attribute, (value,), timeout)


def check_tutorial_header(meter_visible):
    nodes = hierarchy()
    assert not any(node.get("text") == "Stage 01" for node in nodes)
    assert not any(node.get("content-desc") == "Back to Forest" for node in nodes)
    meter = [node for node in nodes if node.get("content-desc") == "Special bar"]
    assert bool(meter) == meter_visible, "Special bar must follow the objective receipt"
    if meter:
        assert meter[0].get("clickable") == "false", "The early tutorial meter is display-only"


def capture(name):
    if args.screenshots is None:
        return
    args.screenshots.mkdir(parents=True, exist_ok=True)
    with (args.screenshots / f"stack-to-six-android-{name}.png").open("wb") as target:
        subprocess.run([*ADB, "exec-out", "screencap", "-p"], stdout=target, check=True)



def review_cell(column, row):
    # Pixel 7 review profile, using the release board's 128pt tile and 20pt gap.
    return round(151.475 + column * 196.1), round(511.363 + row * 196.1)


def check_guided_drags():
    display = adb("shell", "wm", "size")
    density = adb("shell", "wm", "density")
    assert re.findall(r"\d+x\d+", display)[-1] == "1080x2400"
    assert re.findall(r"\d+", density)[-1] == "420"

    def drag(start, end):
        adb("shell", "input", "swipe", *map(str, (*start, *end)), "800")

    three, two, one = review_cell(1, 3), review_cell(3, 5), review_cell(3, 1)
    tap(await_label("text", "Got it"))
    time.sleep(.5)
    drag(three, review_cell(0, 0))
    time.sleep(.45)
    assert not any(node.get("text") == "Merge and clear!" for node in hierarchy())
    # Pick up from the left edge, then release in the receiver's right-hand
    # grace zone. The offset puts the held face beyond the receiver itself.
    drag((three[0] - 78, three[1]), (two[0] + 98, two[1]))
    await_label("text", "Merge and clear!")
    capture("forest-guided-stack")
    tap(await_label("text", "Got it"))
    time.sleep(.5)
    drag(two, one)
    await_label("text", "Special bar")
    capture("forest-guided-merge-six")
    tap(await_label("text", "Got it"))
    time.sleep(.5)
    drag(review_cell(0, 0), review_cell(1, 0))
    time.sleep(.8)
    capture("forest-guided-free-play")
    print("PASS: rejected drop, 3+2 stack through pointer grace, 5+1 clear, Special bar and free-play input")

def check_weebee():
    assert re.findall(r"\d+x\d+", adb("shell", "wm", "size"))[-1] == "1080x2400"
    assert re.findall(r"\d+", adb("shell", "wm", "density"))[-1] == "420"

    def drag(start, end):
        x1, y1 = review_cell(*start)
        x2, y2 = review_cell(*end)
        adb("shell", "input", "swipe", *map(str, (x1, y1, x2, y2)), "520")
        time.sleep(1.1)

    def acknowledge(title):
        await_label("text", title)
        tap(await_label("text", "Got it"))
        time.sleep(.65)

    acknowledge("Clear the board")
    acknowledge("Let’s stack!")
    drag((1, 3), (3, 5))
    acknowledge("Merge and clear!")
    drag((3, 5), (3, 1))
    acknowledge("Special bar")
    for source, target in (
        ((0, 0), (1, 0)), ((2, 0), (1, 0)), ((0, 2), (1, 5)),
        ((2, 2), (1, 5)), ((1, 2), (4, 4))
    ):
        drag(source, target)
    await_label("text", "Special delivery!")
    capture("forest-delivery")
    tap(await_label("text", "Open backpack"))
    acknowledge("Let’s try your Special!")
    capture("forest-weebee")
    drag((2, 0), (4, 0))
    await_label("text", "Your backpack")
    tap(await_label("text", "Open backpack"))
    await_label("text", "Backpack")
    capture("forest-backpack")
    tap(await_label("content-desc", "Wee Bee"))
    await_label("text", "Wee Bee")
    capture("forest-weebee-story")
    tap(await_label("content-desc", "Close dice details"))
    await_label("text", "Backpack")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    acknowledge("Your combo")
    await_label("text", "Clear the board!")
    tap(await_label("text", "Keep going"))
    print("PASS: WeeBee delivery and merge, Backpack Story, Close and Back, combo and completion lessons")


def scroll_developer_to_end():
    bounds = hierarchy()[0].attrib["bounds"]
    width, height = map(int, re.findall(r"\d+", bounds)[-2:])
    for _ in range(2):
        adb("shell", "input", "swipe", str(width // 2), str(height * 4 // 5),
            str(width // 2), str(height // 5), "420")


def check_board_entry():
    await_label("text", "Reset Stage")
    scroll_developer_to_end()
    tap(await_label("text", "Replay tutorial"))
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    adb("shell", "am", "start", "-W", "-n", "com.taptapdesign.stacktosix/.MainActivity")
    await_label("text", "Clear the board")
    await_label("content-desc", "Forest Stage 1")
    check_tutorial_header(meter_visible=False)
    capture("board-entry-objective")
    tap(await_label("text", "Got it"))
    await_label("text", "Let’s stack!")

    before = adb("shell", "pidof", "com.taptapdesign.stacktosix").strip()
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    assert not any(n.get("package") == "com.taptapdesign.stacktosix" for n in hierarchy())
    adb("shell", "am", "kill", "com.taptapdesign.stacktosix")
    adb("shell", "am", "start", "-W", "-n", "com.taptapdesign.stacktosix/.MainActivity")
    assert adb("shell", "pidof", "com.taptapdesign.stacktosix").strip() != before
    await_label("text", "Let’s stack!")
    capture("board-entry-restored-guide")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    await_label("text", "Developer")
    scroll_developer_to_end()
    tap(await_label("text", "Replay tutorial"))
    await_label("text", "Clear the board")
    check_tutorial_header(meter_visible=False)
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    await_label("text", "Developer")
    tap(await_label("text", "Wild & Special Drag"))
    await_label("content-desc", "Wild & Special Drag")
    capture("board-entry-wild-fixture")
    print("PASS: prepared board opens, returns from background, restores its guide after process recreation, and reopens with the Wild fixture")


def replay_weebee():
    await_label("text", "Reset Stage")
    scroll_developer_to_end()
    seed = await_label("content-desc", "Fixed tutorial seed")
    restore_seed = seed.get("checked") == "false"
    if restore_seed:
        tap(seed)
    tap(await_label("text", "Replay tutorial"))
    try:
        check_weebee()
    finally:
        for _ in range(3):
            if any(node.get("text") == "Developer" for node in hierarchy()):
                break
            adb("shell", "input", "keyevent", "KEYCODE_BACK")
        if restore_seed:
            scroll_developer_to_end()
            tap(await_label("content-desc", "Fixed tutorial seed"))


def check_creator_story():
    tap(await_label("content-desc", "The story"))
    await_label("text", "The story")
    fact = await_label("text", "Fun fact: It all started with the Star.")
    close = await_label("content-desc", "Close")
    assert int(center(close)[0]) > int(center(fact)[0]), "Story Close belongs on the upper-right"
    capture("settings-story")
    tap(close)
    tap(await_label("content-desc", "The story"))
    await_label("text", "The story")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    await_label("content-desc", "Open developer tools")


def check_home_ctas():
    widths = []
    for label in ("Journey", "Arcade", "Settings"):
        tabs = [node for node in hierarchy() if node.get("content-desc") == label]
        # Journey artwork is also a shortcut. Use the footer control.
        tap(max(tabs, key=lambda node: int(center(node)[1])))
        cta = await_label("text", label)
        left, _, right, _ = map(int, re.findall(r"\d+", cta.attrib["bounds"]))
        widths.append(right - left)
        capture(f"home-{label.lower()}")
    assert max(widths) - min(widths) <= 1, widths
    size = re.findall(r"\d+x\d+", adb("shell", "wm", "size"))[-1]
    density = re.findall(r"\d+", adb("shell", "wm", "density"))[-1]
    if size == "1080x2400" and density == "420":
        assert all(540 <= width <= 580 for width in widths), widths
    tap(await_label("text", "Settings"))
    check_creator_story()
    print("PASS: common Home CTA sizing, Settings Story fact, upper-right Close and Android Back")


def check_settings():
    tap(exact(hierarchy(), "text", "Settings"))
    await_label("content-desc", "Vibration")
    nodes = hierarchy()
    vibration = exact(nodes, "content-desc", "Vibration")
    initial = vibration.get("checked")
    try:
        # Tap the body of the paper, to the left of the switch hit region.
        x, y = map(int, center(vibration))
        left, _, right, _ = map(int, re.findall(r"\d+", vibration.get("bounds")))
        card_x = str(x - (right - left))
        point_y = str(y)
        adb("shell", "input", "swipe", card_x, point_y, card_x, point_y, "100")
        assert exact(hierarchy(), "content-desc", "Vibration").get("checked") != initial
        tap(exact(hierarchy(), "content-desc", "Back to slider"))
        tap(exact(hierarchy(), "text", "Settings"))
        await_label("content-desc", "Vibration")
        nodes = hierarchy()
        assert exact(nodes, "content-desc", "Vibration").get("checked") != initial
        exact(nodes, "content-desc", "Sounds")
        exact(nodes, "content-desc", "Music")
        assert exact(nodes, "text", "Privacy Policy").get("clickable") == "true"
    finally:
        current = await_label("content-desc", "Vibration")
        if current.get("checked") != initial:
            tap(current)
    capture("settings")
    tap(await_label("text", "Privacy Policy"))
    await_label("text", "Stack to Six does not collect, transmit, sell, or share personal data.")
    capture("settings-privacy")
    privacy_close = await_label("content-desc", "Close Privacy Policy")
    title = await_label("text", "Privacy Policy")
    assert int(center(privacy_close)[0]) > int(center(title)[0])
    tap(privacy_close)
    await_label("content-desc", "Vibration")
    tap(await_label("text", "Privacy Policy"))
    await_label("content-desc", "Close Privacy Policy")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    await_label("content-desc", "Vibration")
    check_creator_story()
    tap(await_label("content-desc", "Open developer tools"))
    await_label("text", "3D Wood Preview")
    nodes = hierarchy()
    assert exact(nodes, "text", "Show Card").get("enabled") == "false"
    capture("developer")
    tap(exact(nodes, "text", "3D Wood Preview"))
    await_label("content-desc", "3D Wood Preview")
    capture("developer-wood")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    tap(await_label("text", "End Game"))
    await_label("content-desc", "End Game")
    if args.guided_drags:
        adb("shell", "input", "swipe", *map(str, (*review_cell(1, 4), *review_cell(3, 5))), "800")
        await_label("text", "Board cleared")
    capture("developer-end-game")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")

    def reveal_shortcuts():
        await_label("text", "Reset Stage")
        nodes = hierarchy()
        width, height = map(int, re.findall(r"\d+", nodes[0].attrib["bounds"])[-2:])
        adb("shell", "input", "swipe", str(width // 2), str(height * 4 // 5),
            str(width // 2), str(height // 3), "420")

    reveal_shortcuts()
    tap(await_label("text", "Wild & Special Drag"))
    await_label("content-desc", "Wild & Special Drag")
    capture("developer-wild-drag")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    reveal_shortcuts()
    tap(await_label("text", "Replay tutorial"))
    await_label("text", "Clear the board")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    reveal_shortcuts()
    tap(await_label("text", "Forest"))
    await_label("content-desc", "Stage 01")
    tap(exact(hierarchy(), "content-desc", "Back to Developer"))
    await_label("text", "Reset Stage")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    await_label("content-desc", "Vibration")
    nodes = hierarchy()
    assert exact(nodes, "content-desc", "Vibration").get("checked") == initial
    tap(exact(nodes, "content-desc", "Back to slider"))
    exact(hierarchy(), "text", "Settings")
    print("PASS: Settings controls, saved Vibration, Developer replay and Forest return")


def check_journey_history(nodes):
    tap(exact(nodes, "content-desc", "Journey"))
    tap(await_label("text", "Journey"))
    tap(await_label("content-desc", "Forest world"))
    units = hierarchy()
    stage = next(node for node in units if node.get("content-desc") in ("Stage 01", "Stage 01, continue"))
    tap(stage)
    await_label("text", "Stage 01")
    for stat, subtitle, filename in (
            ("High score", "Your best scores so far", "journey-high-score"),
            ("Best combo", "Longest combos in the game.", "journey-best-combo")):
        nodes = hierarchy()
        target = next(node for node in nodes if (node.get("content-desc") or "").startswith(stat + ", "))
        x, y = map(int, center(target))
        display = re.findall(r"(\d+)x(\d+)", adb("shell", "wm", "size"))
        width = int(display[-1][0])
        distance = round(width * .24) * (1 if x < width / 2 else -1)
        adb("shell", "input", "swipe", str(x), str(y), str(x + distance), str(y), "480")
        artwork = await_label("content-desc", "Stage 01 artwork")
        assert not any(node.get("text") == subtitle for node in hierarchy())
        capture(filename + "-drag-flipped")
        front_x, front_y = map(int, center(artwork))
        adb("shell", "input", "swipe", str(front_x), str(front_y),
            str(front_x - distance), str(front_y), "480")
        await_label("text", "Stage 01")
        target = await_node(lambda node: (node.get("content-desc") or "").startswith(stat + ", "),
                            stat + " after the return flip")
        tap(target)
        await_label("text", subtitle)
        capture(filename)
        tap(await_label("content-desc", "Close history"))
        await_label("text", "Stage 01")
    tap(await_label("content-desc", "Close stage card"))
    await_label("content-desc", stage.get("content-desc"))
    print("PASS: swipes from both stats flip the card, taps open history, and both X controls return")


def check_gameplay_history(nodes):
    tap(exact(nodes, "content-desc", "Journey"))
    tap(await_label("text", "Journey"))
    tap(await_label("content-desc", "Forest world"))
    tap(await_label("content-desc", "Stage 01, continue"))
    tap(await_label("text", "Continue"))
    await_label("content-desc", "Close")

    def counter(prefix):
        return next(node for node in hierarchy()
                    if node.get("clickable") == "true"
                    and node.get("content-desc", "").startswith(prefix))

    score = counter("Score ")
    tap(score)
    await_label("text", "High Score")
    await_label("text", "Recent scores")
    assert any(node.get("content-desc", "").endswith(", Current") for node in hierarchy())
    capture("gameplay-high-score")
    tap(await_label("content-desc", "Close history"))
    await_label("content-desc", score.get("content-desc"))

    combo = counter("Combo ")
    tap(combo)
    await_label("text", "Combo")
    assert any(node.get("content-desc", "").endswith(", Current") for node in hierarchy())
    capture("gameplay-best-combo")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    await_label("content-desc", combo.get("content-desc"))
    print("PASS: gameplay High Score and Combo current rows, X and Android Back")


def check_arcade(nodes):
    modes = ("Endurance", "One Lucky Drop", "Slow Burn")
    tap(exact(nodes, "content-desc", "Arcade"))
    tap(await_label("text", "Arcade"))
    capture("arcade-hub")
    for mode in modes:
        tap(await_label("content-desc", mode))
        capture_name = mode.lower().replace(" ", "-")
        await_any_label("text", ("Play", "Continue"))
        title = await_label("text", mode)
        capture("arcade-" + capture_name + "-card")
        left, top, right, bottom = map(int, re.findall(r"\d+", title.get("bounds")))
        x1 = str(left + (right - left) // 4)
        x2 = str(right - (right - left) // 4)
        y = str((top + bottom) // 2)
        adb("shell", "input", "swipe", x1, y, x2, y, "300")
        records = await_label("text", "High Score")
        capture("arcade-" + capture_name + "-records")
        _, records_y = center(records)
        adb("shell", "input", "swipe", x2, records_y, x1, records_y, "300")
        tap(await_any_label("text", ("Play", "Continue")))
        board = await_any_label("content-desc", ("Round 01", "Arcade tutorial"))
        capture("arcade-" + capture_name + "-board")
        adb("shell", "input", "keyevent", "KEYCODE_HOME")
        adb("shell", "am", "start", "-W", "-n", "com.taptapdesign.stacktosix/.MainActivity")
        await_label("content-desc", board.get("content-desc"))
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        exit_or_hub = await_node(
            lambda node: node.get("content-desc") == modes[0]
            or node.get("text") == "Exit" and node.get("clickable") == "true",
            "Arcade Hub or gameplay Exit confirmation")
        if exit_or_hub.get("text") == "Exit":
            tap(exit_or_hub)
        await_label("content-desc", modes[0])
        if any(node.get("text") in ("Play", "Continue") for node in hierarchy()):
            adb("shell", "input", "keyevent", "KEYCODE_BACK")
            await_label("content-desc", modes[0])
        print(f"PASS: Arcade {mode} card, board, foreground resume, and return")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    await_label("text", "Arcade")
    await_label("content-desc", "Settings")
    print("PASS: Arcade returns to the selected Home slide")


def check_collections(nodes):
    tap(exact(nodes, "content-desc", "Arcade"))
    tap(await_label("text", "Arcade"))
    tap(await_label("content-desc", "Box"))
    box_close = await_label("content-desc", "Close Box")
    cubero = await_label("content-desc", "CUBERO")
    box_section = await_label("text", "Arcade")
    box_nodes = hierarchy()
    assert any(re.fullmatch(r"\d+ / \d+", node.get("text", "")) for node in box_nodes)
    box_label_gap = int(center(box_section)[1]) - int(center(box_close)[1])
    assert int(center(box_section)[1]) < int(center(cubero)[1])
    capture("arcade-box")
    tap(cubero)
    await_label("text", "Cubero")
    capture("arcade-box-cubero")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    await_label("content-desc", "CUBERO")
    tap(await_label("content-desc", "Close Box"))
    await_label("content-desc", "Endurance")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    tap(await_label("content-desc", "Journey"))
    tap(await_label("text", "Journey"))
    tap(await_label("content-desc", "Backpack"))
    first = await_any_label("content-desc", ("Wee Bee", "Wee Bee Locked"))
    forest = await_label("text", "Forest")
    close = await_label("content-desc", "Close Backpack")
    if "1080x2400" in adb("shell", "wm", "size") and "420" in adb("shell", "wm", "density"):
        first_left = int(re.findall(r"\d+", first.attrib["bounds"])[0])
        forest_left = int(re.findall(r"\d+", forest.attrib["bounds"])[0])
        assert abs(first_left - 84) <= 2 and abs(first_left - forest_left) <= 2
        label_gap = int(center(forest)[1]) - int(center(close)[1])
        assert 190 <= label_gap <= 235, label_gap
        assert abs(box_label_gap - label_gap) <= 2, (box_label_gap, label_gap)
    capture("journey-backpack")
    tap(await_label("content-desc", "Close Backpack"))
    await_label("content-desc", "Forest world")

    for name in ("Forest", "Beach", "Area 55"):
        tap(await_label("content-desc", f"{name} world"))
        # Wait for the map itself, then allow its input to settle before the header tap.
        await_label("text", name)
        tap(await_label("content-desc", "Backpack"))
        await_label("content-desc", "Close Backpack")
        first = {
            "Forest": ("Wee Bee", "Wee Bee Locked"),
            "Beach": ("JUICE", "JUICE Locked"),
            "Area 55": ("BIBI RIBI", "BIBI RIBI Locked"),
        }[name]
        named = await_any_label("content-desc", first)
        assert any(node.get("text") == name and
                   int(center(node)[1]) < int(center(named)[1]) for node in hierarchy())
        capture("backpack-origin-" + name.lower().replace(" ", "-"))
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        await_label("text", name)
        tap(await_label("content-desc", "Back to Journey"))
    print("PASS: Arcade Box and Story, Journey Backpack from Hub and three origin Worlds")


try:
    launch = adb("shell", "am", "start", "-W", "-n", "com.taptapdesign.stacktosix/.MainActivity")
    assert "Status: ok" in launch, launch
    nodes = hierarchy()
    # A previous review may have left any world or the board open. Use the
    # app's Back stack and leave all existing save data in place.
    for _ in range(4):
        if any(node.get("content-desc") == "Arcade" for node in nodes):
            break
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        nodes = hierarchy()
    exact(nodes, "content-desc", "Arcade")

    if args.collections:
        check_collections(nodes)
        raise SystemExit(0)
    if args.arcade:
        check_arcade(nodes)
        raise SystemExit(0)
    if args.gameplay_history:
        check_gameplay_history(nodes)
        raise SystemExit(0)
    if args.journey_history:
        check_journey_history(nodes)
        raise SystemExit(0)
    if args.cta_story:
        check_home_ctas()
        raise SystemExit(0)
    tap(exact(nodes, "content-desc", "Arcade"))
    exact(hierarchy(), "text", "Arcade")
    capture("home-arcade")
    tap(exact(hierarchy(), "content-desc", "Settings"))
    exact(hierarchy(), "text", "Settings")
    capture("home-settings")
    if args.weebee or args.board_entry:
        tap(await_label("text", "Settings"))
        tap(await_label("content-desc", "Open developer tools"))
        if args.board_entry:
            check_board_entry()
        else:
            replay_weebee()
        raise SystemExit(0)
    check_settings()
    if args.settings_only:
        raise SystemExit(0)

    # Rightward swipes return from Settings through Arcade to Journey.
    nodes = hierarchy()
    width, height = map(int, re.findall(r"\d+", nodes[0].attrib["bounds"])[-2:])
    for name in ("Arcade", "Journey"):
        adb("shell", "input", "swipe", str(width // 5), str(height // 2),
            str(width * 4 // 5), str(height // 2), "350")
        exact(hierarchy(), "text", name)

    capture("home")
    tap(exact(hierarchy(), "text", "Journey"))
    await_label("content-desc", "Forest world")
    nodes = hierarchy()
    worlds = (("Forest world", "Forest"), ("Area 55 world", "Area 55"), ("Beach world", "Beach"))
    counters = [node for node in nodes if node.get("text") == "0 / 10"]
    assert len(counters) == 3, "Expected the three fresh Journey progress flags"
    # Reconstruct the banner from the island lane. The original full-banner
    # label sat on the correct side of the screen but centered on the pole.
    counters.sort(key=lambda node: int(center(node)[1]))
    for index, (counter, (world, _)) in enumerate(zip(counters, worlds)):
        island = exact(nodes, "content-desc", world)
        left, _, right, _ = map(int, re.findall(r"\d+", island.get("bounds")))
        lane = (right - left) / 0.65
        banner_width = lane * 0.35
        mirrored = index == 1
        banner_x = left - banner_width + lane / 9 if mirrored else right - lane / 9
        cloth_center = 0.26 if mirrored else 0.74
        counter_x = int(center(counter)[0])
        assert abs(counter_x - (banner_x + banner_width * cloth_center)) < banner_width * 0.1, world
    capture("journey")
    for world, title in worlds:
        tap(exact(nodes, "content-desc", world))
        # Original map artwork is decoded asynchronously on first entry.
        deadline = time.monotonic() + 15
        while True:
            map_nodes = hierarchy()
            if any((node.get("content-desc") or "").startswith("Stage ") for node in map_nodes):
                break
            if time.monotonic() >= deadline:
                raise AssertionError(f"{title} did not expose its stages")
        exact(map_nodes, "text", title)
        capture(title.lower().replace(" ", ""))
        if title == "Forest":
            stage = next(node for node in map_nodes
                         if node.get("clickable") == "true"
                         and re.fullmatch(r"Stage 0?1", node.get("content-desc", "")))
            tap(stage)
            await_label("text", "Clear the board")
            check_tutorial_header(meter_visible=False)
            capture("forest-stage-one-objective")
            adb("shell", "input", "keyevent", "KEYCODE_HOME")
            # Wait until Android has actually stopped this surface before resuming.
            deadline = time.monotonic() + 10
            while any(node.get("package") == "com.taptapdesign.stacktosix" for node in hierarchy()):
                if time.monotonic() >= deadline:
                    raise AssertionError("Android did not background the Stage")
            adb("shell", "am", "start", "-W", "-n", "com.taptapdesign.stacktosix/.MainActivity")
            await_label("text", "Clear the board")
            tap(await_label("text", "Got it"))
            await_label("text", "Let’s stack!")
            await_label("content-desc", "Special bar")
            check_tutorial_header(meter_visible=True)
            capture("forest-stage-one")
            if args.guided_drags:
                check_guided_drags()
            adb("shell", "input", "keyevent", "KEYCODE_BACK")
            await_label("text", "Forest")
            map_nodes = hierarchy()
        tap(exact(map_nodes, "content-desc", "Back to Journey"))
        nodes = hierarchy()

    tap(exact(nodes, "content-desc", "Back to slider"))
    exact(hierarchy(), "text", "Journey")
    print("PASS: Home tabs, swipes, Journey Hub all three world maps, Forest Stage 1 entry, objective acknowledgment and return")
finally:
    adb("shell", "rm", "-f", DUMP)
