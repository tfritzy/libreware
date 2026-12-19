"""Captures the raw app screens for the store graphics, in every store language.

Needs a phone or emulator (Android 13+) on adb and the debug build installed:
    cd android && ./gradlew installDebug
    python tools/capture_android.py [--lang ja-JP ...]

The debug build (package com.libreware.daybreak.debug) installs next to the Play
build, so real fasts are never touched. It seeds a demo history and a running fast.

Writes store/android/raw[-<lang>]/raw-{timer,plan,history,weight,settings,timer-dark}.png.
It opens the app once per language and taps through every screen, which takes a few seconds each.
--shard 2/4 captures every fourth language, so several emulators can share the work.
"""
import argparse
import html
import json
import os
import re
import struct
import shutil
import subprocess
import sys
import tempfile
import time

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PKG = "com.libreware.daybreak.debug"
ACTIVITY = f"{PKG}/io.libreware.daybreak.MainActivity"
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


SETTINGS_XML = """<?xml version="1.0" encoding="utf-8" standalone="yes" ?>
<map>
    <int name="goal_minutes" value="960" />
    <boolean name="notify_goal" value="true" />
    <boolean name="show_ongoing" value="true" />
    <boolean name="reminder_on" value="true" />
    <int name="reminder_minute" value="1140" />
    <int name="reminder_days" value="127" />
</map>
"""

APP_XML = """<?xml version="1.0" encoding="utf-8" standalone="yes" ?>
<map>
    <boolean name="asked_notifications" value="true" />
</map>
"""


def seed(tmp):
    sh(f"am force-stop {PKG}")
    now = int(sh("date +%s").strip()) * 1000
    files = {"fasts.json": demo_fasts(now), "weights.json": demo_weights(now), "settings.xml": SETTINGS_XML, "app.xml": APP_XML}
    src = os.path.join(tmp, "pft-seed")
    os.makedirs(src, exist_ok=True)
    for name, body in files.items():
        with open(os.path.join(src, name), "w", encoding="utf-8") as f:
            f.write(body)
    adb("push", src, "/data/local/tmp/")
    sh(f"run-as {PKG} sh -c 'mkdir -p files shared_prefs"
       " && cat /data/local/tmp/pft-seed/fasts.json > files/fasts.json"
       " && cat /data/local/tmp/pft-seed/weights.json > files/weights.json"
       " && cat /data/local/tmp/pft-seed/settings.xml > shared_prefs/settings.xml"
       " && cat /data/local/tmp/pft-seed/app.xml > shared_prefs/app.xml'")
    sh(f"rm -r /data/local/tmp/pft-seed; pm grant {PKG} android.permission.POST_NOTIFICATIONS")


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
            nodes = []
            for attrs in re.findall(r"<node ([^>]*)>", out):
                a = dict(re.findall(r'([\w-]+)="([^"]*)"', attrs))
                label = html.unescape(a.get("text") or a.get("content-desc") or "")
                bounds = re.findall(r"\d+", a.get("bounds", ""))
                if label and len(bounds) == 4:
                    nodes.append((label, tuple(map(int, bounds))))
            return nodes
        time.sleep(0.5)
    sys.exit("uiautomator dump failed")


def find(play, nodes, label):
    exact = [b for t, b in nodes if t == label]
    loose = [b for t, b in nodes if label in t]
    for b in exact[:1] or loose[:1]:
        return b
    for n in nodes:
        print("   ", n)
    sys.exit(f"{play}: '{label}' not on screen")


def tap(b, settle=0.8):
    sh(f"input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}")
    time.sleep(settle)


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


