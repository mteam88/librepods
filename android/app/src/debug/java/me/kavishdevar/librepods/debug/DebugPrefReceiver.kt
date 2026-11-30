package me.kavishdevar.librepods.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.edit
import me.kavishdevar.librepods.bluetooth.ATTHandles
import me.kavishdevar.librepods.data.XposedRemotePrefProvider
import me.kavishdevar.librepods.services.ServiceManager

/**
 * Debug builds only. Not exported, so only root can reach it:
 *
 *   am broadcast -n me.kavishdevar.librepods/.debug.DebugPrefReceiver --es key vendor_id_hook --ez value true --ez remote true
 *
 * `remote` selects the Xposed remote preferences (shared with the Bluetooth process) instead of
 * the app's own "settings" preferences.
 */
class DebugPrefReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra("key") ?: return
        if (key == "att_stress") {
            // --ei int <seconds> --ei period <ms>: read over ATT every <period> ms
            val seconds = intent.getIntExtra("int", 60)
            val period = intent.getIntExtra("period", 2000).toLong()
            Thread {
                val end = System.currentTimeMillis() + seconds * 1000L
                var ok = 0; var failed = 0
                while (System.currentTimeMillis() < end) {
                    val att = ServiceManager.getService()?.attManager
                    if (att?.readCharacteristic(ATTHandles.LOUD_SOUND_REDUCTION) != null) ok++ else failed++
                    Thread.sleep(period)
                }
                Log.i("LibrePodsDebug", "att_stress done ok=$ok failed=$failed")
            }.start()
            return
        }
        val value = intent.getBooleanExtra("value", false)
        if (intent.hasExtra("str")) {
            val str = intent.getStringExtra("str")
            context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit { putString(key, str) }
            Log.i("LibrePodsDebug", "local $key=$str")
            return
        }
        if (intent.getBooleanExtra("remote", false)) {
            val pref = XposedRemotePrefProvider.create()
            pref.putBoolean(key, value)
            Log.i("LibrePodsDebug", "remote $key=$value available=${pref.isAvailable()} readback=${pref.getBoolean(key, !value)}")
        } else if (intent.hasExtra("int")) {
            val int = intent.getIntExtra("int", 0)
            context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit { putInt(key, int) }
            Log.i("LibrePodsDebug", "local $key=$int")
        } else {
            context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit { putBoolean(key, value) }
            Log.i("LibrePodsDebug", "local $key=$value")
        }
    }
}
