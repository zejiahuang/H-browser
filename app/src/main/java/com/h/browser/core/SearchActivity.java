package com.h.browser.core;

import android.app.SearchManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageButton;

import com.h.browser.R;
import com.h.browser.data.Prefs;
import com.h.browser.ui.Ui;

/** 搜索页：与设置页同一套顶栏与圆角输入框。 */
public class SearchActivity extends AppCompatActivity {

    private EditText input;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Prefs.init(this);
        Ui.applyMonet(this);
        LinearLayout root = Ui.screen(this);
        root.addView(Ui.topBar(this, "搜索"));

        LinearLayout body = Ui.column(this);
        body.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout row = Ui.row(this);
        input = Ui.field(this, "搜索或输入网址");
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_GO);
        row.addView(input, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        AppCompatImageButton go = new AppCompatImageButton(this);
        go.setImageResource(R.drawable.ic_search);
        go.setColorFilter(Ui.color(this, R.color.primary));
        go.setContentDescription("搜索");
        go.setBackground(Ui.ripple(this));
        int pad = Ui.dp(this, 10);
        go.setPadding(pad, pad, pad, pad);
        go.setOnClickListener(v -> submit());
        LinearLayout.LayoutParams goParams = new LinearLayout.LayoutParams(
                Ui.dp(this, 44), Ui.dp(this, 44));
        goParams.setMarginStart(Ui.dp(this, 8));
        row.addView(go, goParams);
        body.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        String query = getIntent().getStringExtra(SearchManager.QUERY);
        if (query != null) {
            input.setText(query);
        }
        input.setOnEditorActionListener((v, actionId, event) -> {
            submit();
            return true;
        });
        input.requestFocus();
        Ui.enterTransition(this);
    }

    private void submit() {
        String query = input.getText().toString().trim();
        if (query.isEmpty()) {
            return;
        }
        Intent intent = new Intent(this, BrowserActivity.class);
        intent.putExtra("url", UrlUtils.toUrl(query));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }
}
