package moe.megurine.music.music
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.music.playback.PrivilegedServiceImpl
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

internal object ShizukuXmsfNetworkHelper {
    private const val TAG = "XmsfNetwork"
    private const val XMSF_PACKAGE = "com.xiaomi.xmsf"
    private const val FIREWALL_CHAIN_OEM_DENY = 9
    private const val BINDER_READY_TIMEOUT_MS = 500L
    private const val SERVICE_BIND_TIMEOUT_SECONDS = 3L

    private var privilegedService: IPrivilegedService? = null
    private var serviceConnected = false
    private var bindLatch = CountDownLatch(1)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) {
                privilegedService = IPrivilegedService.Stub.asInterface(binder)
                serviceConnected = true
                bindLatch.countDown()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            privilegedService = null
            serviceConnected = false
            bindLatch = CountDownLatch(1)
        }
    }

    suspend fun setXmsfNetworkingEnabled(context: Context, enabled: Boolean): Boolean {
        if (!ShizukuPermissionHelper.ensurePermission(requestPermission = false)) return false
        return withContext(Dispatchers.IO) {
            if (!ensureBinderReady()) return@withContext false
            val uid = try {
                context.packageManager.getPackageUid(XMSF_PACKAGE, 0)
            } catch (t: Throwable) {
                Log.e(TAG, "getPackageUid failed", t)
                return@withContext false
            }
            if (setNetworkingViaService(context, uid, enabled)) return@withContext true
            setNetworkingViaBinder(uid, enabled)
        }
    }

    private fun ensureBinderReady(timeoutMs: Long = BINDER_READY_TIMEOUT_MS): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            val remaining = deadline - SystemClock.elapsedRealtime()
            if (remaining <= 0) return false
            SystemClock.sleep(minOf(remaining, 25L))
        }
        return true
    }

    private fun setNetworkingViaService(context: Context, uid: Int, enabled: Boolean): Boolean {
        val service = getPrivilegedService(context) ?: return false
        return try {
            service.setPackageNetworkingEnabled(uid, enabled)
        } catch (t: Throwable) {
            Log.e(TAG, "privileged service call failed", t)
            false
        }
    }

    private fun getPrivilegedService(context: Context): IPrivilegedService? {
        if (privilegedService != null && serviceConnected) return privilegedService
        return try {
            bindLatch = CountDownLatch(1)
            val args = Shizuku.UserServiceArgs(
                ComponentName(context.packageName, PrivilegedServiceImpl::class.java.name)
            )
                .daemon(false)
                .processNameSuffix("privileged")
                .debuggable(false)
                .version(1)
            Shizuku.bindUserService(args, serviceConnection)
            bindLatch.await(SERVICE_BIND_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            privilegedService
        } catch (t: Throwable) {
            Log.e(TAG, "bind privileged service failed", t)
            null
        }
    }

    private fun setNetworkingViaBinder(uid: Int, enabled: Boolean): Boolean {
        return try {
            val rawBinder = SystemServiceHelper.getSystemService("connectivity") ?: return false
            val wrapped = ShizukuBinderWrapper(rawBinder)
            val service = Class.forName("android.net.IConnectivityManager\$Stub")
                .getMethod("asInterface", IBinder::class.java)
                .invoke(null, wrapped)
            val setFirewallChainEnabled = service.javaClass.getMethod(
                "setFirewallChainEnabled",
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType
            )
            setFirewallChainEnabled.invoke(service, FIREWALL_CHAIN_OEM_DENY, true)
            val rule = if (enabled) 0 else 2
            val setUidFirewallRule = service.javaClass.getMethod(
                "setUidFirewallRule",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            setUidFirewallRule.invoke(service, FIREWALL_CHAIN_OEM_DENY, uid, rule)
            true
        } catch (t: Throwable) {
            Log.e(TAG, "binder xmsf switch failed", t)
            false
        }
    }
}
