package dev.personalspace.launcher

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.personalspace.launcher.service.Channels

@HiltAndroidApp
class PersonalSpaceApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Channels.create(this)
    }
}
