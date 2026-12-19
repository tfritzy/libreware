"""Single source of truth for app strings and their translations.

Run `python tools/i18n.py` to regenerate:
  - android/app/src/main/res/values*/strings.xml
  - ios/Daybreak/Localizable.xcstrings

English lives here. Every other language is one file in tools/i18n_langs/ with the same keys.
Format placeholders use Android syntax (%1$s, %1$d). Plurals use CLDR categories.
To add a string: add it to STRINGS (or PLURALS) here and in every language file, then re-run.
"""
import importlib.util
import json
import pathlib
import re
from xml.sax.saxutils import escape

ROOT = pathlib.Path(__file__).resolve().parent.parent

APP_NAME = "Daybreak"

STRINGS = dict(
    tab_timer="Timer",
    tab_history="History",
    settings="Settings",
    back="Back",
    done="Done",
    fasting="Fasting",
    fasting_section="Fasting",
    not_fasting="Not fasting",
    since_last_fast="Since last fast",
    start_fast="Start fast",
    end_fast="End fast",
    started="Started",
    ended="Ended",
    goal="Goal",
    plan="Plan",
    default_plan="Default plan",
    custom="Custom",
    length="Length",
    plan_daily="%1$d h fasting, %2$d h eating",
    plan_extended="Extended fast",
    time_left="%1$s left",
    goal_reached="Goal reached",
    last_fast="Last fast",
    long_fast_note="Fasts longer than 24 hours aren't right for everyone. Check with your doctor first.",
    plan_intro="Weight loss comes mostly from eating less overall. Longer fasts can make that easier but are harder to keep up. Pick one you can stick with, and move up when it feels easy.",
    plan_group_daily="Daily plans",
    plan_group_long="Longer fasts",
    plan_custom_hint="Any length from 1 to 120 hours",
    level_easy="Easy",
    level_moderate="Moderate",
    level_hard="Hard",
    level_very_hard="Very hard",
    level_occasional="Now and then",
    plan_about_12="A gentle start. Mostly means no late-night snacks.",
    plan_about_14="A step up. Eat dinner earlier or breakfast a bit later.",
    plan_about_16="The most popular plan. Usually means skipping breakfast.",
    plan_about_18="For when 16:8 feels easy. Two meals close together.",
    plan_about_20="One big meal and a snack. Hunger is stronger.",
    plan_about_23="One meal a day (OMAD). It's hard to get enough nutrition.",
    plan_about_24="Dinner to dinner, once or twice a week, not every day.",
    plan_about_36="A whole day without food. Check with your doctor first.",
    plan_about_long="Rarely, and only with your doctor's OK.",
    fewer_hours="Fewer hours",
    more_hours="More hours",
    end_early_title="End your fast early?",
    end_early_body="You've fasted %1$s of your %2$s goal.",
    keep_fasting="Keep fasting",
    fast_saved="Fast saved: %1$s",
    undo="Undo",
    fast_deleted="Fast deleted",
    no_fasts="No fasts yet",
    no_fasts_body="Fasts you finish show up here, with your averages and longest fast.",
    add_past_fast="Add past fast",
    edit_fast="Edit fast",
    delete_fast="Delete fast",
    all_fasts="All fasts",
    stat_average="Average (last 7)",
    stat_longest="Longest",
    stat_goals_met="Goals met",
    goals_met_value="%1$d of %2$d",
    last_fasts="Last %1$d fasts",
    goal_met="Goal met",
    goal_of="Goal %1$s",
    time_range="%1$s – %2$s",
    err_end_before_start="The end has to be after the start.",
    err_future="That time hasn't happened yet.",
    err_overlap="This overlaps another fast.",
    err_too_long="A fast can't be longer than 7 days.",
    save="Save",
    cancel="Cancel",
    ok="OK",
    today="Today",
    yesterday="Yesterday",
    day_at_time="%1$s, %2$s",
    dur_minutes="%1$d min",
    dur_hours="%1$d h",
    dur_hours_minutes="%1$d h %2$d min",
    channel_goal="Goal reached",
    channel_goal_desc="Lets you know when you reach your fasting goal",
    channel_ongoing="Fast in progress",
    channel_ongoing_desc="Shows the timer while you fast",
    notif_goal_title="You reached your %1$s goal",
    notif_goal_body="End your fast whenever you're ready.",
    notif_fasting_title="Fasting · %1$s goal",
    notif_fasting_body="Goal at %1$s",
    notif_fasting_body_reached="Goal reached at %1$s",
    banner_notifications_off="Notifications are off, so you won't hear when you reach your goal.",
    turn_on="Turn on",
    notifications="Notifications",
    notify_goal="Notify me at my goal",
    show_ongoing="Show timer in notifications",
    show_ongoing_sub="A quiet notification while you fast",
    your_data="Your data",
    export_history="Export history",
    export_history_sub="Save your fasts as a CSV file",
    import_history="Import history",
    import_history_sub="Add fasts from a CSV file this app exported",
    exported="History exported",
    export_failed="Couldn't save the file",
    import_failed="That file isn't a fasting history from this app.",
    imported_with_skipped="%1$s %2$s",
    about="About",
    about_body="Daybreak is free and open source, with no ads, subscriptions, accounts or tracking. Your fasts stay on this device.",
    source_code="Source code",
    privacy_policy="Privacy policy",
    version="Version",
    tab_weight="Weight",
    stat_streak="Streak",
    note="Note",
    note_hint="How did it go?",
    add="Add",
    edit="Edit",
    delete="Delete",
    weight="Weight",
    log_weight="Log weight",
    edit_weight="Edit weight",
    weight_deleted="Entry deleted",
    no_weights="No weights yet",
    no_weights_body="Log your weight now and then to see how it changes over time.",
    weight_current="Current",
    weight_change="Last 30 days",
    weight_trend="Last 90 days",
    all_entries="All entries",
    weight_value="%1$s %2$s",
    unit_kg="kg",
    unit_lb="lb",
    weight_unit="Weight unit",
    kilograms="Kilograms",
    pounds="Pounds",
    err_weight="Enter a weight between %1$s and %2$s.",
    weight_range="Weight from %1$s to %2$s",
    date_and_time="Date and time",
    reminder="Reminder",
    remind_start="Remind me to start fasting",
    remind_start_sub="A notification at the time you choose",
    remind_time="Time",
    remind_days="Days",
    every_day="Every day",
    no_days="No days",
    channel_reminder="Fasting reminder",
    channel_reminder_desc="Reminds you when it's time to start your fast",
    notif_reminder_title="Time to start your fast",
    notif_reminder_body="Your goal is %1$s. Tap Start fast when you're ready.",
    export_weight="Export weight log",
    export_weight_sub="Save your weight entries as a CSV file",
    import_weight="Import weight log",
    import_weight_sub="Add entries from a CSV file this app exported",
    weight_exported="Weight log exported",
    import_weight_failed="That file isn't a weight log from this app.",
)

