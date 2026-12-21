# Règles R8 / ProGuard pour BM-Tube v4.0
-keep class com.bmtube.app.data.** { *; }
-keep class org.schabi.newpipe.extractor.** { *; }
-dontwarn org.schabi.newpipe.extractor.**

# FFmpegKit 16KB (conversion MP3 & fusion HD)
-keep class com.arthenica.ffmpegkit.** { *; }
-dontwarn com.arthenica.ffmpegkit.**

# Rhino (JavaScript engine utilisé par NewPipeExtractor)
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.**
-dontwarn jdk.dynalink.**
-dontwarn java.lang.invoke.**

# Dépendances optionnelles / annotations ignorées par R8 sur Android
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn edu.umd.cs.findbugs.**
-dontwarn com.grack.nanojson.**
-dontwarn org.jsoup.**
-dontwarn org.slf4j.**

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
