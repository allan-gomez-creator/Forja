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
import android.os.SystemClock;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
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
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebViewAssetLoader;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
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

    // Bloqueo con huella / rostro / PIN
    private static final int AUTHS = BiometricManager.Authenticators.BIOMETRIC_WEAK
            | BiometricManager.Authenticators.DEVICE_CREDENTIAL;
    private SharedPreferences lockPrefs;
    private FrameLayout lockView;
    private boolean locked = false;
    private boolean prompting = false;
    private long hiddenAt = 0L;
    private BiometricPrompt bio;
    private boolean enablingMode = false;

    // Inicio de sesión con Google: el navegador vuelve a la app con com.entreno.app://login-callback?code=...
    private static final String AUTH_SCHEME = "com.entreno.app";
    private static final String AUTH_HOST = "login-callback";
    private static final String AUTH_START = "https://qwtayqwnzugomnobgyxw.supabase.co/auth/v1/authorize?";
    private boolean pageReady = false;
    private String pendingJs = null;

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
        lockPrefs = getSharedPreferences("bloqueo", MODE_PRIVATE);
        buildLockView(root, night);
        // El BiometricPrompt se crea una sola vez en onCreate, como recomienda Android
        bio = new BiometricPrompt(this, ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                        prompting = false;
                        if (enablingMode) {
                            lockPrefs.edit().putBoolean("on", true).apply();
                            web.evaluateJavascript("window.onLockSet && window.onLockSet(true)", null);
                        } else {
                            locked = false;
                            lockView.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onAuthenticationError(int code, CharSequence msg) {
                        prompting = false;
                        if (enablingMode) web.evaluateJavascript("window.onLockSet && window.onLockSet(false)", null);
                    }
                });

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
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                pageReady = true;
                runPendingJs();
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
                if (locked) {
                    moveTaskToBack(true);
                    return;
                }
                web.evaluateJavascript("window.onAndroidBack ? window.onAndroidBack() : false", value -> {
                    if (!"true".equals(value)) {
                        setEnabled(false);
                        getOnBackPressedDispatcher().onBackPressed();
                        setEnabled(true);
                    }
                });
            }
        });

        if (lockEnabled()) showLock();

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(START_URL);
        }
        handleAuthIntent(getIntent());
        handlePushIntent(getIntent());
        FcmService.fetchToken(this, t -> queueJs("window.onPushToken&&window.onPushToken('" + t + "')"));
    }

    // ---------- Volver de Google ----------

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleAuthIntent(intent);
        handlePushIntent(intent);
    }

    /** Al tocar una notificación de amigos se abre el perfil en la sección Amigos. */
    private void handlePushIntent(Intent intent) {
        if (intent == null) return;
        String open = intent.getStringExtra(FcmService.EXTRA_OPEN);
        if (!"amigos".equals(open)) return;
        intent.removeExtra(FcmService.EXTRA_OPEN);
        queueJs("window.onPushOpen&&window.onPushOpen('amigos')");
    }

    private void queueJs(String js) {
        pendingJs = pendingJs == null ? js : pendingJs + ";" + js;
        runOnUiThread(this::runPendingJs);
    }

    private void handleAuthIntent(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction())) return;
        Uri data = intent.getData();
        if (data == null || !AUTH_SCHEME.equals(data.getScheme()) || !AUTH_HOST.equals(data.getHost())) return;
        intent.setData(null);
        String code = data.getQueryParameter("code");
        String err = data.getQueryParameter("error_description");
        String frag = data.getFragment();
        if (err == null && frag != null) err = Uri.parse("x://x?" + frag).getQueryParameter("error_description");
        if (code != null && code.matches("[A-Za-z0-9-]{8,200}")) {
            pendingJs = "window.onOAuthCode&&window.onOAuthCode('" + code + "')";
        } else {
            pendingJs = "window.onOAuthError&&window.onOAuthError(" + JSONObject.quote(err == null ? "sin respuesta" : err) + ")";
        }
        runPendingJs();
    }

    private static String clip(String v) {
        if (v == null) return "";
        return v.length() > 120 ? v.substring(0, 120) : v;
    }

    private void runPendingJs() {
        if (!pageReady || pendingJs == null || web == null) return;
        String js = pendingJs;
        pendingJs = null;
        web.evaluateJavascript(js, null);
    }

    // ---------- Bloqueo ----------

    private boolean lockEnabled() {
        return lockPrefs.getBoolean("on", false) && canLock();
    }

    private boolean canLock() {
        return BiometricManager.from(this).canAuthenticate(AUTHS) == BiometricManager.BIOMETRIC_SUCCESS;
    }

    private int lockMinutes() {
        return lockPrefs.getInt("min", 10);
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    /** Pantalla que tapa la app mientras está bloqueada. */
    private void buildLockView(FrameLayout root, boolean night) {
        lockView = new FrameLayout(this);
        lockView.setBackgroundColor(night ? 0xFF0C0C0C : 0xFFFFFFFF);
        lockView.setClickable(true);
        lockView.setFocusable(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        col.addView(logo, new LinearLayout.LayoutParams(dp(96), dp(96)));

        TextView title = new TextView(this);
        title.setText("Forja");
        title.setTextColor(night ? 0xFFF3F3F1 : 0xFF0C0C0C);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 36);
        title.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC));
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.topMargin = dp(12);
        col.addView(title, tp);

        TextView sub = new TextView(this);
        sub.setText("Bloqueada por seguridad");
        sub.setTextColor(0xFF8A8A85);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        sub.setGravity(Gravity.CENTER);
        col.addView(sub);

        TextView btn = new TextView(this);
        btn.setText("Desbloquear");
        btn.setTextColor(0xFFFFFFFF);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFFDC3019);
        g.setCornerRadius(dp(18));
        btn.setBackground(g);
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setOnClickListener(v -> prompt(false));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(240), dp(56));
        bp.topMargin = dp(28);
        col.addView(btn, bp);

        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lockView.addView(col, cp);
        lockView.setVisibility(View.GONE);
        root.addView(lockView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private void showLock() {
        locked = true;
        lockView.setVisibility(View.VISIBLE);
        lockView.bringToFront();
        lockView.post(() -> prompt(false));
    }

    /** Pide huella, rostro o PIN. enabling = true cuando se está activando el bloqueo desde Ajustes. */
    private void prompt(boolean enabling) {
        if (prompting || bio == null) return;
        prompting = true;
        enablingMode = enabling;
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(enabling ? "Activar bloqueo de Forja" : "Desbloquear Forja")
                .setSubtitle("Usa tu huella, tu rostro o el PIN del celular")
                .setAllowedAuthenticators(AUTHS)
                .build();
        bio.authenticate(info);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!locked) hiddenAt = SystemClock.elapsedRealtime();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (lockView != null && !locked && lockEnabled() && hiddenAt > 0
                && SystemClock.elapsedRealtime() - hiddenAt >= lockMinutes() * 60_000L) {
            showLock();
        }
        hiddenAt = 0L;
        Rest.clearDone(this);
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

        /** Número de compilación del APK instalado (0 si se compiló en el computador). */
        @JavascriptInterface
        public int buildNum() {
            return BuildConfig.BUILD_NUM;
        }

        /** Abre en el navegador la descarga de un APK nuevo, solo desde los Releases de Forja. */
        @JavascriptInterface
        public void openUpdate(String url) {
            if (url == null || !url.startsWith("https://github.com/allan-gomez-creator/Forja/releases/download/build-") || !url.endsWith(".apk")) return;
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {
                }
            });
        }

        /** Token de notificaciones push de este celular ("" si todavía no hay). */
        @JavascriptInterface
        public String pushToken() {
            return FcmService.savedToken(MainActivity.this);
        }

        /** Comparte un texto corto (por ejemplo, el código de amigo) con WhatsApp u otra app. */
        @JavascriptInterface
        public void shareText(String text, String title) {
            if (text == null || text.length() > 2000) return;
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, text);
                startActivity(Intent.createChooser(i, title == null || title.isEmpty() ? "Compartir" : title));
            });
        }

        /** Descanso en la pantalla bloqueada: cuenta regresiva hasta "end" (milisegundos) y aviso al terminar. */
        @JavascriptInterface
        public void restStart(double end, String title, String text, String doneTitle) {
            Rest.start(MainActivity.this, (long) end, clip(title), clip(text), clip(doneTitle));
        }

        /** Datos para el widget de la pantalla de inicio (JSON pequeño). */
        @JavascriptInterface
        public void setWidget(String json) {
            ForjaWidget.save(MainActivity.this, json);
        }

        @JavascriptInterface
        public void restStop() {
            Rest.stop(MainActivity.this);
        }

        /** Abre el inicio de sesión de Google en el navegador (Google no permite hacerlo dentro de un WebView). */
        @JavascriptInterface
        public void openAuth(String url) {
            if (url == null || !url.startsWith(AUTH_START)) return;
            runOnUiThread(() -> openExternal(Uri.parse(url)));
        }

        /** Comparte una imagen PNG (data URL) con el menú de compartir de Android. */
        @JavascriptInterface
        public void shareImage(String dataUrl, String text) {
            final String prefix = "data:image/png;base64,";
            if (dataUrl == null || !dataUrl.startsWith(prefix) || dataUrl.length() > 20_000_000) return;
            final byte[] bytes;
            try {
                bytes = android.util.Base64.decode(dataUrl.substring(prefix.length()), android.util.Base64.DEFAULT);
            } catch (IllegalArgumentException e) {
                return;
            }
            runOnUiThread(() -> {
                try {
                    File dir = new File(getCacheDir(), "share");
                    if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cache");
                    File f = new File(dir, "forja-semana.png");
                    try (FileOutputStream out = new FileOutputStream(f)) {
                        out.write(bytes);
                    }
                    Uri uri = FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".files", f);
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("image/png");
                    send.putExtra(Intent.EXTRA_STREAM, uri);
                    if (text != null && !text.isEmpty()) send.putExtra(Intent.EXTRA_TEXT, text);
                    send.setClipData(ClipData.newRawUri("", uri));
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(send, "Compartir mi semana"));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "No se pudo compartir la imagen", Toast.LENGTH_SHORT).show();
                }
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

        /** Estado del bloqueo: {"available":bool,"enabled":bool,"minutes":int} */
        @JavascriptInterface
        public String lockStatus() {
            return "{\"available\":" + canLock()
                    + ",\"enabled\":" + lockEnabled()
                    + ",\"minutes\":" + lockMinutes() + "}";
        }

        /** Activar pide la huella primero; desactivar es inmediato. */
        @JavascriptInterface
        public void setLock(boolean on) {
            if (!on) {
                lockPrefs.edit().putBoolean("on", false).apply();
                return;
            }
            runOnUiThread(() -> {
                if (canLock()) prompt(true);
                else web.evaluateJavascript("window.onLockSet && window.onLockSet(false)", null);
            });
        }

        @JavascriptInterface
        public void setLockMinutes(int minutes) {
            int m = minutes == 1 || minutes == 5 || minutes == 10 || minutes == 30 ? minutes : 10;
            lockPrefs.edit().putInt("min", m).apply();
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
