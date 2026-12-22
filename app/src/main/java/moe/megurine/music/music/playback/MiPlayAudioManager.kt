package moe.megurine.music.music.playback
import android.content.Context
import android.content.Intent
import android.media.MediaRouter2
import android.os.Build

class MiPlayAudioManager private constructor(private val context: Context) {
    companion object {
        const val RESULT_OK = 0

        const val RESULT_UNSUPPORTED = -1

        const val RESULT_NO_PERMISSION = -2

        private const val MiPlayHostPackage = "miui.systemui.plugin"

        private const val MiPlayDetailActivity = "miui.systemui.miplay.MiPlayDetailActivity"

        private var shared: MiPlayAudioManager? = null

        @JvmStatic
        fun supportMiPlay(context: Context): Boolean = MiPlaySdkBridge.supported(context)

        @JvmStatic
        fun create(context: Context): MiPlayAudioManager =
            shared ?: MiPlayAudioManager(context.applicationContext).also { shared = it }

        @JvmStatic
        fun releaseShared() {
            shared?.release()
            shared = null
        }
    }

    fun openRoutePicker(): Int {
        MiPlaySdkBridge.openRoutePicker(context)?.let { return it }

        if (openMiPlayDetail()) return RESULT_OK

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return RESULT_UNSUPPORTED
        }
        val opened = runCatching {
            MediaRouter2.getInstance(context).showSystemOutputSwitcher()
        }.getOrDefault(false)
        return if (opened) RESULT_OK else RESULT_UNSUPPORTED
    }

    private fun openMiPlayDetail(): Boolean = runCatching {
        val intent = Intent().apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            setClassName(MiPlayHostPackage, MiPlayDetailActivity)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun release() {
        MiPlaySdkBridge.release()
    }
}

private object MiPlaySdkBridge {
    private val ManagerClasses = listOf(
        "com.miui.miplay.audio.api.MiPlayAudioManager",
        "com.miui.miplay.audio.api.MiplayAudioManager",
        "com.mi.milink.miplay.audio.api.MiPlayAudioManager",
    )

    private var managerClass: Class<*>? = null
    private var manager: Any? = null
    private var resolved = false

    fun supported(context: Context): Boolean {
        val clazz = resolve() ?: return false
        return runCatching {
            clazz.getMethod("supportMiPlay", Context::class.java)
                .invoke(null, context.applicationContext) as? Boolean ?: false
        }.getOrDefault(false)
    }

    fun openRoutePicker(context: Context): Int? {
        val clazz = resolve() ?: return null
        return runCatching {
            if (!supported(context)) return null
            val instance = manager ?: newManager(clazz, context).also { manager = it }
            val code = clazz.getMethod("openRoutePicker").invoke(instance) as? Int
            if (code == MiPlayAudioManager.RESULT_OK) code else null
        }.getOrNull()
    }

    fun release() {
        val instance = manager ?: return
        val clazz = managerClass
        manager = null
        if (clazz == null) return
        runCatching { clazz.getMethod("release").invoke(instance) }.let {}
    }

    private fun resolve(): Class<*>? {
        managerClass?.let { return it }
        if (resolved) return null
        resolved = true
        for (name in ManagerClasses) {
            val found = runCatching { Class.forName(name) }.getOrNull() ?: continue
            managerClass = found
            return found
        }
        return null
    }

    private fun newManager(clazz: Class<*>, context: Context): Any {
        val app = context.applicationContext
        val singleArg = runCatching { clazz.getConstructor(Context::class.java) }.getOrNull()
        if (singleArg != null) return singleArg.newInstance(app)
        return clazz.getConstructor(Context::class.java, String::class.java)
            .newInstance(app, context.packageName)
    }
}
