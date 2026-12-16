"""Checks store listing translations against Play Console length limits."""
import pathlib
import sys

DIR = pathlib.Path(__file__).resolve().parent.parent / "store" / "translations"
ok = True
for f in sorted(DIR.glob("*.txt")):
    lines = f.read_text(encoding="utf-8").split("\n")
    name, short, full = lines[0], lines[1], "\n".join(lines[3:]).strip()
    problems = []
    if len(name) > 30: problems.append(f"name {len(name)}>30")
    if len(short) > 80: problems.append(f"short {len(short)}>80")
    if len(full) > 4000: problems.append(f"full {len(full)}>4000")
    if lines[2] != "": problems.append("line 3 must be blank")
    ok &= not problems
    print(f"{f.stem:7} name {len(name):2}  short {len(short):2}  full {len(full):4}  {'; '.join(problems) or 'ok'}")
sys.exit(0 if ok else 1)
