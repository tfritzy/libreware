"""Captures the raw app screens for the store graphics, in every store language.

Needs a phone or emulator (Android 13+) on adb and the debug build installed:
    cd android && ./gradlew installDebug
    python tools/capture_android.py [--lang ja-JP ...]

The debug build (package com.libreware.simplerepeatalarm.debug) installs next to the Play
build, so real alarms are never touched. It seeds demo alarms, so uninstall it afterwards
or it will ring them:  adb uninstall com.libreware.simplerepeatalarm.debug

Writes store/android/raw[-<lang>]/raw-{list,edit,ring}.png plus crops.json, which holds the
on-screen boxes of the editor pieces that screenshot 2 enlarges.
"""
import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PKG = "com.libreware.simplerepeatalarm.debug"
ADB = shutil.which("adb") or os.path.expandvars(r"C:\Android\Sdk\platform-tools\adb.exe")

# Play listing code -> (device locale, 24-hour clock, demo alarm labels)
LANGS = {
    "en-US": ("en-US", False, ["Wake up", "Stand up & stretch", "Take medication", "Check the oven", "Wind down"]),
    "es-419": ("es-419", True, ["Despertar", "Levántate y estírate", "Tomar medicamento", "Revisar el horno", "Relajarse"]),
    "pt-BR": ("pt-BR", True, ["Acordar", "Levantar e alongar", "Tomar remédio", "Olhar o forno", "Desacelerar"]),
    "de-DE": ("de-DE", True, ["Wach werden", "Aufstehen & dehnen", "Medikament nehmen", "Ofen prüfen", "Runterkommen"]),
    "fr-FR": ("fr-FR", True, ["Réveil", "Se lever et s'étirer", "Prendre le médicament", "Vérifier le four", "Se détendre"]),
    "ja-JP": ("ja-JP", True, ["起床", "立って伸び", "薬を飲む", "オーブンを確認", "リラックス"]),
    "hi-IN": ("hi-IN", False, ["जागना", "उठें और स्ट्रेच करें", "दवा लें", "ओवन देखें", "आराम करें"]),
    "id": ("id-ID", True, ["Bangun", "Berdiri & peregangan", "Minum obat", "Cek oven", "Bersantai"]),
    "ru-RU": ("ru-RU", True, ["Подъём", "Встать и размяться", "Принять лекарство", "Проверить духовку", "Отдых"]),
    "uk": ("uk-UA", True, ["Підйом", "Встати й розімнутися", "Прийняти ліки", "Перевірити духовку", "Відпочинок"]),
    "pl-PL": ("pl-PL", True, ["Pobudka", "Wstań i się rozciągnij", "Weź lek", "Sprawdź piekarnik", "Wyciszenie"]),
    "it-IT": ("it-IT", True, ["Sveglia", "Alzati e sgranchisciti", "Prendere la medicina", "Controllare il forno", "Rilassarsi"]),
    "nl-NL": ("nl-NL", True, ["Wakker worden", "Opstaan en rekken", "Medicijn innemen", "Oven checken", "Tot rust komen"]),
    "tr-TR": ("tr-TR", True, ["Uyan", "Kalk ve esne", "İlacını al", "Fırını kontrol et", "Dinlen"]),
    "vi": ("vi-VN", True, ["Thức dậy", "Đứng dậy vươn vai", "Uống thuốc", "Kiểm tra lò nướng", "Thư giãn"]),
    "th": ("th-TH", True, ["ตื่นนอน", "ลุกขึ้นยืดเส้น", "กินยา", "ดูเตาอบ", "ผ่อนคลาย"]),
    "ms": ("ms-MY", True, ["Bangun tidur", "Berdiri & regangan", "Makan ubat", "Periksa ketuhar", "Berehat"]),
    "ko-KR": ("ko-KR", False, ["기상", "일어나서 스트레칭", "약 먹기", "오븐 확인", "휴식"]),
    "zh-CN": ("zh-CN", True, ["起床", "起身拉伸", "吃药", "看看烤箱", "放松"]),
    "zh-TW": ("zh-TW", False, ["起床", "起身伸展", "吃藥", "看一下烤箱", "放鬆"]),
    "ar": ("ar-EG", False, ["الاستيقاظ", "قف وتمدّد", "تناول الدواء", "تفقّد الفرن", "استرخِ"]),
    "ur": ("ur-PK", False, ["جاگنا", "اٹھیں اور اسٹریچ کریں", "دوا لیں", "اوون چیک کریں", "آرام"]),
    "bn-BD": ("bn-BD", False, ["ঘুম থেকে ওঠা", "উঠে স্ট্রেচ করুন", "ওষুধ খান", "ওভেন দেখুন", "বিশ্রাম"]),
}


