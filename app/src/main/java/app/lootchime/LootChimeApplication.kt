package app.lootchime

import android.app.Application
import app.lootchime.notifications.FreeGameCheckWorker
import app.lootchime.ui.components.Region

class LootChimeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Region.detect(this)
        FreeGameCheckWorker.schedule(this)
    }
}
