package io.libreware.plainfastingtimer

import android.app.Application
import io.libreware.plainfastingtimer.data.FastStore
import io.libreware.plainfastingtimer.data.Settings
import io.libreware.plainfastingtimer.data.WeightStore
import io.libreware.plainfastingtimer.notify.Notifier

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannels(this)
        FastStore.ensureLoaded(this)
        WeightStore.ensureLoaded(this)
        Settings.get(this)
    }
}
