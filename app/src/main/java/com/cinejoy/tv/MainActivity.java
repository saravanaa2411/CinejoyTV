package com.cinejoy.tv;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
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
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class MainActivity extends Activity {

    private static final String HOME_URL = "https://cinejoy.pk";
    private static final int ACCENT = Color.parseColor("#FFC107");
    private static final long BACK_HINT_MS = 2000;
    private static final long BACK_HOLD_MS = 700;

    private FrameLayout rootLayout;
    private WebView webView;
    private ProgressBar progressBar;
    private View splashView;
    private View errorView;
    private View menuView;
    private TextView toastView;
    private Button retryButton;
    private Button menuFirstButton;

    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;

    private boolean menuOpen = false;
    private boolean backLongHandled = false;
    private long lastBackTime = 0;
    private String tvNavJs = "";

    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable backLongPressRunnable = new Runnable() {
        @Override
        public void run() {
            backLongHandled = true;
            if (customView != null) {
                exitFullscreen();
            } else if (!menuOpen) {
                openMenu();
            }
        }
    };

    private final Runnable hideToastRunnable = new Runnable() {
        @Override
        public void run() {
            if (toastView == null) return;
            toastView.animate().alpha(0f).setDuration(200).withEndAction(new Runnable() {
                @Override
                public void run() {
                    if (toastView != null) {
                        toastView.setVisibility(View.GONE);
                    }
                }
            }).start();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        tvNavJs = loadAsset("tv-nav.js");

        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(Color.BLACK);

        createWebView();
        createProgressBar();
        createSplash();
        createErrorView();
        createToast();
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
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);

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
        settings.setTextZoom(130);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setUserAgentString(settings.getUserAgentString() + " CinejoyTV/2.0 AndroidTV");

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
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                showProgressBar();
                hideError();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                hideProgressBar();
                hideSplash();
                injectTvScript();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request == null || !request.isForMainFrame()) return;
                if (error != null && error.getErrorCode() == -3) return; // ERR_ABORTED
                hideProgressBar();
                hideSplash();
                showError();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (progressBar == null || errorView == null) return;
                if (newProgress < 100) {
                    if (errorView.getVisibility() != View.VISIBLE) showProgressBar();
                } else {
                    hideProgressBar();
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
                rootLayout.addView(customView, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                ));
                customView.setBackgroundColor(Color.BLACK);
                customView.setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                );
                rootLayout.setKeepScreenOn(true);
                hideSplash();
                hideProgressBar();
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

    private void injectTvScript() {
        if (webView == null || tvNavJs == null || tvNavJs.isEmpty()) return;
        webView.evaluateJavascript(tvNavJs, null);
    }

    // =========================================================
    // SPLASH, LOADING BAR, ERROR SCREEN
    // =========================================================

    private void createProgressBar() {
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setIndeterminate(true);
        progressBar.setIndeterminateTintList(ColorStateList.valueOf(ACCENT));
        progressBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(4)
        );
        params.gravity = Gravity.TOP;
        rootLayout.addView(progressBar, params);
    }

    private void createSplash() {
        FrameLayout splash = new FrameLayout(this);
        splash.setBackgroundColor(Color.BLACK);
        splash.setClickable(true);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.app_icon);
        box.addView(logo, new LinearLayout.LayoutParams(dp(120), dp(120)));

        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextColor(Color.WHITE);
        title.setTextSize(32);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        box.addView(title, verticalParams(16, 0));

        TextView subtitle = new TextView(this);
        subtitle.setText("Loading...");
        subtitle.setTextColor(Color.parseColor("#9A9AA8"));
        subtitle.setTextSize(18);
        subtitle.setGravity(Gravity.CENTER);
        box.addView(subtitle, verticalParams(8, 0));

        FrameLayout.LayoutParams boxParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        boxParams.gravity = Gravity.CENTER;
        splash.addView(box, boxParams);

        rootLayout.addView(splash, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        splashView = splash;
    }

    private void hideSplash() {
        if (splashView == null || splashView.getVisibility() != View.VISIBLE) return;
        splashView.animate().alpha(0f).setDuration(250).withEndAction(new Runnable() {
            @Override
            public void run() {
                if (splashView != null) splashView.setVisibility(View.GONE);
            }
        }).start();
    }

    private void createErrorView() {
        FrameLayout error = new FrameLayout(this);
        error.setBackgroundColor(Color.parseColor("#0B0B10"));
        error.setClickable(true);
        error.setVisibility(View.GONE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView title = new TextView(this);
        title.setText("Can't connect");
        title.setTextColor(Color.WHITE);
        title.setTextSize(34);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        box.addView(title, verticalParams(0, 0));

        TextView subtitle = new TextView(this);
        subtitle.setText("Check your internet connection and try again.");
        subtitle.setTextColor(Color.parseColor("#B0B0BC"));
        subtitle.setTextSize(18);
        subtitle.setGravity(Gravity.CENTER);
        box.addView(subtitle, verticalParams(12, 0));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);

        retryButton = makeTvButton("Retry", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideError();
                showProgressBar();
                webView.loadUrl(HOME_URL);
                webView.requestFocus();
            }
        });
        Button exitButton = makeTvButton("Exit", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        LinearLayout.LayoutParams retryParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        retryParams.rightMargin = dp(24);
        row.addView(retryButton, retryParams);
        row.addView(exitButton, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        box.addView(row, verticalParams(32, 0));

        FrameLayout.LayoutParams boxParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        boxParams.gravity = Gravity.CENTER;
        error.addView(box, boxParams);

        rootLayout.addView(error, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        errorView = error;
    }

    private void showError() {
        if (menuOpen) closeMenu();
        webView.setFocusable(false);
        webView.setFocusableInTouchMode(false);
        errorView.setVisibility(View.VISIBLE);
        if (retryButton != null) retryButton.requestFocus();
    }

    private void hideError() {
        if (errorView == null || errorView.getVisibility() != View.VISIBLE) return;
        errorView.setVisibility(View.GONE);
        webView.setFocusable(true);
        webView.setFocusableInTouchMode(true);
    }

    private void showProgressBar() {
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
    }

    private void hideProgressBar() {
        if (progressBar != null) progressBar.setVisibility(View.GONE);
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

        Button homeButton = makeTvButton("Home", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
                webView.loadUrl(HOME_URL);
            }
        });
        Button reloadButton = makeTvButton("Reload", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
                webView.reload();
            }
        });
        Button exitButton = makeTvButton("Exit", new View.OnClickListener() {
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
        if (errorView != null && errorView.getVisibility() == View.VISIBLE) {
            if (retryButton != null) retryButton.requestFocus();
            return;
        }
        webView.setFocusable(true);
        webView.setFocusableInTouchMode(true);
        webView.requestFocus();
    }

    // =========================================================
    // TV BUTTONS AND EXIT HINT
    // =========================================================

    private Button makeTvButton(String text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(18);
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setGravity(Gravity.CENTER);
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        button.setMinHeight(dp(56));
        button.setMinWidth(dp(150));
        button.setPadding(dp(28), dp(12), dp(28), dp(12));
        styleTvButton(button, false);

        button.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean hasFocus) {
                styleTvButton((Button) view, hasFocus);
                view.animate()
                        .scaleX(hasFocus ? 1.06f : 1f)
                        .scaleY(hasFocus ? 1.06f : 1f)
                        .setDuration(120)
                        .start();
            }
        });
        button.setOnClickListener(listener);
        return button;
    }

    private void styleTvButton(Button button, boolean focused) {
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(12));
        if (focused) {
            background.setColor(ACCENT);
            button.setTextColor(Color.parseColor("#101014"));
        } else {
            background.setColor(Color.parseColor("#2A2A34"));
            button.setTextColor(Color.WHITE);
        }
        button.setBackground(background);
    }

    private void createToast() {
        toastView = new TextView(this);
        toastView.setText("Press BACK again to exit");
        toastView.setTextColor(Color.WHITE);
        toastView.setTextSize(18);
        toastView.setPadding(dp(24), dp(12), dp(24), dp(12));
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.parseColor("#E6202028"));
        background.setCornerRadius(dp(24));
        toastView.setBackground(background);
        toastView.setVisibility(View.GONE);
        toastView.setAlpha(0f);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        params.bottomMargin = dp(40);
        rootLayout.addView(toastView, params);
    }

    private void showExitHint() {
        if (toastView == null) return;
        handler.removeCallbacks(hideToastRunnable);
        toastView.animate().cancel();
        toastView.setVisibility(View.VISIBLE);
        toastView.animate().alpha(1f).setDuration(150).start();
        handler.postDelayed(hideToastRunnable, 1600);
    }

    // =========================================================
    // FULLSCREEN VIDEO
    // =========================================================

    private void exitFullscreen() {
        if (customView == null) return;
        rootLayout.removeView(customView);
        customView = null;
        rootLayout.setKeepScreenOn(false);
        if (customViewCallback != null) {
            customViewCallback.onCustomViewHidden();
            customViewCallback = null;
        }
        webView.requestFocus();
    }

    // =========================================================
    // REMOTE CONTROL KEYS
    // =========================================================

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        int action = event.getAction();

        if (keyCode == KeyEvent.KEYCODE_MENU) {
            if (action == KeyEvent.ACTION_UP) {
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
                if (event.getRepeatCount() == 0) {
                    backLongHandled = false;
                    handler.postDelayed(backLongPressRunnable, BACK_HOLD_MS);
                }
                return true;
            }
            if (action == KeyEvent.ACTION_UP) {
                handler.removeCallbacks(backLongPressRunnable);
                if (backLongHandled) {
                    backLongHandled = false;
                    return true;
                }
                handleBack();
                return true;
            }
            return true;
        }

        return super.dispatchKeyEvent(event);
    }

    private void handleBack() {
        if (customView != null) {
            exitFullscreen();
            return;
        }
        if (menuOpen) {
            closeMenu();
            return;
        }
        if (errorView != null && errorView.getVisibility() == View.VISIBLE) {
            finish();
            return;
        }
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
            lastBackTime = 0;
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBackTime < BACK_HINT_MS) {
            finish();
        } else {
            lastBackTime = now;
            showExitHint();
        }
    }

    // =========================================================
    // HELPERS AND LIFECYCLE
    // =========================================================

    private LinearLayout.LayoutParams verticalParams(int topMarginDp, int bottomMarginDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = dp(topMarginDp);
        params.bottomMargin = dp(bottomMarginDp);
        return params;
    }

    private String loadAsset(String name) {
        InputStream input = null;
        try {
            input = getAssets().open(name);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
            return output.toString("UTF-8");
        } catch (Exception e) {
            return "";
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (Exception ignored) {
                    // close failed, nothing else to do
                }
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (webView != null) webView.onPause();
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
