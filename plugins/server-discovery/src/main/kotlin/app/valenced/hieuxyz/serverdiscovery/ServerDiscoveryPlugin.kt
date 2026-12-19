@file:JvmName("ServerDiscoveryPlugin")

package app.valenced.hieuxyz.serverdiscovery

import android.app.Activity
import android.os.Build
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import app.valenced.plugins.plugin
import app.valenced.xposed.api.HostScope
import app.valenced.xposed.api.callJSMethod
import app.valenced.xposed.api.registerNativeMethod
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

@Suppress("UNUSED")
val serverDiscoveryPlugin = plugin {
    var scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    var registeredActivity: WeakReference<Activity>? = null
    var backCallback: Any? = null
    var backInterceptWanted = false

    fun unregisterBackCallback() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val activity = registeredActivity?.get()
        val callback = backCallback as? OnBackInvokedCallback
        registeredActivity = null
        if (activity != null && callback != null && !activity.isDestroyed) {
            activity.runOnUiThread {
                runCatching {
                    activity.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
                }
            }
        }
    }

    fun registerBackCallback(activity: Activity, host: HostScope) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (activity.isFinishing || activity.isDestroyed) return
        val prevActivity = registeredActivity?.get()
        if (prevActivity === activity) return
        unregisterBackCallback()
        val callback = (backCallback as? OnBackInvokedCallback) ?: OnBackInvokedCallback {
            scope.launch {
                runCatching {
                    if (host.bridge.isReady) {
                        host.callJSMethod("hieuxyz.server-discovery.onBack")
                    }
                }
            }
        }.also { backCallback = it }
        registeredActivity = WeakReference(activity)
        activity.runOnUiThread {
            runCatching {
                activity.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_OVERLAY,
                    callback,
                )
            }
        }
    }

    start {
        scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
        registerNativeMethod("hieuxyz.server-discovery.setBackIntercept") { args ->
            val enable = args.firstOrNull() as? Boolean == true
            backInterceptWanted = enable
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (enable) {
                    withAppActivity { activity ->
                        if (backInterceptWanted) {
                            registerBackCallback(activity, this)
                        }
                    }
                } else {
                    unregisterBackCallback()
                }
            }
            null
        }
    }

    stop {
        backInterceptWanted = false
        unregisterBackCallback()
        scope.cancel()
    }
}