def is_dark():
    raw = adb("exec-out", "screencap", binary=True)
    if len(raw) < 16:
        return False
    w, h = struct.unpack_from("<II", raw)
    header = len(raw) - w * h * 4
    if not 0 <= header <= 32:
        return False
    total = n = 0
    for y in range(h // 4, h * 3 // 4, h // 20):
        for x in range(0, w, w // 10):
            i = header + (y * w + x) * 4
            total += raw[i] + raw[i + 1] + raw[i + 2]
            n += 3
    return total / n < 90


def open_app(play, lang):
    label = text(lang, "tab_history")
    for _ in range(3):
        adb("shell", "am", "start", "-W", "-n", ACTIVITY)
        for _ in range(15):
            dismiss_system_dialog()
            if "MainActivity" in focus():
                nodes = ui_nodes()
                if any(label in t for t, _ in nodes):
                    return nodes
            time.sleep(0.5)
        print(f"{play}: app not in front ({focus()}), launching again", flush=True)
    print(sh("logcat -d -b crash | tail -n 60"), flush=True)
    print(sh("logcat -d | grep -E 'AndroidRuntime|ActivityTaskManager|daybreak|FATAL' | tail -n 120"), flush=True)
    print(adb("shell", "am", "start", "-W", "-n", ACTIVITY), flush=True)
    sys.exit(f"{play}: app did not open ({focus()})")


def capture(play, tmp):
    locale, h24, lang = LANGS[play]
    out_dir = os.path.join(ROOT, "store", "android", "raw" if play == "en-US" else f"raw-{play}")
    os.makedirs(out_dir, exist_ok=True)
    started = time.time()

    seed(tmp)
    sh(f"cmd locale set-app-locales {PKG} --locales {locale}")
    sh(f"settings put system time_12_24 {24 if h24 else 12}")
    sh("cmd uimode night no")
    nodes = open_app(play, lang)
    tabs = {k: find(play, nodes, text(lang, k)) for k in ("tab_timer", "tab_history", "tab_weight")}
    gear = find(play, nodes, text(lang, "settings"))
    time.sleep(0.5)
    screencap(os.path.join(out_dir, "raw-timer.png"))

    goal = find(play, nodes, text(lang, "goal"))
    for attempt in range(8):
        if attempt % 4 == 0:
            tap(goal)
        if any(t == text(lang, "plan_intro") for t, _ in ui_nodes()):
            break
        time.sleep(0.5)
    else:
        sys.exit(f"{play}: the plan dialog did not open")
    time.sleep(0.5)
    screencap(os.path.join(out_dir, "raw-plan.png"))
    sh("input keyevent 4")
    time.sleep(0.5)

    tap(tabs["tab_history"])
    screencap(os.path.join(out_dir, "raw-history.png"))

    tap(tabs["tab_weight"])
    if play == "en-US" and any(t == text(lang, "no_weights") for t, _ in ui_nodes()):
        sys.exit(f"{play}: the seeded weights did not load")
    screencap(os.path.join(out_dir, "raw-weight.png"))

    tap(gear)
    if play == "en-US" and not any(t == text(lang, "remind_time") for t, _ in ui_nodes()):
        sys.exit(f"{play}: the reminder settings are not showing")
    screencap(os.path.join(out_dir, "raw-settings.png"))
    sh("input keyevent 4")
    time.sleep(0.5)

    tap(tabs["tab_timer"], settle=0.3)
    sh("cmd uimode night yes")
    for _ in range(10):
        time.sleep(0.5)
        if is_dark():
            break
    else:
        sys.exit(f"{play}: the app did not switch to the dark theme")
    time.sleep(0.5)
    screencap(os.path.join(out_dir, "raw-timer-dark.png"))
    sh(f"am force-stop {PKG}")
    sh("cmd uimode night no")
    print(f"== {play} in {time.time() - started:.1f}s", flush=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--lang", action="append")
    ap.add_argument("--shard", default="1/1", help="i/n: capture every n-th language, starting at the i-th")
    args = ap.parse_args()
    i, n = map(int, args.shard.split("/"))
    langs = (args.lang or list(LANGS))[i - 1::n]
    if PKG not in adb("shell", "pm", "list", "packages", PKG):
        sys.exit(f"Install the debug build first ({PKG}).")
    old_24 = sh("settings get system time_12_24").strip()
    demo_status_bar()
    try:
        with tempfile.TemporaryDirectory() as tmp:
            for play in langs:
                capture(play, tmp)
    finally:
        sh(f"am force-stop {PKG}")
        sh(f"cmd locale set-app-locales {PKG} --locales ''")
        sh(f"settings put system time_12_24 {old_24 if old_24 in ('12', '24') else 12}")
        sh("am broadcast -a com.android.systemui.demo -e command exit")


if __name__ == "__main__":
    main()
