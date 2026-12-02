package app.neonix.browser

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

/**
 * Avvia una sola volta il motore GeckoView (Firefox) e l'estensione uBlock Origin integrata.
 * GeckoView crea anche processi figli che usano questa stessa classe: lì non si fa nulla.
 */
class NeonixApp : Application() {

    lateinit var runtime: GeckoRuntime
        private set

    /** uBlock Origin integrato (null finché non è pronto). */
    var ublock by mutableStateOf<WebExtension?>(null)
        private set

    /** Chiamata quando uBlock è pronto, per collegarlo alle schede già aperte. */
    var onUblockReady: ((WebExtension) -> Unit)? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        if (getProcessName() != packageName) return // processo figlio di GeckoView
        Store.init(this)

        val settings = GeckoRuntimeSettings.Builder()
            .consoleOutput(false)
            .aboutConfigEnabled(false)
            .remoteDebuggingEnabled(false)
            .build()
        runtime = GeckoRuntime.create(this, settings)
        installUblock()
    }

    private fun installUblock() {
        runtime.webExtensionController
            .ensureBuiltIn(UBLOCK_PATH, UBLOCK_ID)
            .accept({ ext ->
                if (ext != null) applyShield(ext, Store.shieldEnabled)
            }, { err ->
                Log.e(TAG, "uBlock non installato", err)
            })
    }

    /** Attiva o disattiva lo scudo (uBlock Origin) su tutto il browser. */
    fun setShield(enabled: Boolean) {
        Store.shieldEnabled = enabled
        ublock?.let { applyShield(it, enabled) }
    }

    private fun applyShield(ext: WebExtension, enabled: Boolean) {
        val controller = runtime.webExtensionController
        val isEnabled = ext.metaData.enabled
        val result = when {
            enabled && !isEnabled -> controller.enable(ext, WebExtensionController.EnableSource.USER)
            !enabled && isEnabled -> controller.disable(ext, WebExtensionController.EnableSource.USER)
            else -> null
        }
        if (result == null) {
            setReady(ext)
        } else {
            result.accept({ updated -> setReady(updated ?: ext) }, { err -> Log.e(TAG, "Scudo non aggiornato", err) })
        }
    }

    private fun setReady(ext: WebExtension) {
        ublock = ext
        onUblockReady?.invoke(ext)
    }

    companion object {
        const val TAG = "Neonix"
        const val UBLOCK_ID = "uBlock0@raymondhill.net"
        const val UBLOCK_PATH = "resource://android/assets/extensions/ublock/"
        lateinit var instance: NeonixApp
            private set
    }
}
