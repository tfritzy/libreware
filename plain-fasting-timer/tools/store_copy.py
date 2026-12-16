"""Text on the store screenshots and feature graphic, per Play Console language.

English is here. Every other language is STORE_COPY in its file in tools/i18n_langs/.
Keep these in step with store/translations/*.txt. HTML is allowed (<br>, &nbsp;).
"""
import importlib.util
import pathlib

COPY = {
    "en-US": dict(
        no_ads="No ads.<br>No Pro version.<br>No subscription.",
        list_sub="An intermittent fasting timer with every plan included.",
        plan_h1="16:8, 20:4, 36&nbsp;hours.<br>All free.",
        plan_sub="Pick a plan, or set any length from 1 to 120 hours.",
        history_h1="Your history, unlocked.",
        history_sub="Every fast, your average, your longest fast and goals met.",
        kicker_all="All included",
        unlock_h1="Nothing to unlock.",
        included=["Every plan, 12:12 to 72 hours", "Any goal from 1 to 120 hours", "A notification at your goal",
                  "Full history and stats", "Add, edit and delete past fasts", "CSV export and import"],
        unlock_sub="Every feature works for everyone, from the first launch.",
        oss=("Free and ", "open&nbsp;source."),
        oss_sub="Made by Libreware: small, useful apps with no ads and no in-app purchases.",
        see_repo="See the repository:",
        brand_free="Free · Open source",
        fg_sub="An intermittent fasting timer with every plan included",
    ),
}


def _load():
    for f in sorted((pathlib.Path(__file__).resolve().parent / "i18n_langs").glob("*.py")):
        spec = importlib.util.spec_from_file_location(f"copy_{f.stem}", f)
        m = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(m)
        COPY[m.PLAY] = m.STORE_COPY


_load()
