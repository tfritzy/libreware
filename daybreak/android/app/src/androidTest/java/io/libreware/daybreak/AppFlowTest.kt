package io.libreware.daybreak

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import io.libreware.daybreak.data.Fast
import io.libreware.daybreak.data.FastStore
import io.libreware.daybreak.data.Prefs
import io.libreware.daybreak.data.Settings
import io.libreware.daybreak.data.WeightEntry
import io.libreware.daybreak.data.WeightStore
import io.libreware.daybreak.data.WeightUnit
import io.libreware.daybreak.notify.ActionReceiver
import io.libreware.daybreak.notify.Notifier
import io.libreware.daybreak.notify.ReminderReceiver
import io.libreware.daybreak.ui.goalHours
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    private val compose = createEmptyComposeRule()

    @get:Rule
    val rules: TestRule = RuleChain
        .outerRule(GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS))
        .around(compose)

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun reset() {
        FastStore.replaceAll(context, emptyList())
        WeightStore.replaceAll(context, emptyList())
        Settings.update(context) { Prefs(weightUnit = WeightUnit.Kg) }
        context.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putBoolean("asked_notifications", true).commit()
        context.getSharedPreferences("review", Context.MODE_PRIVATE).edit().clear()
            .putLong("first_use", System.currentTimeMillis()).commit()
        context.getSystemService(NotificationManager::class.java).cancelAll()
    }

    @After
    fun close() {
        scenario?.close()
        Settings.update(context) { it.copy(reminderOn = false) }
        Notifier.sync(context)
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    private fun s(id: Int, vararg args: Any): String = context.getString(id, *args)

    private fun node(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        if (compose.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes().isNotEmpty()) {
            runCatching { compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(matcher) }
        }
        val found = compose.onAllNodes(matcher).onFirst()
        runCatching { found.performScrollTo() }
        return found
    }

    private fun text(value: String, substring: Boolean = false) = node(hasText(value, substring = substring))

    private fun tap(value: String, substring: Boolean = false) {
        node(hasText(value, substring = substring) and hasClickAction()).performClick()
        compose.waitForIdle()
    }

    private fun inDialog(value: String) = compose.onNode(hasText(value) and hasAnyAncestor(isDialog()))

    private fun SemanticsNodeInteraction.scrolledTo(): SemanticsNodeInteraction = apply { runCatching { performScrollTo() } }

    private fun tapInDialog(value: String) {
        inDialog(value).scrolledTo().performClick()
        compose.waitForIdle()
    }

    private fun typeInDialog(value: String) {
        val field = compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))
        field.performTextClearance()
        field.performTextInput(value)
    }

    private fun gone(value: String) = compose.onAllNodes(hasText(value)).fetchSemanticsNodes().isEmpty()

    private fun waitFor(value: String, substring: Boolean = false) {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(value, substring = substring)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        listOf("mkdir -p /data/local/tmp/ui", "screencap -p /data/local/tmp/ui/$name.png").forEach { command ->
            ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use { it.readBytes() }
        }
    }

    private fun notificationTitles(): List<String?> =
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .map { it.notification.extras.getString(Notification.EXTRA_TITLE) }

    private fun waitForNotifications(condition: (List<String?>) -> Boolean) {
        val until = System.currentTimeMillis() + 5_000
        while (!condition(notificationTitles()) && System.currentTimeMillis() < until) Thread.sleep(100)
        assertTrue(notificationTitles().toString(), condition(notificationTitles()))
    }

    private fun pastFast(daysAgo: Int, hours: Int = 16, goalHours: Int = 16, note: String = ""): Fast {
        val end = System.currentTimeMillis() - daysAgo * 24 * 60 * Fast.MINUTE - 60 * Fast.MINUTE
        return Fast(UUID.randomUUID().toString(), end - hours * 60 * Fast.MINUTE, end, goalHours * 60, note)
    }

    @Test
    fun startEndAndUndoAFast() {
        launch()
        text(s(R.string.not_fasting)).assertIsDisplayed()
        screenshot("timer_idle")

        tap(s(R.string.start_fast))
        text(s(R.string.fasting)).assertIsDisplayed()
        assertNotNull(FastStore.active(context))
        screenshot("timer_running")

        tap(s(R.string.end_fast))
        inDialog(s(R.string.end_early_title)).assertIsDisplayed()
        screenshot("timer_end_early")
        tapInDialog(s(R.string.keep_fasting))
        assertNotNull(FastStore.active(context))

        tap(s(R.string.end_fast))
        tapInDialog(s(R.string.end_fast))
        assertNull(FastStore.active(context))
        waitFor(s(R.string.undo))
        text(s(R.string.since_last_fast)).assertIsDisplayed()
        text(s(R.string.last_fast)).assertIsDisplayed()

        tap(s(R.string.undo))
        text(s(R.string.fasting)).assertIsDisplayed()
        assertNotNull(FastStore.active(context))
    }

    @Test
    fun changePlanBeforeAndDuringAFast() {
        launch()
        tap(s(R.string.plan))
        tapInDialog("18:6")
        tapInDialog(s(R.string.save))
        assertEquals(18 * 60, Settings.get(context).goalMinutes)
        text("18:6").assertIsDisplayed()

        tap(s(R.string.start_fast))
        assertEquals(18 * 60, FastStore.active(context)!!.goalMinutes)

        tap(s(R.string.goal))
        tapInDialog(s(R.string.custom))
        compose.waitForIdle()
        repeat(10) { compose.onNode(hasContentDescription(s(R.string.more_hours))).scrolledTo().performClick() }
        inDialog(s(R.string.long_fast_note)).scrolledTo().assertIsDisplayed()
        screenshot("plan_custom")
        tapInDialog(s(R.string.save))
        assertEquals(28 * 60, FastStore.active(context)!!.goalMinutes)
        assertEquals(18 * 60, Settings.get(context).goalMinutes)
    }

    @Test
    fun noteOnTheRunningFastShowsInHistory() {
        launch()
        tap(s(R.string.start_fast))
        tap(s(R.string.note))
        typeInDialog("  Felt fine all morning  ")
        screenshot("note_dialog")
        tapInDialog(s(R.string.save))
        assertEquals("Felt fine all morning", FastStore.active(context)!!.note)
        text("Felt fine all morning").assertIsDisplayed()
        text(s(R.string.edit)).assertIsDisplayed()

        tap(s(R.string.end_fast))
        tapInDialog(s(R.string.end_fast))
        tap(s(R.string.tab_history))
        text("Felt fine all morning", substring = true).assertIsDisplayed()
    }

    @Test
    fun addEditAndDeleteAPastFast() {
        launch()
        tap(s(R.string.tab_history))
        text(s(R.string.no_fasts)).assertIsDisplayed()
        screenshot("history_empty")

        tap(s(R.string.add_past_fast))
        text(s(R.string.add_past_fast)).assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("Long walk in the afternoon")
        screenshot("add_past_fast")
        tap(s(R.string.save))
        assertEquals(1, FastStore.all(context).size)
        assertEquals("Long walk in the afternoon", FastStore.all(context).single().note)
        text(s(R.string.stat_streak)).assertIsDisplayed()

        tap(s(R.string.add_past_fast))
        tap(s(R.string.save))
        text(s(R.string.err_overlap)).assertIsDisplayed()
        screenshot("add_past_fast_overlap")
        compose.onNode(hasContentDescription(s(R.string.back))).performClick()
        compose.waitForIdle()
        assertEquals(1, FastStore.all(context).size)

        tap("Long walk in the afternoon", substring = true)
        text(s(R.string.edit_fast)).assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNode(hasSetTextAction()).performTextInput("Edited note")
        tap(s(R.string.save))
        assertEquals("Edited note", FastStore.all(context).single().note)
        text("Edited note", substring = true).assertIsDisplayed()

        tap("Edited note", substring = true)
        tap(s(R.string.delete_fast))
        assertTrue(FastStore.all(context).isEmpty())
        waitFor(s(R.string.fast_deleted))
        tap(s(R.string.undo))
        assertEquals(1, FastStore.all(context).size)
    }

    @Test
    fun historyShowsTheStreakAndStats() {
        FastStore.replaceAll(
            context,
            listOf(
                pastFast(0, note = "Easy one"),
                pastFast(1),
                pastFast(2),
                pastFast(4, hours = 12),
            ),
        )
        launch()
        tap(s(R.string.tab_history))
        text(context.resources.getQuantityString(R.plurals.streak_days, 3, 3)).assertIsDisplayed()
        text(s(R.string.goals_met_value, 3, 4)).assertIsDisplayed()
        screenshot("history")
    }

    @Test
    fun logEditAndDeleteWeights() {
        launch()
        tap(s(R.string.tab_weight))
        text(s(R.string.no_weights)).assertIsDisplayed()
        screenshot("weight_empty")

        tap(s(R.string.log_weight))
        typeInDialog("5")
        tapInDialog(s(R.string.save))
        inDialog(s(R.string.err_weight, "20.0 kg", "400.0 kg")).assertIsDisplayed()
        screenshot("weight_error")
        typeInDialog("82.5")
        tapInDialog(s(R.string.save))
        assertEquals(82.5, WeightStore.all(context).single().kg, 0.001)
        text("82.5 kg").assertIsDisplayed()

        WeightStore.upsert(
            context,
            WeightEntry("old", System.currentTimeMillis() - 20 * 24 * 60 * Fast.MINUTE, 84.0),
        )
        compose.waitForIdle()
        text("−1.5 kg").assertIsDisplayed()
        text(s(R.string.weight_trend)).assertIsDisplayed()
        screenshot("weight")

        node(hasText("82.5 kg") and hasClickAction()).performClick()
        compose.waitForIdle()
        inDialog(s(R.string.edit_weight)).assertIsDisplayed()
        typeInDialog("80")
        tapInDialog(s(R.string.save))
        assertEquals(80.0, WeightStore.all(context).first { it.id != "old" }.kg, 0.001)
        text("−4.0 kg").assertIsDisplayed()

        node(hasText("80.0 kg") and hasClickAction()).performClick()
        compose.waitForIdle()
        tapInDialog(s(R.string.delete))
        assertEquals(1, WeightStore.all(context).size)
        waitFor(s(R.string.weight_deleted))
        tap(s(R.string.undo))
        assertEquals(2, WeightStore.all(context).size)

        compose.onNode(hasContentDescription(s(R.string.settings))).performClick()
        compose.waitForIdle()
        tap(s(R.string.weight_unit))
        tapInDialog(s(R.string.pounds))
        assertEquals(WeightUnit.Lb, Settings.get(context).weightUnit)
        compose.onNode(hasContentDescription(s(R.string.back))).performClick()
        compose.waitForIdle()
        text("176.4 lb").assertIsDisplayed()
    }

    @Test
    fun reminderSettingsScheduleAndNotify() {
        launch()
        compose.onNode(hasContentDescription(s(R.string.settings))).performClick()
        compose.waitForIdle()
        screenshot("settings")
        assertTrue(gone(s(R.string.remind_days)))
        tap(s(R.string.remind_start))
        assertTrue(Settings.get(context).reminderOn)
        text(s(R.string.every_day)).assertIsDisplayed()

        tap(s(R.string.remind_days))
        val saturday = DayOfWeek.SATURDAY.getDisplayName(TextStyle.FULL, Locale.getDefault())
        val sunday = DayOfWeek.SUNDAY.getDisplayName(TextStyle.FULL, Locale.getDefault())
        tapInDialog(saturday)
        tapInDialog(sunday)
        screenshot("reminder_days")
        tapInDialog(s(R.string.ok))
        assertEquals(0b0011111, Settings.get(context).reminderDays)
        screenshot("settings_reminder")

        val reminder = s(R.string.notif_reminder_title)
        ReminderReceiver().onReceive(context, Intent(context, ReminderReceiver::class.java))
        waitForNotifications { reminder in it }

        ActionReceiver().onReceive(context, Intent(Notifier.ACTION_START).setClass(context, ActionReceiver::class.java))
        assertNotNull(FastStore.active(context))
        waitForNotifications { reminder !in it }

        ReminderReceiver().onReceive(context, Intent(context, ReminderReceiver::class.java))
        Thread.sleep(1_000)
        assertTrue(notificationTitles().toString(), reminder !in notificationTitles())
    }

    @Test
    fun goalNotificationEndsTheFast() {
        FastStore.replaceAll(
            context,
            listOf(Fast("goal", System.currentTimeMillis() - 17 * 60 * Fast.MINUTE, null, 16 * 60)),
        )
        launch()
        text(s(R.string.goal_reached)).assertIsDisplayed()
        screenshot("timer_goal_reached")
        Notifier.showGoalReached(context, FastStore.active(context)!!)
        val goal = s(R.string.notif_goal_title, goalHours(context, 16 * 60))
        waitForNotifications { goal in it }

        ActionReceiver().onReceive(context, Intent(Notifier.ACTION_END).setClass(context, ActionReceiver::class.java))
        assertNull(FastStore.active(context))
        waitForNotifications { goal !in it }
        compose.waitForIdle()
        text(s(R.string.since_last_fast)).assertIsDisplayed()
    }
}
