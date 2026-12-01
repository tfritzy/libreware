# Store listing translations

One file per Play Console language code. Format:

- Line 1: app name (kept as "Simple Repeat Alarm" everywhere, to match the brand)
- Line 2: short description (≤80 characters)
- Line 3: blank
- Rest: full description (≤4000 characters)

These mirror the English listing in `../listing.md`. If you change the English, update these too.
The example alarm summary in each full description must match what the app shows in that language.

Check lengths: `python ../../tools/check_translations.py`
