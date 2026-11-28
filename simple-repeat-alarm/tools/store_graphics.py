"""Builds the store listing graphics from real app screenshots.

Each frame is an HTML page rendered to PNG with headless Edge/Chrome at the exact store size.
Layout units scale with the canvas width, so the same frames render for Google Play
(1080x1920) and the App Store (1320x2868).

Usage:
    python tools/store_graphics.py                # Google Play set + feature graphic
    python tools/store_graphics.py --ios DIR      # App Store set, using iOS screenshots in DIR
                                                  # (list.png, edit.png, ring.png, list-dark.png)
"""
import argparse
import base64
import os
import shutil
import subprocess
import sys
import tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ICON = os.path.join(ROOT, "store", "android", "icon-512.png")

# Android captures get a clean drawn status bar; iOS captures (Simulator with
# `xcrun simctl status_bar booted override --time 9:41`) keep their own.
DRAW_STATUS_BAR = True

ACCENT = "#E4572E"
INK = "#1B1B1A"
PAPER = "#FAFAF8"
NIGHT = "#0F0F10"

BROWSERS = [
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    "google-chrome", "chromium", "msedge",
]


def data_uri(path):
    with open(path, "rb") as f:
        return "data:image/png;base64," + base64.b64encode(f.read()).decode()


# --------------------------------------------------------------------------------------------
# Building blocks. 1u = 1/1080 of the canvas width.

BASE_CSS = f"""
@import url('https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=block');
* {{ box-sizing: border-box; margin: 0; padding: 0; }}
html, body {{ width: 100vw; height: 100vh; overflow: hidden; }}
body {{
  --u: calc(100vw / 1080);
  font-family: 'Inter', 'Segoe UI Variable Display', 'Segoe UI', system-ui, sans-serif;
  -webkit-font-smoothing: antialiased;
  position: relative;
}}
.kicker {{ font-size: calc(30 * var(--u)); font-weight: 700; letter-spacing: .14em; text-transform: uppercase; opacity: .75; }}
h1 {{ font-size: calc(96 * var(--u)); line-height: 1.02; font-weight: 800; letter-spacing: -.035em; }}
.sub {{ font-size: calc(42 * var(--u)); line-height: 1.3; font-weight: 500; letter-spacing: -.01em; }}
.copy {{ position: absolute; left: calc(80 * var(--u)); right: calc(80 * var(--u)); top: calc(130 * var(--u)); }}
.copy > * + * {{ margin-top: calc(32 * var(--u)); }}
.phone {{
  position: absolute; left: 50%; transform: translateX(-50%);
  background: #0c0c0c; border-radius: calc(var(--pw) * 0.13);
  padding: calc(var(--pw) * 0.028);
  width: var(--pw);
  box-shadow: 0 calc(40 * var(--u)) calc(120 * var(--u)) rgba(0,0,0,.28);
}}
.screen {{ position: relative; overflow: hidden; border-radius: calc(var(--pw) * 0.105); }}
.screen img {{ width: 100%; display: block; }}
.center {{ position: absolute; left: calc(80 * var(--u)); right: calc(80 * var(--u)); top: 0; bottom: calc(200 * var(--u));
  display: flex; flex-direction: column; justify-content: center; }}
.center > * + * {{ margin-top: calc(32 * var(--u)); }}
.brand {{ position: absolute; left: calc(80 * var(--u)); right: calc(80 * var(--u)); bottom: calc(110 * var(--u));
  display: flex; align-items: center; gap: calc(24 * var(--u)); font-size: calc(34 * var(--u)); font-weight: 600; }}
.brand img {{ width: calc(76 * var(--u)); border-radius: calc(18 * var(--u)); }}
.brand .muted {{ font-weight: 500; opacity: .6; margin-left: auto; }}
.status {{
  position: absolute; left: 0; right: 0; top: 0; height: 5%;
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 7% 0 9%; font-weight: 600; font-size: calc(var(--pw) * 0.042);
}}
.status svg {{ height: 38%; margin-left: 4%; }}
.status .icons {{ display: flex; align-items: center; height: 100%; justify-content: flex-end; width: 40%; }}
"""

