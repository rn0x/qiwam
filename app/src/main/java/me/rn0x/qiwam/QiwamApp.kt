package me.rn0x.qiwam

import android.app.Application
import me.rn0x.qiwam.core.AppContainer
import java.util.Locale

class QiwamApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // عربية فقط مع أرقام لاتينية واضحة
        Locale.setDefault(Locale.forLanguageTag("ar-SA-u-nu-latn"))
        container = AppContainer(this)
        container.start()
    }
}