def adb(*args, binary=False, check=False):
    r = subprocess.run([ADB, *args], capture_output=True, check=check)
    return r.stdout if binary else r.stdout.decode("utf-8", "replace")


def sh(cmd):
    return adb("shell", cmd)


def demo_alarms(labels):
    rows = [
        dict(id="d1", hour=6, minute=30, days=[1, 2, 3, 4, 5], snoozeMinutes=10, ringSeconds=60),
        dict(id="d2", hour=9, minute=0, days=[1, 2, 3, 4, 5], intervalEnabled=True, intervalMinutes=45,
             endHour=17, endMinute=0, snoozeMinutes=5, ringSeconds=15),
        dict(id="d3", hour=13, minute=0, days=[1, 2, 3, 4, 5, 6, 7], snoozeMinutes=10, ringSeconds=60),
        dict(id="d4", hour=15, minute=0, days=[], intervalEnabled=True, intervalMinutes=20, endHour=16,
             endMinute=0, snoozeMinutes=0, ringSeconds=30),
        dict(id="d5", hour=22, minute=30, days=[1, 2, 3, 4, 5, 6, 7], snoozeMinutes=10, ringSeconds=60, enabled=False),
    ]
    for i, (row, label) in enumerate(zip(rows, labels)):
        row.setdefault("enabled", True)
        row.update(label=label, vibrate=True, createdAt=i + 1)
    return json.dumps(rows, ensure_ascii=False)


def seed(labels, tmp):
    adb("shell", "am", "force-stop", PKG)
    path = os.path.join(tmp, "alarms.json")
    with open(path, "w", encoding="utf-8") as f:
        f.write(demo_alarms(labels))
    adb("push", path, "/data/local/tmp/sra-demo.json")
    sh(f"run-as {PKG} sh -c 'mkdir -p /data/user_de/0/{PKG}/files && "
       f"cat /data/local/tmp/sra-demo.json > /data/user_de/0/{PKG}/files/alarms.json'")
    sh("rm /data/local/tmp/sra-demo.json")
    # Skip the first-run setup screen.
    sh(f"run-as {PKG} sh -c 'mkdir -p shared_prefs && echo \"<map><boolean name=\\\"onboarded\\\" value=\\\"true\\\" /></map>\" > shared_prefs/app.xml'")


def focus():
    m = re.search(r"mCurrentFocus=.*?(\S+)\}", sh("dumpsys window | grep mCurrentFocus"))
    return m.group(1) if m else ""


def ui_nodes():
    for _ in range(4):
        out = sh("uiautomator dump /sdcard/sra-ui.xml >/dev/null 2>&1; cat /sdcard/sra-ui.xml")
        if "<hierarchy" in out:
            return [(html_unescape(t), tuple(map(int, b)))
                    for t, *b in re.findall(r'text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', out) if t]
        time.sleep(1)
    sys.exit("uiautomator dump failed")


def html_unescape(s):
    import html
    return html.unescape(s)


def find(nodes, text, contains=False):
    for t, b in nodes:
        if t == text or (contains and text in t):
            return b
    return None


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


