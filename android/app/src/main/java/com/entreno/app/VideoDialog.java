package com.entreno.app;

import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Visor de videos de técnica dentro de la app, con pantalla completa y opción de fijar el video. */
public class VideoDialog extends Dialog {

    interface OnPin {
        void pinned(String url);
    }

    private final WebView web;
    private final FrameLayout root;
    private final LinearLayout box;
    private View custom;
    private WebChromeClient.CustomViewCallback customCb;

    @SuppressLint("SetJavaScriptEnabled")
    VideoDialog(Context c, String url, String title, OnPin onPin) {
        super(c, android.R.style.Theme_Black_NoTitleBar_Fullscreen);

        root = new FrameLayout(c);
        box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0C0C0C);

        // Barra superior: título, Fijar y Cerrar
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int p = dp(12);
        bar.setPadding(p, p, p, p);

        TextView t = new TextView(c);
        t.setText(title);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView pin = chip(c, "Fijar video", 0xFFDC3019, 0xFFFFFFFF);
        TextView close = chip(c, "Cerrar", 0xFF2A2A2A, 0xFFFFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        lp.setMarginStart(dp(8));
        bar.addView(pin, lp);
        bar.addView(close, new LinearLayout.LayoutParams(lp));

        web = new WebView(c);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String sc = request.getUrl().getScheme();
                // Bloquea los enlaces "abrir en la app de YouTube" (intent://, vnd.youtube://)
                return !("http".equals(sc) || "https".equals(sc));
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (custom != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                custom = view;
                customCb = callback;
                box.setVisibility(View.GONE);
                root.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }

            @Override
            public void onHideCustomView() {
                exitFullscreen();
            }
        });

        box.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        pin.setOnClickListener(v -> {
            String u = web.getUrl();
            if (u != null && (u.contains("watch?v=") || u.contains("/shorts/"))) {
                onPin.pinned(u);
                Toast.makeText(c, "Video fijado para este ejercicio", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(c, "Abre un video y luego toca Fijar video", Toast.LENGTH_SHORT).show();
            }
        });
        close.setOnClickListener(v -> dismiss());
        setOnDismissListener(d -> {
            web.loadUrl("about:blank");
            web.destroy();
        });

        web.loadUrl(url);
    }

    private TextView chip(Context c, String text, int bg, int fg) {
        TextView b = new TextView(c);
        b.setText(text);
        b.setTextColor(fg);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(dp(12));
        b.setBackground(g);
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getContext().getResources().getDisplayMetrics().density);
    }

    private void exitFullscreen() {
        if (custom == null) return;
        root.removeView(custom);
        custom = null;
        box.setVisibility(View.VISIBLE);
        if (customCb != null) customCb.onCustomViewHidden();
        customCb = null;
    }

    @Override
    public void onBackPressed() {
        if (custom != null) {
            exitFullscreen();
            return;
        }
        if (web.canGoBack()) {
            web.goBack();
            return;
        }
        super.onBackPressed();
    }
}
