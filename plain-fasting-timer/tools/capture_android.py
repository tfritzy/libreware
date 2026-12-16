"""Captures the raw app screens for the store graphics, in every store language.

Needs a phone or emulator (Android 13+) on adb and the debug build installed:
    cd android && ./gradlew installDebug
    python tools/capture_android.py [--lang ja-JP ...]

The debug build (package com.libreware.plainfastingtimer.debug) installs next to the Play
build, so real fasts are never touched. It seeds a demo history and a running fast.

Writes store/android/raw[-<lang>]/raw-{timer,plan,history,timer-dark}.png, and raw-weight.png for en-US.
"""
import argparse
import html
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PKG = "com.libreware.plainfastingtimer.debug"
ACTIVITY = f"{PKG}/io.libreware.plainfastingtimer.MainActivity"
ADB = shutil.which("adb") or os.path.expandvars(r"C:\Android\Sdk\platform-tools\adb.exe")

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import i18n  # noqa: E402

i18n.load_languages()

# Play listing code -> (device locale, 24-hour clock, i18n language code)
LANGS = {
    "en-US": ("en-US", False, "en"),
    "es-419": ("es-419", True, "es"),
    "pt-BR": ("pt-BR", True, "pt"),
    "de-DE": ("de-DE", True, "de"),
    "fr-FR": ("fr-FR", True, "fr"),
    "ja-JP": ("ja-JP", True, "ja"),
    "hi-IN": ("hi-IN", False, "hi"),
    "id": ("id-ID", True, "id"),
    "ru-RU": ("ru-RU", True, "ru"),
    "uk": ("uk-UA", True, "uk"),
    "pl-PL": ("pl-PL", True, "pl"),
    "it-IT": ("it-IT", True, "it"),
    "nl-NL": ("nl-NL", True, "nl"),
    "tr-TR": ("tr-TR", True, "tr"),
    "vi": ("vi-VN", True, "vi"),
    "th": ("th-TH", True, "th"),
    "ms": ("ms-MY", True, "ms"),
    "ko-KR": ("ko-KR", False, "ko"),
    "zh-CN": ("zh-CN", True, "zh-Hans"),
    "zh-TW": ("zh-TW", False, "zh-Hant"),
    "ar": ("ar-EG", False, "ar"),
    "ur": ("ur-PK", False, "ur"),
    "bn-BD": ("bn-BD", False, "bn"),
}

MIN = 60_000
HOUR = 60 * MIN
DAY = 24 * HOUR


def adb(*args, binary=False, check=False):
    r = subprocess.run([ADB, *args], capture_output=True, check=check)
    return r.stdout if binary else r.stdout.decode("utf-8", "replace")


def sh(cmd):
    return adb("shell", cmd)


def text(lang, key):
    return i18n.S[key][lang]


def demo_fasts(now):
    lengths = [(15, 31), (20, 15), (16, 5), (18, 2), (16, 40), (14, 20), (17, 5), (16, 12)]
    goals = [16, 20, 16, 18, 16, 14, 16, 16]
    offsets = [-35, 10, -20, 0, 25, -10, 15, -5]
    active_start = now - (12 * HOUR + 47 * MIN)
    rows = [dict(id="active", start=active_start, goalMinutes=16 * 60)]
    for i, ((h, m), goal, off) in enumerate(zip(lengths, goals, offsets)):
        start = active_start - (len(lengths) - i) * DAY + off * MIN
        rows.append(dict(id=f"d{i}", start=start, end=start + h * HOUR + m * MIN, goalMinutes=goal * 60))
    return json.dumps(rows)


def demo_weights(now):
    kgs = [84.2, 83.9, 84.0, 83.4, 83.1, 83.3, 82.6, 82.4, 82.0, 81.7, 81.9, 81.3]
    rows = [dict(id=f"w{i}", time=now - (len(kgs) - 1 - i) * 6 * DAY - 2 * HOUR, kg=kg) for i, kg in enumerate(kgs)]
    return json.dumps(rows)


def push_file(local, remote_rel):
    adb("push", local, "/data/local/tmp/pft-seed")
    sh(f"run-as {PKG} sh -c 'mkdir -p $(dirname {remote_rel}) && cat /data/local/tmp/pft-seed > {remote_rel}'")
    sh("rm /data/local/tmp/pft-seed")


def seed(tmp):
    sh(f"am force-stop {PKG}")
    now = int(sh("date +%s").strip()) * 1000
    path = os.path.join(tmp, "fasts.json")
    with open(path, "w", encoding="utf-8") as f:
        f.write(demo_fasts(now))
    push_file(path, "files/fasts.json")
    weights = os.path.join(tmp, "weights.json")
    with open(weights, "w", encoding="utf-8") as f:
        f.write(demo_weights(now))
    push_file(weights, "files/weights.json")
    prefs = os.path.join(tmp, "prefs.xml")
    with open(prefs, "w", encoding="utf-8") as f:
        f.write('<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n'
                '    <int name="goal_minutes" value="960" />\n'
                '    <boolean name="notify_goal" value="true" />\n'
                '    <boolean name="show_ongoing" value="true" />\n</map>\n')
    push_file(prefs, "shared_prefs/settings.xml")
    app = os.path.join(tmp, "app.xml")
    with open(app, "w", encoding="utf-8") as f:
        f.write('<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n'
                '    <boolean name="asked_notifications" value="true" />\n</map>\n')
    push_file(app, "shared_prefs/app.xml")
    sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")


