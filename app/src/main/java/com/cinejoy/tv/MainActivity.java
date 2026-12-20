package com.cinejoy.tv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.ValueCallback;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class MainActivity extends Activity {

    private static final String HOME_URL = "https://cinejoy.pk";
    private static final int ACCENT = Color.parseColor("#FFC107");
    private static final long BACK_HOLD_MS = 700;

    private FrameLayout rootLayout;
    private WebView webView;
    private View menuView;
    private Button menuFirstButton;

    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;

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

        tvNavJs = loadAsset("tv-nav.js");

        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(Color.BLACK);

        createWebView();
        createMenu();

        setContentView(rootLayout);

        webView.requestFocus();
        webView.loadUrl(HOME_URL);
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
                settings.getUserAgentString() + " CinejoyTV/2.4 AndroidTV"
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
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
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
                webView.loadUrl(HOME_URL);
            }
        });
        Button reloadButton = makeMenuButton("Reload", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
                webView.reload();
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
        exitButton.setId(View.generateViewId());

        card.addView(homeButton, menuButtonParams());
        card.addView(reloadButton, menuButtonParams());
        card.addView(exitButton, menuButtonParams());

        homeButton.setNextFocusUpId(homeButton.getId());
        homeButton.setNextFocusLeftId(homeButton.getId());
        homeButton.setNextFocusRightId(homeButton.getId());
        homeButton.setNextFocusDownId(reloadButton.getId());

        reloadButton.setNextFocusUpId(homeButton.getId());
        reloadButton.setNextFocusDownId(exitButton.getId());
        reloadButton.setNextFocusLeftId(reloadButton.getId());
        reloadButton.setNextFocusRightId(reloadButton.getId());

        exitButton.setNextFocusUpId(reloadButton.getId());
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
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
        }
        super.onDestroy();
    }
}
