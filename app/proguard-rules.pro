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

-keep class moe.megurine.music.music.PrivilegedServiceImpl { *; }
-keep interface moe.megurine.music.music.IPrivilegedService { *; }
-keep class moe.megurine.music.music.IPrivilegedService$Stub { *; }

-keep class top.yukonga.miuix.kmp.theme.ColorsKt {
    public static androidx.compose.runtime.ProvidableCompositionLocal getLocalColors();
}

-keep class top.yukonga.miuix.kmp.glass.internal.GlassHeaderContextKt {
    public static androidx.compose.runtime.ProvidableCompositionLocal getLocalGlassHeaderContext();
}
