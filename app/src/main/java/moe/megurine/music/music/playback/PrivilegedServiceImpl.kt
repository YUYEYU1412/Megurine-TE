package moe.megurine.music.music.playback
import android.os.IBinder
import android.util.Log
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import moe.megurine.music.music.IPrivilegedService

class PrivilegedServiceImpl : IPrivilegedService.Stub() {
    companion object {
        private const val TAG = "PrivilegedService"
        private const val FIREWALL_CHAIN_OEM_DENY = 9
        private const val TIMEOUT_SECONDS = 3L
    }

    override fun setPackageNetworkingEnabled(uid: Int, enabled: Boolean): Boolean {
        return try {
            val serviceManagerClass = Class.forName("android.os.ServiceManager")
            val getServiceMethod = serviceManagerClass.getMethod("getService", String::class.java)
            val connectivityBinder = getServiceMethod.invoke(null, "connectivity") as? IBinder
                ?: throw IllegalStateException("Connectivity service not found")
            val iConnectivityManager = Class.forName("android.net.IConnectivityManager\$Stub")
                .getMethod("asInterface", IBinder::class.java)
                .invoke(null, connectivityBinder)
            val latch = CountDownLatch(1)
            var result = false
            val thread = Thread {
                try {
                    val setFirewallChainEnabled = iConnectivityManager.javaClass.getMethod(
                        "setFirewallChainEnabled",
                        Int::class.javaPrimitiveType,
                        Boolean::class.javaPrimitiveType
                    )
                    setFirewallChainEnabled.invoke(iConnectivityManager, FIREWALL_CHAIN_OEM_DENY, true)
                    val rule = if (enabled) 0 else 2
                    val setUidFirewallRule = iConnectivityManager.javaClass.getMethod(
                        "setUidFirewallRule",
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType
                    )
                    setUidFirewallRule.invoke(iConnectivityManager, FIREWALL_CHAIN_OEM_DENY, uid, rule)
                    result = true
                } catch (t: Throwable) {
                    Log.e(TAG, "setUidFirewallRule failed", t)
                    result = false
                } finally {
                    latch.countDown()
                }
            }
            thread.start()
            val completed = latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            if (!completed) {
                thread.interrupt()
                Log.e(TAG, "setPackageNetworkingEnabled timeout")
                false
            } else {
                result
            }
        } catch (t: Throwable) {
            Log.e(TAG, "setPackageNetworkingEnabled failed", t)
            false
        }
    }
}