PLURALS = dict(
    imported=dict(one="Imported %d fast.", other="Imported %d fasts."),
    skipped=dict(one="Skipped %d that overlapped or was already there.",
                 other="Skipped %d that overlapped or were already there."),
    streak_days=dict(one="%d day", other="%d days"),
    imported_entries=dict(one="Imported %d entry.", other="Imported %d entries."),
    skipped_entries=dict(one="Skipped %d that was already there.", other="Skipped %d that were already there."),
)

LANGS = {"en": ""}
S = {k: {"en": v} for k, v in STRINGS.items()}
P = {k: {"en": v} for k, v in PLURALS.items()}


def load_languages():
    for f in sorted((ROOT / "tools" / "i18n_langs").glob("*.py")):
        spec = importlib.util.spec_from_file_location(f"lang_{f.stem}", f)
        m = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(m)
        LANGS[m.CODE] = m.ANDROID
        for k, v in m.STRINGS.items():
            assert k in S, f"{f.name}: unknown key {k}"
            S[k][m.CODE] = v
        for k, forms in m.PLURALS.items():
            assert k in P, f"{f.name}: unknown plural {k}"
            forms = dict(forms)
            if m.CODE in ("es", "fr", "pt", "it"):
                forms.setdefault("many", forms["other"])
            P[k][m.CODE] = forms


