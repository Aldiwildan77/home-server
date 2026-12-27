package dev.homeserver.tvpower

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ConfigReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        fun extra(name: String) = intent.getStringExtra(name)
        val url = extra("url")
        val device = extra("device")
        val key = extra("key")
        val cert = extra("cert")
        val ca = extra("ca")
        if (url == null || device == null || key == null || cert == null || ca == null) {
            setResult(1, "need url, device, key, cert and ca", null)
            return
        }
        if (!device.matches(Regex("[A-Za-z0-9_-]+"))) {
            setResult(1, "device may only have letters, digits, - and _", null)
            return
        }
        try {
            ClientTls.saveIdentity(key, cert)
        } catch (e: Exception) {
            setResult(2, "bad key or certificate: ${e.message}", null)
            return
        }
        Settings(context).configure(url, device, ca)
        PushJob.schedule(context)
        PushJob.runNow(context)
        setResult(0, "saved", null)
    }
}
