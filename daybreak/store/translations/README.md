# Store listing translations

One file per Play Console language code. Format:

- Line 1: app name (kept as "Daybreak: Fasting Timer" everywhere, to match the brand)
- Line 2: short description (≤80 characters)
- Line 3: blank
- Rest: full description (≤4000 characters)

These mirror the English Google Play listing in `../listing.md`. If you change the English, update
these too.

Check lengths: `python ../../tools/check_translations.py`
