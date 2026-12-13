# Mantiene los métodos que la página llama desde JavaScript
-keepclassmembers class com.entreno.app.MainActivity$Bridge {
    @android.webkit.JavascriptInterface <methods>;
}
