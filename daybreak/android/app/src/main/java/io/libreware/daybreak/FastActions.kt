package io.libreware.daybreak

import android.content.Context
import io.libreware.daybreak.data.Fast
import io.libreware.daybreak.data.FastError
import io.libreware.daybreak.data.FastRules
import io.libreware.daybreak.data.FastStore
import io.libreware.daybreak.data.Settings
import io.libreware.daybreak.notify.Notifier
import java.util.UUID

object FastActions {
    fun start(context: Context, now: Long = System.currentTimeMillis()): Fast {
        FastStore.active(context)?.let { return it }
        val fast = Fast(UUID.randomUUID().toString(), now, null, Settings.get(context).goalMinutes)
        FastStore.upsert(context, fast)
        Notifier.sync(context)
        return fast
    }

    fun end(context: Context, now: Long = System.currentTimeMillis()): Fast? {
        val fast = FastStore.active(context) ?: return null
        val ended = fast.copy(end = now.coerceAtLeast(fast.start + 1))
        FastStore.upsert(context, ended)
        Notifier.sync(context)
        ReviewPrompt.recordFastFinished(context)
        return ended
    }

    fun resume(context: Context, fast: Fast) {
        if (FastStore.active(context) != null) return
        FastStore.upsert(context, fast.copy(end = null))
        Notifier.sync(context)
    }

    fun save(context: Context, fast: Fast, now: Long = System.currentTimeMillis()): FastError? {
        val error = FastRules.validate(fast, FastStore.all(context), now)
        if (error != null) return error
        FastStore.upsert(context, fast)
        Notifier.sync(context)
        return null
    }

    fun delete(context: Context, fast: Fast) {
        FastStore.delete(context, fast.id)
        Notifier.sync(context)
    }

    fun restore(context: Context, fast: Fast) {
        if (FastRules.validate(fast, FastStore.all(context), System.currentTimeMillis()) == null) {
            FastStore.upsert(context, fast)
            Notifier.sync(context)
        }
    }
}
