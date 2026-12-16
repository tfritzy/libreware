package io.libreware.daybreak

import android.app.Application
import io.libreware.daybreak.data.FastStore
import io.libreware.daybreak.data.Settings
import io.libreware.daybreak.data.WeightStore
import io.libreware.daybreak.notify.Notifier

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannels(this)
        FastStore.ensureLoaded(this)
        WeightStore.ensureLoaded(this)
        Settings.get(this)
    }
}
