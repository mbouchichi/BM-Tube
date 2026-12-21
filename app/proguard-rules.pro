# Règles R8 / ProGuard pour BM-Tube v3.1
-keep class com.bmtube.app.data.** { *; }
-keep class org.schabi.newpipe.extractor.** { *; }
-dontwarn org.schabi.newpipe.extractor.**
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**
-dontwarn okhttp3.**
-dontwarn okio.**
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
