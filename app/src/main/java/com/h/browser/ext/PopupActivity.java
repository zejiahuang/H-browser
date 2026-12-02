package com.h.browser.ext;

import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import com.h.browser.ui.Ui;

import java.io.File;
import java.util.Collections;

public class PopupActivity extends AppCompatActivity {

    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent intent = getIntent();
        String id = intent == null ? "" : intent.getStringExtra("ext_id");
        boolean popup = intent == null || intent.getBooleanExtra("popup", true);
        Extension ext = ExtensionManager.get(this, id);
        if (ext == null) {
            finish();
            return;
        }
        String page = popup ? ext.popup : ext.options;
        if (page == null || page.isEmpty()) {
            finish();
            return;
        }
        String base = "https://appassets.androidplatform.net/ext/" + ext.id + "/";

        LinearLayout root = Ui.screen(this);
        root.addView(Ui.topBar(this, ext.name));

        web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/ext/" + ext.id + "/",
                        new WebViewAssetLoader.InternalStoragePathHandler(this,
                                new File(ext.dir)))
                .build();
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view,
                                                              WebResourceRequest request) {
                return loader.shouldInterceptRequest(request.getUrl());
            }
        });
        web.addJavascriptInterface(new ExtensionBridge(this), "HChrome");
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            try {
                WebViewCompat.addDocumentStartJavaScript(web,
                        "window.chrome=window.chrome||{};" + ExtensionManager.runtime(ext),
                        Collections.singleton("*"));
            } catch (Throwable ignored) {
            }
        }
        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        web.loadUrl(base + page);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