def status_bar(dark):
    c = "#EDEDED" if dark else INK
    bg = NIGHT if dark else PAPER
    return f"""<div class="status" style="background:{bg};color:{c}">
      <span>9:41</span>
      <span class="icons">
        <svg viewBox="0 0 24 18"><path fill="{c}" d="M12 3C7.5 3 3.4 4.7.3 7.6L12 18 23.7 7.6C20.6 4.7 16.5 3 12 3z"/></svg>
        <svg viewBox="0 0 24 18"><path fill="{c}" d="M2 16h3v2H2zm5-4h3v6H7zm5-4h3v10h-3zm5-5h3v15h-3z"/></svg>
        <svg viewBox="0 0 30 16"><rect x="1" y="1" width="25" height="14" rx="3.5" fill="none" stroke="{c}" stroke-width="1.6"/><rect x="3.5" y="3.5" width="20" height="9" rx="1.8" fill="{c}"/><rect x="27.5" y="5" width="2" height="6" rx="1" fill="{c}"/></svg>
      </span></div>"""


def phone(shot, width_u, top_u, dark=False, left="50%", bezel="#0c0c0c"):
    """A phone showing `shot` (a full-screen capture; its own status bar is covered)."""
    edge = "box-shadow: 0 0 0 calc(3 * var(--u)) #3a3a3d, 0 calc(40 * var(--u)) calc(120 * var(--u)) rgba(0,0,0,.5);" if bezel != "#0c0c0c" else ""
    return f"""<div class="phone" style="--pw: calc({width_u} * var(--u)); top: calc({top_u} * var(--u)); left: {left}; background: {bezel}; {edge}">
      <div class="screen"><img src="{data_uri(shot)}">{status_bar(dark) if DRAW_STATUS_BAR else ""}</div></div>"""


def page(body_style, inner):
    return f"<!doctype html><html><head><meta charset='utf-8'><style>{BASE_CSS}</style></head><body style='{body_style}'>{inner}</body></html>"


# --------------------------------------------------------------------------------------------
# The frames.

def brand(free_line="Free · Open source"):
    return f"""<div class="brand"><img src="{data_uri(ICON)}"><span>Simple Repeat Alarm</span><span class="muted">{free_line}</span></div>"""


def frames(shots):
    xmark = (f"<svg viewBox='0 0 24 24' style='width:calc(56*var(--u));height:calc(56*var(--u));flex:none'>"
             f"<circle cx='12' cy='12' r='12' fill='{ACCENT}'/>"
             "<path d='M8 8l8 8M16 8l-8 8' stroke='#fff' stroke-width='2.4' stroke-linecap='round'/></svg>")
    nope = ["Ads", "Subscriptions or “Pro” upgrades", "Sign-ups or accounts",
            "Trackers or analytics", "Internet access, at all"]
    nope_rows = "".join(
        f"<div style='display:flex;align-items:center;gap:calc(34*var(--u));font-size:calc(50*var(--u));"
        f"font-weight:600;letter-spacing:-.015em;padding:calc(30*var(--u)) 0;"
        f"border-bottom:calc(2*var(--u)) solid #E6E4DF'>{xmark}<span>No {n[0].lower() + n[1:]}</span></div>"
        for n in nope)

    return [
        ("01-no-catch", page(f"background:{ACCENT};color:#fff", f"""
            <div class="copy">
              <div class="kicker">Simple Repeat Alarm</div>
              <h1>The alarm clock with no&nbsp;catch.</h1>
              <div class="sub" style="opacity:.92">No ads. No subscription. No tracking.<br>Not now, not ever.</div>
            </div>
            {phone(shots['list'], 780, 640)}""")),

        ("02-ring-every", page(f"background:{PAPER};color:{INK}", f"""
            <div class="copy">
              <h1>Ring every 45&nbsp;minutes. <span style="color:{ACCENT}">Or every&nbsp;5.</span></h1>
              <div class="sub" style="color:#5F5E5A">Pick a start, an end and an interval. It tells you exactly what it will do.</div>
            </div>
            {phone(shots['edit'], 780, 680)}""")),

        ("03-no-strings", page(f"background:{PAPER};color:{INK}", f"""
            <div class="center">
              <div class="kicker" style="color:{ACCENT};opacity:1">What you won't find here</div>
              <h1 style="font-size:calc(120*var(--u))">No strings attached.</h1>
              <div style="margin-top:calc(70*var(--u))">{nope_rows}</div>
              <div class="sub" style="margin-top:calc(70*var(--u));color:#5F5E5A">Every feature is included, for everyone. There is nothing to unlock.</div>
            </div>
            {brand()}""")),

        ("04-rings", page(f"background:{NIGHT};color:#fff", f"""
            <div class="copy">
              <h1>Rings, even when your phone is&nbsp;asleep.</h1>
              <div class="sub" style="color:#B5B5B8">Wakes the lock screen. Snooze or dismiss with one&nbsp;tap.</div>
            </div>
            {phone(shots['ring'], 560, 640, bezel='#2a2a2d')}""")),

        ("05-stays-on-phone", page(f"background:#1A1A1C;color:#fff", f"""
            <div class="copy">
              <h1>Your alarms never leave your&nbsp;phone.</h1>
              <div class="sub" style="color:#B5B5B8">There's no server and no account. The app can't even connect to the internet.</div>
            </div>
            {phone(shots['list-dark'], 780, 680, dark=True, bezel='#2a2a2d')}""")),

        ("06-should-be-free", page(f"background:{PAPER};color:{INK}", f"""
            <div class="center">
              <img src="{data_uri(ICON)}" style="width:calc(200*var(--u));border-radius:calc(46*var(--u));display:block">
              <h1 style="font-size:calc(116*var(--u));margin-top:calc(90*var(--u))">Simple software should be&nbsp;<span style="color:{ACCENT}">free.</span></h1>
              <div class="sub" style="color:#5F5E5A;margin-top:calc(56*var(--u))">An alarm clock is a solved problem. Nobody should be charging you rent for one.</div>
              <div class="sub" style="color:#5F5E5A">Simple Repeat Alarm is open source and free for good. Read every line of it:</div>
              <div class="sub" style="font-weight:700;color:{INK}">github.com/tfritzy/libreware</div>
            </div>
            {brand("GPL-3.0")}""")),
    ]