def capture(play, tmp):
    locale, h24, labels = LANGS[play]
    out_dir = os.path.join(ROOT, "store", "android", "raw" if play == "en-US" else f"raw-{play}")
    os.makedirs(out_dir, exist_ok=True)
    print(f"== {play}")

    seed(labels, tmp)
    sh(f"cmd locale set-app-locales {PKG} --locales {locale}")
    sh(f"settings put system time_12_24 {24 if h24 else 12}")
    sh("cmd uimode night no")
    adb("shell", "am", "start", "-n", f"{PKG}/io.libreware.simplerepeatalarm.MainActivity")
    time.sleep(3.5)
    if "MainActivity" not in focus():
        sys.exit(f"{play}: list did not open ({focus()})")
    screencap(os.path.join(out_dir, "raw-list.png"))

    # Editor for the interval alarm.
    nodes = ui_nodes()
    b = find(nodes, labels[1])
    if not b:
        sys.exit(f"{play}: alarm '{labels[1]}' not on screen")
    sh(f"input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}")
    time.sleep(2)
    screencap(os.path.join(out_dir, "raw-edit.png"))
    nodes = ui_nodes()
    try:
        crops = edit_crops(nodes)
    except StopIteration:
        for n in sorted(nodes, key=lambda n: n[1][1]):
            print("   ", n)
        sys.exit(f"{play}: couldn't find the editor parts to crop")
    with open(os.path.join(out_dir, "crops.json"), "w", encoding="utf-8") as f:
        json.dump(crops, f, indent=1)
    sh("input keyevent 4")
    time.sleep(1.5)

    # Ring screen, with the alarm muted.
    vol = re.search(r"\d+", sh("cmd media_session volume --stream 4 --get") or "")
    sh("cmd media_session volume --stream 4 --set 0")
    sh(f"am broadcast -n {PKG}/io.libreware.simplerepeatalarm.DemoRingReceiver --es id d2")
    for _ in range(10):
        time.sleep(1)
        if "RingActivity" in focus():
            break
    else:
        sys.exit(f"{play}: ring screen did not open ({focus()})")
    time.sleep(1.5)
    screencap(os.path.join(out_dir, "raw-ring.png"))
    # Dismiss: the full-width bottom button.
    w, h = map(int, re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1])
    sh(f"input tap {w // 2} {h - 190}")
    time.sleep(1.5)
    if "RingActivity" in focus():
        sh(f"am force-stop {PKG}")
    sh(f"cmd media_session volume --stream 4 --set {vol.group(0) if vol else 5}")


def edit_crops(nodes):
    """Screen boxes (x, y, w, h) of the editor parts that screenshot 2 enlarges."""
    s = {}
    xs = sorted(b[3] for t, b in nodes)
    by_y = sorted(nodes, key=lambda n: n[1][1])

    # The plain-language summary sits right under the big time.
    big = [n for n in by_y if re.fullmatch(r"\d{1,2}:\d\d", n[0])]
    summary = next(n for n in by_y if big and n[1][1] > big[0][1][3] and len(n[0]) > 12)
    l, t, r, btm = summary[1]
    s["summary"] = [36, t - 24, 1008, btm - t + 30]

    # Days: section label down to the line under the day toggles.
    # (skipping the "Next in 1 h 18 min" line, the only short line with digits)
    days_label = next(n for n in by_y if n[1][1] > btm and len(n[0]) < 20 and not re.search(r"\d", n[0]))
    after = [n for n in by_y if n[1][1] > days_label[1][3]]
    short = [n for n in after if len(n[0]) <= 3]
    toggles = [n for n in short if abs(n[1][1] - short[0][1][1]) < 20]  # one row of day buttons
    days_line = next(n for n in after if toggles and n[1][1] > toggles[-1][1][3])
    s["days"] = [36, days_label[1][1] - 26, 1008, days_line[1][3] - days_label[1][1] + 40]

    # Interval group: "Ring every" row down to the "N rings" line.
    rest = [n for n in by_y if n[1][1] > days_line[1][3]]
    rings_line = next(n for n in rest if re.search(r"\d", n[0]) and len(n[0]) > 12)
    top = rest[0][1][1]
    s["interval"] = [42, top - 50, 996, rings_line[1][3] - top + 98]
    return s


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
