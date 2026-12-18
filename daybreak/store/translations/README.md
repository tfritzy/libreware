# Store listing translations

One file per Play Console language code. Format:

- Line 1: app name: "Daybreak" plus the term people search for in that language (≤30 characters)
- Line 2: short description (≤80 characters)
- Line 3: blank
- Rest: full description (≤4000 characters)

These mirror the English Google Play listing in `../listing.md`. If you change the English, update
these too.

Check lengths: `python ../../tools/check_translations.py`
