package com.cinejoy.tv;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.ValueCallback;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class MainActivity extends Activity {

    private static final String HOME_URL = "https://cinejoy.pk";
    private static final String PREFS_NAME = "cinejoy_prefs";
    private static final String KEY_SITE_URL = "site_url";
    private static final int ACCENT = Color.parseColor("#FFC107");
    private static final long BACK_HOLD_MS = 700;
    private static final long MIN_LOADING_MS = 1200;
    private static final long LOADING_TIMEOUT_MS = 40000;
    private static final long CONTENT_CHECK_MS = 400;

    // The site is a JavaScript app. The page shell finishes early, but the
    // poster rows come later. This script says when real content is on screen.
    private static final String CONTENT_READY_JS =
            "(function(){try{"
            + "var b=document.body;if(!b)return false;"
            + "var t=(b.innerText||'').replace(/\\s+/g,' ').trim();"
            + "if(t.length>=1500)return true;"
            + "var m=document.querySelectorAll('img');var v=0;"
            + "for(var i=0;i<m.length&&v<8;i++){"
            + "var r=m[i].getBoundingClientRect();"
            + "if(r.width>=40&&r.height>=40)v++;"
            + "}"
            + "return v>=8;"
            + "}catch(e){return false;}})()";

    private FrameLayout rootLayout;
    private WebView webView;
    private View menuView;
    private Button menuFirstButton;

    private View loadingView;
    private LoadingBar loadingBar;
    private ObjectAnimator logoAnimator;
    private boolean loadingHidden = false;
    private boolean contentWatcherRunning = false;
    private float contentProgress = 0f;
    private long loadingStartMs = 0;
    private Runnable loadingTimeoutRunnable;

    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;

    private View addressPromptView;
    private EditText addressInput;
    private boolean addressPromptVisible = false;

    private boolean menuOpen = false;
    private boolean backLongHandled = false;
    private String tvNavJs = "";

    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable backHoldRunnable = new Runnable() {
        @Override
        public void run() {
            backLongHandled = true;
            if (customView == null && !menuOpen) {
                openMenu();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        loadingStartMs = SystemClock.uptimeMillis();
        tvNavJs = loadAsset("tv-nav.js");

        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(Color.BLACK);

        createWebView();
        createMenu();
        createLoading();
        createAddressPrompt();

        setContentView(rootLayout);

        webView.requestFocus();
        webView.loadUrl(getSavedUrl());
    }

    // =========================================================
    // LOADING SCREEN
    // =========================================================

    private void createLoading() {
        FrameLayout overlay = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#181824"), Color.parseColor("#050507")}
        );
        overlay.setBackground(bg);
        overlay.setClickable(true);
        overlay.setFocusable(true);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);

        PlayLogoView logo = new PlayLogoView();
        content.addView(logo, new LinearLayout.LayoutParams(dp(84), dp(84)));

        TextView title = new TextView(this);
        SpannableStringBuilder name = new SpannableStringBuilder();
        name.append("Cinejoy");
        name.setSpan(new ForegroundColorSpan(Color.WHITE), 0, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        name.setSpan(new StyleSpan(Typeface.BOLD), 0, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int split = name.length();
        name.append("  TV");
        name.setSpan(new ForegroundColorSpan(ACCENT), split, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        name.setSpan(new StyleSpan(Typeface.BOLD), split, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setText(name);
        title.setTextSize(36);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.03f);
        title.setGravity(Gravity.CENTER);
        title.setIncludeFontPadding(false);

        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        titleParams.topMargin = dp(24);
        content.addView(title, titleParams);

        TextView tagline = new TextView(this);
        tagline.setText("LOADING...");
        tagline.setTextColor(Color.parseColor("#8A8A9A"));
        tagline.setTextSize(13);
        tagline.setLetterSpacing(0.28f);
        tagline.setGravity(Gravity.CENTER);

        LinearLayout.LayoutParams tagParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        tagParams.topMargin = dp(12);
        content.addView(tagline, tagParams);

        loadingBar = new LoadingBar();
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(dp(300), dp(6));
        barParams.topMargin = dp(34);
        content.addView(loadingBar, barParams);

        overlay.addView(content, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        ));

        rootLayout.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        loadingView = overlay;

        // Entrance animation
        logo.setAlpha(0f);
        title.setAlpha(0f);
        title.setTranslationY(dp(14));
        tagline.setAlpha(0f);
        tagline.setTranslationY(dp(10));
        loadingBar.setAlpha(0f);

        logo.animate().alpha(1f).setDuration(400).start();
        title.animate().alpha(1f).translationY(0f)
                .setStartDelay(120).setDuration(500)
                .setInterpolator(new DecelerateInterpolator()).start();
        tagline.animate().alpha(1f).translationY(0f)
                .setStartDelay(240).setDuration(500)
                .setInterpolator(new DecelerateInterpolator()).start();
        loadingBar.animate().alpha(1f)
                .setStartDelay(320).setDuration(400).start();

        // Gentle pulse on the play logo
        logoAnimator = ObjectAnimator.ofPropertyValuesHolder(
                logo,
                PropertyValuesHolder.ofFloat("scaleX", 0.92f, 1.06f),
                PropertyValuesHolder.ofFloat("scaleY", 0.92f, 1.06f)
        );
        logoAnimator.setDuration(900);
        logoAnimator.setRepeatCount(ValueAnimator.INFINITE);
        logoAnimator.setRepeatMode(ValueAnimator.REVERSE);
        logoAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        logoAnimator.start();

        // Never stay on the loading screen if the page load never finishes
        loadingTimeoutRunnable = new Runnable() {
            @Override
            public void run() {
                hideLoadingNow();
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        showAddressPrompt();
                    }
                });
            }
        };
        handler.postDelayed(loadingTimeoutRunnable, LOADING_TIMEOUT_MS);
    }

    private void hideLoading() {
        if (loadingHidden || loadingView == null) return;
        if (loadingTimeoutRunnable != null) handler.removeCallbacks(loadingTimeoutRunnable);
        loadingHidden = true;
        contentWatcherRunning = false;
        handler.removeCallbacks(contentCheckRunnable);

        if (loadingBar != null) loadingBar.animateTo(100f);

        long elapsed = SystemClock.uptimeMillis() - loadingStartMs;
        long wait = Math.max(0, MIN_LOADING_MS - elapsed);

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (loadingView == null) return;
                loadingView.animate().alpha(0f).setDuration(380)
                        .setInterpolator(new DecelerateInterpolator())
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                if (logoAnimator != null) logoAnimator.cancel();
                                if (loadingView != null) {
                                    loadingView.setVisibility(View.GONE);
                                    loadingView.setAlpha(1f);
                                }
                                if (menuOpen) {
                                    if (menuFirstButton != null) menuFirstButton.requestFocus();
                                } else if (webView != null && customView == null) {
                                    webView.requestFocus();
                                }
                            }
                        }).start();
            }
        }, wait);
    }

    private void hideLoadingNow() {
        if (loadingTimeoutRunnable != null) handler.removeCallbacks(loadingTimeoutRunnable);
        loadingHidden = true;
        contentWatcherRunning = false;
        handler.removeCallbacks(contentCheckRunnable);
        if (loadingView != null) {
            loadingView.setVisibility(View.GONE);
            loadingView.setAlpha(1f);
        }
        if (loadingBar != null) loadingBar.animateTo(100f);
    }

    private void restartLoading() {
        if (loadingTimeoutRunnable != null) handler.removeCallbacks(loadingTimeoutRunnable);
        loadingHidden = false;
        contentWatcherRunning = false;
        handler.removeCallbacks(contentCheckRunnable);
        contentProgress = 0f;
        loadingStartMs = SystemClock.uptimeMillis();
        if (loadingView != null) {
            loadingView.setVisibility(View.VISIBLE);
            loadingView.setAlpha(1f);
        }
        if (loadingBar != null) loadingBar.animateTo(0f);
        handler.postDelayed(loadingTimeoutRunnable, LOADING_TIMEOUT_MS);
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
    }

    private String getSavedUrl() {
        String url = prefs().getString(KEY_SITE_URL, HOME_URL);
        if (url == null || url.trim().isEmpty()) url = HOME_URL;
        return url.trim();
    }

    private void saveUrl(String url) {
        prefs().edit().putString(KEY_SITE_URL, url).apply();
    }

    private void showAddressPrompt() {
        hideLoadingNow();
        if (addressPromptView == null) return;
        if (addressInput != null) addressInput.setText(getSavedUrl());
        addressPromptView.setVisibility(View.VISIBLE);
        addressPromptVisible = true;
        if (addressInput != null) addressInput.requestFocus();
    }

    private void hideAddressPrompt() {
        if (addressPromptView != null) addressPromptView.setVisibility(View.GONE);
        addressPromptVisible = false;
    }

    private void startContentWatcher() {
        if (loadingHidden || contentWatcherRunning) return;
        contentWatcherRunning = true;
        if (loadingBar != null && contentProgress < 92f) {
            contentProgress = 92f;
            loadingBar.animateTo(contentProgress);
        }
        handler.postDelayed(contentCheckRunnable, CONTENT_CHECK_MS);
    }

    private final Runnable contentCheckRunnable = new Runnable() {
        @Override
        public void run() {
            if (!contentWatcherRunning || loadingHidden || webView == null) return;
            webView.evaluateJavascript(CONTENT_READY_JS, new ValueCallback<String>() {
                @Override
                public void onReceiveValue(String value) {
                    if (!contentWatcherRunning || loadingHidden) return;
                    if ("true".equals(value)) {
                        contentWatcherRunning = false;
                        hideLoading();
                    } else {
                        if (loadingBar != null && contentProgress < 99f) {
                            contentProgress = Math.min(99f, contentProgress + 0.5f);
                            loadingBar.animateTo(contentProgress);
                        }
                        handler.postDelayed(contentCheckRunnable, CONTENT_CHECK_MS);
                    }
                }
            });
        }
    };

    private class PlayLogoView extends View {
        private final Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint trianglePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path triangle = new Path();

        PlayLogoView() {
            super(MainActivity.this);
            circlePaint.setColor(ACCENT);
            trianglePaint.setColor(Color.parseColor("#0B0B10"));
            trianglePaint.setStyle(Paint.Style.FILL);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;
            float r = Math.min(w, h) * 0.44f;

            canvas.drawCircle(cx, cy, r, circlePaint);

            triangle.reset();
            triangle.moveTo(cx - r * 0.28f, cy - r * 0.42f);
            triangle.lineTo(cx + r * 0.48f, cy);
            triangle.lineTo(cx - r * 0.28f, cy + r * 0.42f);
            triangle.close();
            canvas.drawPath(triangle, trianglePaint);
        }
    }

    private class LoadingBar extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private float progress = 0f;
        private ValueAnimator animator;

        LoadingBar() {
            super(MainActivity.this);
            trackPaint.setColor(Color.parseColor("#2A2A3A"));
            fillPaint.setColor(ACCENT);
        }

        void animateTo(float percent) {
            float target = Math.max(0f, Math.min(100f, percent));
            if (animator != null) animator.cancel();
            animator = ValueAnimator.ofFloat(progress, target);
            animator.setDuration(320);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    progress = (float) animation.getAnimatedValue();
                    invalidate();
                }
            });
            animator.start();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            float radius = h / 2f;
            rect.set(0, 0, w, h);
            canvas.drawRoundRect(rect, radius, radius, trackPaint);

            float fillWidth = w * (progress / 100f);
            if (fillWidth > 0f) {
                fillWidth = Math.min(w, Math.max(fillWidth, h));
                rect.set(0, 0, fillWidth, h);
                canvas.drawRoundRect(rect, radius, radius, fillPaint);
            }
        }
    }

    // =========================================================
    // WEBVIEW
    // =========================================================

    private void createWebView() {
        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        webView.setFocusable(true);
        webView.setFocusableInTouchMode(true);

        WebSettings settings = webView.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);

        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);

        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        settings.setUserAgentString(
                settings.getUserAgentString() + " CinejoyTV/2.7 AndroidTV"
        );

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();

                if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
                    view.loadUrl(uri.toString());
                    return true;
                }
                openExternally(uri);
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (webView != null && tvNavJs != null && !tvNavJs.isEmpty()) {
                    webView.evaluateJavascript(tvNavJs, null);
                }
                // The page shell is done, but the site content comes later.
                startContentWatcher();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request == null || request.isForMainFrame()) {
                    hideLoadingNow();
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            showAddressPrompt();
                        }
                    });
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (!loadingHidden && loadingBar != null) {
                    // Hold the bar below 100 until the site content is ready.
                    float target = newProgress * 0.92f;
                    if (target > contentProgress) {
                        contentProgress = target;
                        loadingBar.animateTo(target);
                    }
                }
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }

                if (menuOpen) closeMenu();

                customView = view;
                customViewCallback = callback;

                FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                );
                rootLayout.addView(customView, params);
                customView.setBackgroundColor(Color.BLACK);

                customView.setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                );
                rootLayout.setKeepScreenOn(true);
            }

            @Override
            public void onHideCustomView() {
                exitFullscreen();
            }
        });

        rootLayout.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
    }

    private void createAddressPrompt() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.parseColor("#CC000000"));
        overlay.setClickable(true);
        overlay.setFocusable(true);
        overlay.setVisibility(View.GONE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(28), dp(24), dp(28), dp(24));

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor("#1C1C24"));
        cardBg.setCornerRadius(dp(16));
        card.setBackground(cardBg);

        TextView title = new TextView(this);
        title.setText("Website address not loading");
        title.setTextColor(ACCENT);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        tp.bottomMargin = dp(8);
        card.addView(title, tp);

        TextView hint = new TextView(this);
        hint.setText("Enter a new address:");
        hint.setTextColor(Color.parseColor("#B0B0C0"));
        hint.setTextSize(14);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        hp.bottomMargin = dp(12);
        card.addView(hint, hp);

        addressInput = new EditText(this);
        addressInput.setText(getSavedUrl());
        addressInput.setTextColor(Color.WHITE);
        addressInput.setTextSize(14);
        addressInput.setSingleLine(true);
        addressInput.setInputType(
                android.text.InputType.TYPE_CLASS_TEXT
                        | android.text.InputType.TYPE_TEXT_VARIATION_URI
        );
        addressInput.setFocusable(true);
        addressInput.setFocusableInTouchMode(true);
        addressInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(Color.parseColor("#2A2A36"));
        inputBg.setCornerRadius(dp(10));
        addressInput.setBackground(inputBg);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                dp(340), LinearLayout.LayoutParams.WRAP_CONTENT
        );
        ip.bottomMargin = dp(16);
        card.addView(addressInput, ip);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER);

        Button okButton = new Button(this);
        okButton.setText("OK");
        okButton.setTextSize(16);
        okButton.setTypeface(Typeface.DEFAULT_BOLD);
        okButton.setFocusable(true);
        okButton.setFocusableInTouchMode(true);
        styleMenuButton(okButton, false);
        okButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String newUrl = addressInput.getText().toString().trim();
                if (newUrl.isEmpty()) newUrl = HOME_URL;
                saveUrl(newUrl);
                hideAddressPrompt();
                restartLoading();
                webView.loadUrl(newUrl);
            }
        });
        LinearLayout.LayoutParams okp = new LinearLayout.LayoutParams(dp(100), LinearLayout.LayoutParams.WRAP_CONTENT);
        okp.rightMargin = dp(8);
        buttons.addView(okButton, okp);

        Button resetButton = new Button(this);
        resetButton.setText("Reset");
        resetButton.setTextSize(16);
        resetButton.setTypeface(Typeface.DEFAULT_BOLD);
        resetButton.setFocusable(true);
        resetButton.setFocusableInTouchMode(true);
        styleMenuButton(resetButton, false);
        resetButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveUrl(HOME_URL);
                addressInput.setText(HOME_URL);
                hideAddressPrompt();
                restartLoading();
                webView.loadUrl(HOME_URL);
            }
        });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(dp(100), LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.rightMargin = dp(8);
        buttons.addView(resetButton, rp);

        Button cancelButton = new Button(this);
        cancelButton.setText("Cancel");
        cancelButton.setTextSize(16);
        cancelButton.setTypeface(Typeface.DEFAULT_BOLD);
        cancelButton.setFocusable(true);
        cancelButton.setFocusableInTouchMode(true);
        styleMenuButton(cancelButton, false);
        cancelButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideAddressPrompt();
                restartLoading();
                webView.loadUrl(getSavedUrl());
            }
        });
        buttons.addView(cancelButton, new LinearLayout.LayoutParams(dp(100), LinearLayout.LayoutParams.WRAP_CONTENT));

        card.addView(buttons, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        overlay.addView(card, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        ));

        rootLayout.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        addressPromptView = overlay;
    }

    private void openExternally(Uri uri) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception ignored) {
            // No app on this device can open this link. Ignore it.
        }
    }

    private String loadAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return out.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    // =========================================================
    // MENU PANEL (MENU key or hold BACK)
    // =========================================================

    private void createMenu() {
        FrameLayout menu = new FrameLayout(this);
        menu.setBackgroundColor(Color.parseColor("#B3000000"));
        menu.setClickable(true);
        menu.setVisibility(View.GONE);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(32), dp(28), dp(32), dp(28));

        GradientDrawable cardBackground = new GradientDrawable();
        cardBackground.setColor(Color.parseColor("#1C1C24"));
        cardBackground.setCornerRadius(dp(20));
        card.setBackground(cardBackground);

        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextColor(ACCENT);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        titleParams.bottomMargin = dp(20);
        card.addView(title, titleParams);

        Button homeButton = makeMenuButton("Home", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
                restartLoading();
                webView.loadUrl(getSavedUrl());
            }
        });
        Button reloadButton = makeMenuButton("Reload", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
                webView.reload();
            }
        });
        Button changeAddressButton = makeMenuButton("Change Address", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
                showAddressPrompt();
            }
        });
        Button resetAddressButton = makeMenuButton("Reset Address", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
                saveUrl(HOME_URL);
                restartLoading();
                webView.loadUrl(HOME_URL);
            }
        });
        Button exitButton = makeMenuButton("Exit", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        homeButton.setId(View.generateViewId());
        reloadButton.setId(View.generateViewId());
        changeAddressButton.setId(View.generateViewId());
        resetAddressButton.setId(View.generateViewId());
        exitButton.setId(View.generateViewId());

        card.addView(homeButton, menuButtonParams());
        card.addView(reloadButton, menuButtonParams());
        card.addView(changeAddressButton, menuButtonParams());
        card.addView(resetAddressButton, menuButtonParams());
        card.addView(exitButton, menuButtonParams());

        homeButton.setNextFocusUpId(homeButton.getId());
        homeButton.setNextFocusLeftId(homeButton.getId());
        homeButton.setNextFocusRightId(homeButton.getId());
        homeButton.setNextFocusDownId(reloadButton.getId());

        reloadButton.setNextFocusUpId(homeButton.getId());
        reloadButton.setNextFocusDownId(changeAddressButton.getId());
        reloadButton.setNextFocusLeftId(reloadButton.getId());
        reloadButton.setNextFocusRightId(reloadButton.getId());

        changeAddressButton.setNextFocusUpId(reloadButton.getId());
        changeAddressButton.setNextFocusDownId(resetAddressButton.getId());
        changeAddressButton.setNextFocusLeftId(changeAddressButton.getId());
        changeAddressButton.setNextFocusRightId(changeAddressButton.getId());

        resetAddressButton.setNextFocusUpId(changeAddressButton.getId());
        resetAddressButton.setNextFocusDownId(exitButton.getId());
        resetAddressButton.setNextFocusLeftId(resetAddressButton.getId());
        resetAddressButton.setNextFocusRightId(resetAddressButton.getId());

        exitButton.setNextFocusUpId(resetAddressButton.getId());
        exitButton.setNextFocusDownId(exitButton.getId());
        exitButton.setNextFocusLeftId(exitButton.getId());
        exitButton.setNextFocusRightId(exitButton.getId());

        menuFirstButton = homeButton;

        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                dp(360),
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.gravity = Gravity.CENTER;
        menu.addView(card, cardParams);

        rootLayout.addView(menu, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        menuView = menu;
    }

    private LinearLayout.LayoutParams menuButtonParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = dp(8);
        params.bottomMargin = dp(8);
        return params;
    }

    private Button makeMenuButton(String text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(18);
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        button.setMinHeight(dp(56));
        button.setPadding(dp(28), dp(12), dp(28), dp(12));
        styleMenuButton(button, false);

        button.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean hasFocus) {
                styleMenuButton((Button) view, hasFocus);
            }
        });
        button.setOnClickListener(listener);
        return button;
    }

    private void styleMenuButton(Button button, boolean focused) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        if (focused) {
            bg.setColor(ACCENT);
            button.setTextColor(Color.BLACK);
        } else {
            bg.setColor(Color.parseColor("#2A2A36"));
            button.setTextColor(Color.WHITE);
        }
        button.setBackground(bg);
    }

    private void openMenu() {
        if (menuOpen || customView != null) return;
        if (loadingView != null && loadingView.getVisibility() == View.VISIBLE) return;
        if (addressPromptVisible) return;
        menuOpen = true;
        webView.setFocusable(false);
        webView.setFocusableInTouchMode(false);
        menuView.setVisibility(View.VISIBLE);
        if (menuFirstButton != null) menuFirstButton.requestFocus();
    }

    private void closeMenu() {
        if (!menuOpen) return;
        menuOpen = false;
        menuView.setVisibility(View.GONE);
        webView.setFocusable(true);
        webView.setFocusableInTouchMode(true);
        webView.requestFocus();
    }

    // =========================================================
    // EXIT FULLSCREEN VIDEO
    // =========================================================

    private void exitFullscreen() {
        if (customView == null) return;

        rootLayout.removeView(customView);
        customView = null;

        if (customViewCallback != null) {
            customViewCallback.onCustomViewHidden();
            customViewCallback = null;
        }

        rootLayout.setKeepScreenOn(false);
        webView.requestFocus();
    }

    // =========================================================
    // REMOTE KEYS
    // =========================================================

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        int action = event.getAction();

        if (addressPromptVisible) {
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                if (action == KeyEvent.ACTION_UP) {
                    hideAddressPrompt();
                    restartLoading();
                    webView.loadUrl(getSavedUrl());
                }
                return true;
            }
            return super.dispatchKeyEvent(event);
        }

        if (keyCode == KeyEvent.KEYCODE_MENU) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (menuOpen) {
                    closeMenu();
                } else {
                    openMenu();
                }
            }
            return true;
        }

        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (menuOpen) {
                    closeMenu();
                    backLongHandled = true;
                    return true;
                }
                if (event.getRepeatCount() == 0) {
                    backLongHandled = false;
                    handler.postDelayed(backHoldRunnable, BACK_HOLD_MS);
                }
                return true;
            }
            if (action == KeyEvent.ACTION_UP) {
                handler.removeCallbacks(backHoldRunnable);
                if (backLongHandled) {
                    backLongHandled = false;
                    return true;
                }
                backLongHandled = false;
                handleBack();
                return true;
            }
        }

        return super.dispatchKeyEvent(event);
    }

    private void handleBack() {
        if (webView == null) {
            defaultBack();
            return;
        }
        // Let the page close a player popup or leave the player controls first.
        try {
            webView.evaluateJavascript(
                    "(window.__cinejoyTvBack && window.__cinejoyTvBack()) ? '1' : '0'",
                    new ValueCallback<String>() {
                        @Override
                        public void onReceiveValue(String value) {
                            if ("1".equals(value) || "\"1\"".equals(value)) {
                                return;
                            }
                            defaultBack();
                        }
                    }
            );
        } catch (Exception e) {
            defaultBack();
        }
    }

    private void defaultBack() {
        if (customView != null) {
            exitFullscreen();
            return;
        }
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            finish();
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    // =========================================================
    // LIFECYCLE
    // =========================================================

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (logoAnimator != null) logoAnimator.cancel();
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
        }
        super.onDestroy();
    }
}
