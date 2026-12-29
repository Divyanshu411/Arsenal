# libtorrent's native code calls back into these by name.
-keep class org.libtorrent4j.swig.** {*;}
-keep class org.proninyaroslav.libretorrent.** {*;}
-keep class org.nanohttpd.** {*;}
# JNA's native code finds its classes and fields by name.
-keep class com.sun.jna.** { *; }
-dontwarn java.awt.**
