package app.arsenal

import android.app.Application
import android.content.Context
import app.arsenal.reminders.Store
import app.arsenal.reminders.createChannels
import app.arsenal.tracker.scheduleChecks
import app.arsenal.ui.applyTheme
import app.arsenal.update.scheduleUpdates
import org.fairscan.app.AppContainerHolder
import org.proninyaroslav.libretorrent.TorrentApp
import java.io.File
import uk.akane.omni.BuildConfig

class ArsenalApp : Application() {
    val store by lazy { Store(File(filesDir, "arsenal.json")) }

    override fun onCreate() {
        super.onCreate()
        createChannels(this)
        AppContainerHolder.init(this)
        TorrentApp.init(this)
        applyTheme(this)
        scheduleChecks(this, store.data.value.priceHours)
        if (!BuildConfig.DEBUG) scheduleUpdates(this)
    }
}

val Context.store: Store get() = (applicationContext as ArsenalApp).store
