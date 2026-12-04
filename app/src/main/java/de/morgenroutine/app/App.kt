package de.morgenroutine.app

import android.app.Application
import de.morgenroutine.app.alarm.Notifications
import de.morgenroutine.app.data.Store

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Notifications.createChannels(this)
    }
}
