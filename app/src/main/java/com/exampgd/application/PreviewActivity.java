package com.exampgd.application;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.Toast;

public class PreviewActivity extends Activity {

    private WebView mWebView;
    private Button mBtnBack;
    private Button mBtnDevice;
    private Button mBtnRefresh;
    private String mHtmlContent;
    private int mDeviceMode = 0;
    // 0=自适应, 1=手机(375px), 2=平板(768px), 3=桌面(1024px)
    private String[] mDeviceLabels;
    private static final int[] DEVICE_WIDTHS = {0, 375, 768, 1024};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_preview);

        // 从资源加载设备标签（支持语言切换）
        mDeviceLabels = new String[]{
            getString(R.string.btn_device_adaptive),
            getString(R.string.btn_device_phone),
            getString(R.string.btn_device_tablet),
            getString(R.string.btn_device_desktop)
        };

        mWebView = findViewById(R.id.preview_webview);
        mBtnBack = findViewById(R.id.btn_back);
        mBtnDevice = findViewById(R.id.btn_device);
        mBtnRefresh = findViewById(R.id.btn_refresh);

        // 缓存 HTML 内容
        mHtmlContent = getIntent().getStringExtra("html_content");
        if (mHtmlContent == null) mHtmlContent = "";

        // 配置 WebView
        WebSettings settings = mWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setDefaultTextEncodingName("UTF-8");
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);

        // 拦截内部跳转
        mWebView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url != null && (url.startsWith("about:") || url.startsWith("data:"))) {
                    return false;
                }
                return true;
            }

            @Override
            public void onReceivedError(WebView view, int errorCode,
                                        String description, String failingUrl) {
                view.loadUrl("about:blank");
            }
        });

        // 加载 HTML
        loadContent();

        // 返回按钮
        mBtnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        // 设备适配切换按钮
        mBtnDevice.setText(mDeviceLabels[0]);
        mBtnDevice.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mDeviceMode = (mDeviceMode + 1) % DEVICE_WIDTHS.length;
                mBtnDevice.setText(mDeviceLabels[mDeviceMode]);
                applyDeviceScale();
                loadContent();
            }
        });

        // 刷新按钮
        mBtnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadContent();
                Toast.makeText(PreviewActivity.this,
                    getString(R.string.toast_refreshed), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applyDeviceScale() {
        if (mDeviceMode == 0) {
            // 自适应：恢复默认
            mWebView.getSettings().setLoadWithOverviewMode(true);
            mWebView.getSettings().setUseWideViewPort(true);
            mWebView.setInitialScale(0);
        } else {
            int widthDp = DEVICE_WIDTHS[mDeviceMode];
            float density = getResources().getDisplayMetrics().density;
            int widthPx = (int) (widthDp * density);

            mWebView.getSettings().setLoadWithOverviewMode(true);
            mWebView.getSettings().setUseWideViewPort(true);
            int finalScale = computeScale(widthPx);
            if (finalScale > 0) {
                mWebView.setInitialScale(finalScale);
            }
        }
    }

    private int computeScale(int targetWidthPx) {
        int webWidth = mWebView.getWidth();
        if (webWidth <= 0) {
            webWidth = getResources().getDisplayMetrics().widthPixels;
        }
        if (webWidth <= 0) return 0;
        return (int) (targetWidthPx * 100f / webWidth);
    }

    private void loadContent() {
        if (!mHtmlContent.isEmpty()) {
            mWebView.loadDataWithBaseURL("about:blank", mHtmlContent, "text/html", "UTF-8", null);
        }
    }

    @Override
    public void onBackPressed() {
        finish();
    }
}
