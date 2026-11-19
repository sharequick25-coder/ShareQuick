package uk.ac.tees.mad.sharequick


import android.app.Application
import uk.ac.tees.mad.sharequick.app.AppContainer

class ShareQuickApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}