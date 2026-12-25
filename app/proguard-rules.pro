# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Keep line numbers for crash debugging without retaining original filenames.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve @Keep annotated classes and members (e.g., Firestore data models).
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve Firestore deserialized models (toObject reflection).
-keep class com.example.model.CustomScenario { *; }
-keep class com.example.model.FlashcardItem { *; }

# Keep Home-Screen AppWidgetProvider receiver.
-keep public class com.example.widget.QuickLaunchWidgetProvider { *; }

