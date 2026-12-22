package moe.megurine.music.music

internal val isXiaomi: Boolean by lazy {
    runCatching {
        val systemProperties = Class.forName("android.os.SystemProperties")
        val get = systemProperties.getMethod("get", String::class.java)
        (get.invoke(null, "ro.mi.os.version.name") as? String).orEmpty().isNotBlank()
    }.getOrDefault(false)
}