def android_text(t):
    t = escape(t).replace("'", "\\'").replace('"', '\\"')
    if t != t.strip():
        t = f'"{t}"'
    return t


def write_android():
    for lang, suffix in LANGS.items():
        lines = ["<?xml version=\"1.0\" encoding=\"utf-8\"?>",
                 "<!-- Generated by tools/i18n.py. Edit that file, not this one. -->",
                 "<!-- Some strings are used only by the iOS app. -->",
                 "<resources xmlns:tools=\"http://schemas.android.com/tools\" tools:ignore=\"UnusedResources,Typos\">"]
        if lang == "en":
            lines.append(f'    <string name="app_name" translatable="false">{android_text(APP_NAME)}</string>')
        for k, v in S.items():
            fmt = ' formatted="false"' if "%" in v[lang] and "$" not in v[lang] else ""
            lines.append(f'    <string name="{k}"{fmt}>{android_text(v[lang])}</string>')
        for k, v in P.items():
            lines.append(f'    <plurals name="{k}">')
            for q, t in v[lang].items():
                lines.append(f'        <item quantity="{q}">{android_text(t)}</item>')
            lines.append("    </plurals>")
        lines.append("</resources>")
        d = ROOT / "android/app/src/main/res" / f"values{suffix}"
        d.mkdir(parents=True, exist_ok=True)
        (d / "strings.xml").write_text("\n".join(lines) + "\n", encoding="utf-8")


def ios_fmt(t):
    t = re.sub(r"%(\d+\$)?s", lambda m: f"%{m.group(1) or ''}@", t)
    t = re.sub(r"%(\d+\$)?d", lambda m: f"%{m.group(1) or ''}lld", t)
    return t


def write_ios():
    strings = {}
    for k, v in S.items():
        strings[k] = {"extractionState": "manual", "localizations": {
            lang: {"stringUnit": {"state": "translated", "value": ios_fmt(t)}} for lang, t in v.items()}}
    for k, v in P.items():
        strings[k] = {"extractionState": "manual", "localizations": {
            lang: {"variations": {"plural": {q: {"stringUnit": {"state": "translated", "value": ios_fmt(t)}}
                                             for q, t in forms.items()}}}
            for lang, forms in v.items()}}
    out = {"sourceLanguage": "en", "strings": dict(sorted(strings.items())), "version": "1.0"}
    path = ROOT / "ios/Daybreak/Localizable.xcstrings"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def placeholders(t):
    return sorted(re.findall(r"%(?:\d+\$)?[sd]", t))


def check():
    for k, v in S.items():
        missing = set(LANGS) - set(v)
        assert not missing, f"{k}: missing {sorted(missing)}"
        for lang, t in v.items():
            assert placeholders(t) == placeholders(v["en"]), f"{k} [{lang}]: placeholders differ from English"
    for k, v in P.items():
        missing = set(LANGS) - set(v)
        assert not missing, f"{k}: missing {sorted(missing)}"
        want = placeholders(v["en"]["other"])
        for lang, forms in v.items():
            assert "other" in forms, f"{k} [{lang}]: no 'other' form"
            for q, t in forms.items():
                assert placeholders(t) == want, f"{k} [{lang}/{q}]: placeholders differ from English"


if __name__ == "__main__":
    load_languages()
    check()
    write_android()
    write_ios()
    print(f"{len(S)} strings, {len(P)} plurals, {len(LANGS)} languages")
