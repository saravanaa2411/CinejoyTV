package com.cinejoy.tv;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

public class MainActivity extends Activity {

    private static final String HOME_URL = "https://cinejoy.pk";

    // View IDs for D-Pad Focus Management
    private final int WEBVIEW_ID = View.generateViewId();
    private final int HOME_BTN_ID = View.generateViewId();
    private final int BACK_BTN_ID = View.generateViewId();

    private WebView webView;
    private LinearLayout sidebar;
    private FrameLayout rootLayout;

    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;

    // Timer variable to detect double-taps on the D-Pad
    private long lastLeftPressTime = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        rootLayout = new FrameLayout(this);

        createWebView();
        createSidebar();

        setContentView(rootLayout);

        webView.requestFocus();
        webView.loadUrl(HOME_URL);
    }

    // =========================================================
    // WEBVIEW
    // =========================================================

    private void createWebView() {

        webView = new WebView(this);
        webView.setId(WEBVIEW_ID);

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
                settings.getUserAgentString() + " CinejoyTV/1.0 AndroidTV"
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
                return false;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }

                customView = view;
                customViewCallback = callback;

                sidebar.setVisibility(View.GONE);

                FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                );

                rootLayout.addView(customView, params);

                customView.setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                );
            }

            @Override
            public void onHideCustomView() {
                exitFullscreen();
            }
        });

        FrameLayout.LayoutParams webParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        );

        rootLayout.addView(webView, webParams);
    }

    // =========================================================
    // FLOATING SIDEBAR
    // =========================================================

    private void createSidebar() {

        sidebar = new LinearLayout(this);
        sidebar.setOrientation(LinearLayout.VERTICAL);
        sidebar.setGravity(Gravity.CENTER);
        sidebar.setPadding(8, 16, 8, 16);

        GradientDrawable sidebarBackground = new GradientDrawable();
        sidebarBackground.setColor(Color.argb(225, 25, 25, 30));
        sidebarBackground.setCornerRadius(35);

        sidebar.setBackground(sidebarBackground);
        sidebar.setElevation(15);

        FrameLayout.LayoutParams sidebarParams = new FrameLayout.LayoutParams(
                135, FrameLayout.LayoutParams.WRAP_CONTENT
        );
        sidebarParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        sidebarParams.setMargins(16, 0, 0, 0);
        sidebar.setLayoutParams(sidebarParams);

        // HOME BUTTON
        Button btnHome = addSidebarButton(HOME_BTN_ID, "HOME", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                webView.loadUrl(HOME_URL);
                webView.requestFocus();
            }
        });

        // BACK BUTTON
        Button btnBack = addSidebarButton(BACK_BTN_ID, "BACK", new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (webView.canGoBack()) {
                    webView.goBack();
                }
                webView.requestFocus();
            }
        });

        // Lock Focus Inside Sidebar
        btnHome.setNextFocusUpId(HOME_BTN_ID);       // Pressing UP stops at HOME
        btnHome.setNextFocusDownId(BACK_BTN_ID);     // Pressing DOWN goes to BACK
        btnHome.setNextFocusRightId(WEBVIEW_ID);     // Pressing RIGHT goes to WebView

        btnBack.setNextFocusUpId(HOME_BTN_ID);       // Pressing UP goes to HOME
        btnBack.setNextFocusDownId(BACK_BTN_ID);     // Pressing DOWN stops at BACK
        btnBack.setNextFocusRightId(WEBVIEW_ID);     // Pressing RIGHT goes to WebView

        sidebar.setVisibility(View.VISIBLE);
        rootLayout.addView(sidebar);
    }

    // =========================================================
    // SIDEBAR BUTTON DESIGN
    // =========================================================

    private Button addSidebarButton(int id, String text, View.OnClickListener listener) {

        Button button = new Button(this);
        button.setId(id);
        button.setText(text);
        button.setTextSize(12);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER);
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        button.setBackgroundColor(Color.TRANSPARENT);

        button.setOnClickListener(listener);

        button.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean hasFocus) {
                GradientDrawable background = new GradientDrawable();
                background.setCornerRadius(18);

                if (hasFocus) {
                    background.setColor(Color.rgb(80, 80, 90));
                } else {
                    background.setColor(Color.TRANSPARENT);
                }
                view.setBackground(background);
            }
        });

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 58
        );
        params.setMargins(0, 6, 0, 6);

        sidebar.addView(button, params);

        return button;
    }

    // =========================================================
    // EXIT FULLSCREEN VIDEO
    // =========================================================

    private void exitFullscreen() {
        if (customView == null) {
            return;
        }

        rootLayout.removeView(customView);
        customView = null;

        if (customViewCallback != null) {
            customViewCallback.onCustomViewHidden();
            customViewCallback = null;
        }

        sidebar.setVisibility(View.VISIBLE);
        webView.requestFocus();
    }

    // =========================================================
    // D-PAD NAVIGATION
    // =========================================================

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        int action = event.getAction();

        // DPAD LEFT: Double-tap logic to access sidebar
        // This ensures single-taps still navigate left inside the website.
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT && !sidebar.hasFocus() && customView == null) {
            if (action == KeyEvent.ACTION_DOWN) {
                long currentTime = System.currentTimeMillis();

                // If clicked twice within 400 milliseconds, jump to sidebar
                if (currentTime - lastLeftPressTime < 400) {
                    sidebar.setVisibility(View.VISIBLE);
                    if (sidebar.getChildCount() > 0) {
                        sidebar.getChildAt(0).requestFocus();
                    }
                    lastLeftPressTime = 0; // Reset
                    return true; // Consume event completely
                } else {
                    lastLeftPressTime = currentTime;
                }
            }
            // Allow event to continue to WebView for normal site navigation
        }

        // Handle normal back functionality on ACTION_DOWN to prevent ghost trigger bugs
        if (action == KeyEvent.ACTION_DOWN) {
            if (keyCode == KeyEvent.KEYCODE_BACK) {

                // 1. Exit fullscreen video first
                if (customView != null) {
                    exitFullscreen();
                    return true;
                }

                // 2. If sidebar is focused, just return focus to the website instead of exiting the app
                if (sidebar.hasFocus()) {
                    webView.requestFocus();
                    return true;
                }

                // 3. Navigate browser history
                if (webView != null && webView.canGoBack()) {
                    webView.goBack();
                    return true;
                }
            }
        }

        return super.dispatchKeyEvent(event);
    }

    // =========================================================
    // ACTIVITY DESTROY
    // =========================================================

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
        }
        super.onDestroy();
    }
}
