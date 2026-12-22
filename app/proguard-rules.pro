-allowaccessmodification
-repackageclasses

-overloadaggressively

-keepclassmembers class **$WhenMappings { <fields>; }

-dontwarn java.lang.management.**
-dontwarn javax.management.**
-dontwarn org.ietf.jgss.**

-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

-keep class rikka.shizuku.** { *; }
-keep interface moe.shizuku.server.IShizukuService { *; }
-keep class moe.shizuku.server.IShizukuService { *; }
-keep interface moe.shizuku.server.IRemoteProcess { *; }
-keep class moe.shizuku.server.IShizukuService$Stub { *; }

-keep class moe.megurine.music.music.playback.PrivilegedServiceImpl { *; }
-keep interface moe.megurine.music.music.IPrivilegedService { *; }
-keep class moe.megurine.music.music.IPrivilegedService$Stub { *; }
-keep class moe.megurine.music.music.IPrivilegedService$Stub$Proxy { *; }

-keep class top.yukonga.miuix.kmp.theme.ColorsKt {
    public static androidx.compose.runtime.ProvidableCompositionLocal getLocalColors();
}

-keep class top.yukonga.miuix.kmp.glass.internal.GlassHeaderContextKt {
    public static androidx.compose.runtime.ProvidableCompositionLocal getLocalGlassHeaderContext();
}

# jaudiotagger references desktop-only AWT/ImageIO classes not present on Android.
# These code paths are never invoked on device; silence R8's missing-class check.
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn javax.swing.**
-dontwarn java.nio.file.**

# jaudiotagger 的部分类在静态初始化里调用 Xxx.class.getPackage().getName()。
# 全局 -repackageclasses 会把它们重定位到默认包，getPackage() 返回 null →
# ExceptionInInitializerError / NoClassDefFoundError，导致 WAV 内嵌封面读取失败。
# keep 住整个库（保留原包名 + 类名），避免重打包，同时保留异常/反射所需成员。
-keep class org.jaudiotagger.** { *; }
-keepnames class org.jaudiotagger.**

# Kuromoji 用 SimpleResourceResolver(Tokenizer$Builder.class) + getResourceAsStream("*.bin")
# 相对类路径加载词典。关键：Tokenizer$Builder 必须保留原包名 com/atilika/kuromoji/ipadic/，
# 相对路径才能解析到 APK 内词典。只需 keep 这一个内部类 + 它调用的资源加载链，
# 其余 Kuromoji 类交给 R8 正常优化裁剪，避免全局 keep 造成的类验证/ dex 开销。
-keep class com.atilika.kuromoji.ipadic.Tokenizer$Builder { *; }
-keepnames class com.atilika.kuromoji.ipadic.Tokenizer$Builder