def feature_graphic(shots):
    return page(f"background:{ACCENT};color:#fff;--u:calc(100vw/1024)", f"""
      <div style="position:absolute;left:calc(64*var(--u));top:calc(70*var(--u));width:calc(560*var(--u))">
        <div style="display:flex;align-items:center;gap:calc(20*var(--u))">
          <img src="{data_uri(ICON)}" style="width:calc(64*var(--u));border-radius:calc(15*var(--u));box-shadow:0 0 0 calc(2*var(--u)) rgba(255,255,255,.35)">
          <span style="font-size:calc(28*var(--u));font-weight:700;letter-spacing:-.01em">Simple Repeat Alarm</span>
        </div>
        <div style="font-size:calc(66*var(--u));line-height:1.02;font-weight:800;letter-spacing:-.035em;margin-top:calc(40*var(--u))">The alarm clock with no&nbsp;catch.</div>
        <div style="font-size:calc(25*var(--u));font-weight:600;margin-top:calc(26*var(--u));opacity:.92">No ads · No subscriptions · No tracking</div>
      </div>
      {phone(shots['list'], 330, 64, left="83%")}""")


# --------------------------------------------------------------------------------------------

def find_browser():
    for b in BROWSERS:
        if os.path.isfile(b) or shutil.which(b):
            return b
    sys.exit("Need Edge or Chrome to render the graphics.")


def render(browser, html, out, w, h, tmp):
    src = os.path.join(tmp, os.path.basename(out) + ".html")
    with open(src, "w", encoding="utf-8") as f:
        f.write(html)
    subprocess.run([
        browser, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
        f"--window-size={w},{h}", "--virtual-time-budget=6000", f"--screenshot={out}",
        "file:///" + src.replace("\\", "/"),
    ], check=True, capture_output=True)
    print("wrote", os.path.relpath(out, ROOT))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--ios", help="directory with iOS screenshots (list.png, edit.png, ring.png, list-dark.png)")
    args = ap.parse_args()
    browser = find_browser()

    with tempfile.TemporaryDirectory() as tmp:
        if args.ios:
            global DRAW_STATUS_BAR
            DRAW_STATUS_BAR = False
            shots = {k: os.path.join(args.ios, f"{k}.png") for k in ["list", "edit", "ring", "list-dark"]}
            out_dir = os.path.join(ROOT, "store", "ios", "screenshots-6.9in")
            size = (1320, 2868)
        else:
            raw = os.path.join(ROOT, "store", "android", "raw")
            shots = {k: os.path.join(raw, f"raw-{k}.png") for k in ["list", "edit", "ring", "list-dark"]}
            out_dir = os.path.join(ROOT, "store", "android", "screenshots")
            size = (1080, 1920)
        os.makedirs(out_dir, exist_ok=True)
        for name, html in frames(shots):
            render(browser, html, os.path.join(out_dir, name + ".png"), *size, tmp)
        if not args.ios:
            render(browser, feature_graphic(shots),
                   os.path.join(ROOT, "store", "android", "feature-graphic-1024x500.png"), 1024, 500, tmp)


if __name__ == "__main__":
    main()
