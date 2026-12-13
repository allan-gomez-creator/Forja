package com.entreno.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebViewAssetLoader;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Envuelve la app web (assets/index.html) en un WebView.
 * Los datos quedan en el localStorage del WebView, o sea, guardados en el teléfono.
 */
public class MainActivity extends AppCompatActivity {

    // Dominio interno que Android usa para servir los archivos de assets/ como si fueran web
    private static final String HOST = "appassets.androidplatform.net";
    private static final String START_URL = "https://" + HOST + "/assets/index.html";

    private WebView web;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private ValueCallback<Uri[]> fileCallback;
    private ActivityResultLauncher<String> pickFile;
    private ActivityResultLauncher<String> askNotif;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Pantalla de borde a borde, con el contenido corrido para no quedar debajo de las barras
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        boolean night = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(night ? 0xFF0C0C0C : 0xFFFFFFFF);
        web = new WebView(this);
        web.setBackgroundColor(night ? 0xFF0C0C0C : 0xFFFFFFFF);
        root.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), root);
        bars.setAppearanceLightStatusBars(!night);
        bars.setAppearanceLightNavigationBars(!night);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(sys.left, sys.top, sys.right, Math.max(sys.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });

        // Selector de archivos para "Importar archivo" (respaldo .json)
        pickFile = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (fileCallback != null) {
                fileCallback.onReceiveValue(uri != null ? new Uri[]{uri} : null);
                fileCallback = null;
            }
        });

        // Permiso de notificaciones (Android 13+) para los recordatorios
        askNotif = registerForActivityResult(new ActivityResultContracts.RequestPermission(), ok ->
                web.evaluateJavascript("window.onNotifPermission && window.onNotifPermission(" + ok + ")", null));

        // Voz en español para "Quedan diez segundos", "tres, dos, uno"
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int r = tts.setLanguage(new Locale("es", "CO"));
                if (r < 0) r = tts.setLanguage(new Locale("es"));
                ttsReady = r >= 0;
            }
        });

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);                 // localStorage = base de datos local
        s.setMediaPlaybackRequiresUserGesture(false);  // deja sonar los pitidos del temporizador
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);

        web.addJavascriptInterface(new Bridge(), "Android");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return loader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (HOST.equals(u.getHost())) return false;
                openExternal(u); // Spotify y cualquier enlace externo se abren fuera de la app
                return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                try {
                    pickFile.launch("*/*");
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });

        // Botón atrás: primero cierra el temporizador o la sesión; si no hay nada abierto, sale
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                web.evaluateJavascript("window.onAndroidBack ? window.onAndroidBack() : false", value -> {
                    if (!"true".equals(value)) {
                        setEnabled(false);
                        getOnBackPressedDispatcher().onBackPressed();
                        setEnabled(true);
                    }
                });
            }
        });

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(START_URL);
        }
    }

    private void openExternal(Uri uri) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, uri);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "No hay una app para abrir este enlace", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        if (web != null) web.destroy();
        super.onDestroy();
    }

    /** Métodos que la página llama como window.Android.metodo(...) */
    class Bridge {

        /** "300" vibra 300 ms; "300,120,300" vibra, pausa y vibra. */
        @JavascriptInterface
        public void vibrate(String csv) {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator() || csv == null) return;
            try {
                String[] parts = csv.split(",");
                if (parts.length == 1) {
                    long ms = Math.max(1, Math.min(2000, Long.parseLong(parts[0].trim())));
                    v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    long[] t = new long[parts.length + 1];
                    t[0] = 0;
                    for (int i = 0; i < parts.length; i++) {
                        t[i + 1] = Math.max(0, Math.min(2000, Long.parseLong(parts[i].trim())));
                    }
                    v.vibrate(VibrationEffect.createWaveform(t, -1));
                }
            } catch (NumberFormatException ignored) {
            }
        }

        /** Mantiene la pantalla encendida mientras hay una sesión abierta. */
        @JavascriptInterface
        public void keepAwake(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        @JavascriptInterface
        public void speak(String text) {
            if (ttsReady && text != null && !text.isEmpty()) {
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "entreno");
            }
        }

        /** Abre el menú de compartir para guardar el respaldo en Drive, WhatsApp, etc. */
        @JavascriptInterface
        public void share(String text) {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_SUBJECT, "Respaldo de Forja");
                i.putExtra(Intent.EXTRA_TEXT, text);
                startActivity(Intent.createChooser(i, "Guardar respaldo"));
            });
        }

        /** Abre el video de técnica dentro de la app. "key" identifica el ejercicio y su variante. */
        @JavascriptInterface
        public void openVideo(String url, String title, String key) {
            if (url == null || !url.startsWith("https://")) return;
            runOnUiThread(() -> {
                VideoDialog d = new VideoDialog(MainActivity.this, url, title == null ? "" : title, pinned -> {
                    JSONObject o = new JSONObject();
                    try {
                        o.put("key", key);
                        o.put("url", pinned);
                    } catch (JSONException ignored) {
                        return;
                    }
                    web.evaluateJavascript("window.onVideoPinned && window.onVideoPinned(" + o + ")", null);
                });
                d.show();
            });
        }

        /** Recordatorio: {on, h, m, days, title, text, done} */
        @JavascriptInterface
        public void setReminder(String json) {
            Reminders.save(getApplicationContext(), json);
        }

        /** Muestra el recordatorio ya mismo, para probar que las notificaciones llegan. */
        @JavascriptInterface
        public void testReminder() {
            Reminders.notifyNow(getApplicationContext(), true);
        }

        @JavascriptInterface
        public long nextReminder() {
            return Reminders.next(getApplicationContext());
        }

        @JavascriptInterface
        public boolean canNotify() {
            return Reminders.canNotify(MainActivity.this);
        }

        @JavascriptInterface
        public void askNotify() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33) {
                    askNotif.launch(Manifest.permission.POST_NOTIFICATIONS);
                } else {
                    web.evaluateJavascript("window.onNotifPermission && window.onNotifPermission(true)", null);
                }
            });
        }

        @JavascriptInterface
        public void copy(String text) {
            runOnUiThread(() -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Respaldo", text));
            });
        }
    }
}