def focus():
    m = re.search(r"mCurrentFocus=Window\{\S+ \S+ (.*)\}", sh("dumpsys window | grep mCurrentFocus"))
    return m.group(1) if m else ""


def dismiss_system_dialog():
    if PKG in focus():
        return
    for t, b in ui_nodes():
        if t in ("Wait", "Close app"):
            sh(f"input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}")
            time.sleep(1)
            return


def ui_nodes():
    for _ in range(4):
        out = sh("uiautomator dump /sdcard/pft-ui.xml >/dev/null 2>&1; cat /sdcard/pft-ui.xml")
        if "<hierarchy" in out:
            return [(html.unescape(t), tuple(map(int, b)))
                    for t, *b in re.findall(r'text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', out) if t]
        time.sleep(1)
    sys.exit("uiautomator dump failed")


def tap_text(play, label):
    nodes = ui_nodes()
    exact = [b for t, b in nodes if t == label]
    loose = [b for t, b in nodes if label in t]
    for b in exact[:1] or loose[:1]:
        sh(f"input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}")
        return
    for n in nodes:
        print("   ", n)
    sys.exit(f"{play}: '{label}' not on screen")


def screencap(out):
    with open(out, "wb") as f:
        f.write(adb("exec-out", "screencap", "-p", binary=True))


def demo_status_bar():
    sh("settings put global sysui_demo_allowed 1")
    for c in ["enter", "clock -e hhmm 0941", "battery -e level 100 -e plugged false",
              "network -e wifi show -e level 4 -e mobile show -e datatype none -e level 4",
              "notifications -e visible false"]:
        cmd, *rest = c.split()
        sh(f"am broadcast -a com.android.systemui.demo -e command {cmd} {' '.join(rest)}")


def open_app(play, lang):
    label = text(lang, "tab_history")
    for _ in range(3):
        adb("shell", "am", "start", "-W", "-n", ACTIVITY)
        for _ in range(20):
            time.sleep(1)
            dismiss_system_dialog()
            if "MainActivity" in focus() and any(label in t for t, _ in ui_nodes()):
                time.sleep(1)
                return
        print(f"{play}: app not in front ({focus()}), launching again", flush=True)
    print(sh("logcat -d -b crash | tail -n 60"), flush=True)
    print(sh("logcat -d | grep -E 'AndroidRuntime|ActivityTaskManager|plainfastingtimer|FATAL' | tail -n 120"), flush=True)
    print(adb("shell", "am", "start", "-W", "-n", ACTIVITY), flush=True)
    sys.exit(f"{play}: app did not open ({focus()})")


def capture(play, tmp):
    locale, h24, lang = LANGS[play]
    out_dir = os.path.join(ROOT, "store", "android", "raw" if play == "en-US" else f"raw-{play}")
    os.makedirs(out_dir, exist_ok=True)
    print(f"== {play}")

    seed(tmp)
    sh(f"cmd locale set-app-locales {PKG} --locales {locale}")
    sh(f"settings put system time_12_24 {24 if h24 else 12}")
    sh("cmd uimode night no")
    open_app(play, lang)
    screencap(os.path.join(out_dir, "raw-timer.png"))

    tap_text(play, text(lang, "goal"))
    time.sleep(1.5)
    screencap(os.path.join(out_dir, "raw-plan.png"))
    sh("input keyevent 4")
    time.sleep(1)

    tap_text(play, text(lang, "tab_history"))
    time.sleep(1.5)
    screencap(os.path.join(out_dir, "raw-history.png"))

    if play == "en-US":
        tap_text(play, text(lang, "tab_weight"))
        time.sleep(1.5)
        if any(t == text(lang, "no_weights") for t, _ in ui_nodes()):
            sys.exit(f"{play}: the seeded weights did not load")
        screencap(os.path.join(out_dir, "raw-weight.png"))

    sh(f"am force-stop {PKG}")
    sh("cmd uimode night yes")
    time.sleep(1)
    open_app(play, lang)
    screencap(os.path.join(out_dir, "raw-timer-dark.png"))
    sh(f"am force-stop {PKG}")
    sh("cmd uimode night no")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--lang", action="append")
    args = ap.parse_args()
    if PKG not in adb("shell", "pm", "list", "packages", PKG):
        sys.exit(f"Install the debug build first ({PKG}).")
    old_24 = sh("settings get system time_12_24").strip()
    demo_status_bar()
    try:
        with tempfile.TemporaryDirectory() as tmp:
            for play in args.lang or LANGS:
                capture(play, tmp)
    finally:
        sh(f"am force-stop {PKG}")
        sh(f"cmd locale set-app-locales {PKG} --locales ''")
        sh(f"settings put system time_12_24 {old_24 if old_24 in ('12', '24') else 12}")
        sh("am broadcast -a com.android.systemui.demo -e command exit")


if __name__ == "__main__":
    main()
