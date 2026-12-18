package com.sfary.namaa

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner

open class NamaaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = createContainer()
        com.sfary.namaa.reminders.Notifications.createChannels(this)
        // Decrypted copies handed to a viewer app are removed when the user comes back to Namaa
        // (not when leaving, which would pull the file away from the viewer while it reads it).
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                container.attachmentRepository.clearOpenCache()
            }
        })
    }

    protected open fun createContainer(): AppContainer = AppContainer(this)
}
