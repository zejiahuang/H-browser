package com.h.browser.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.h.browser.R;
import com.h.browser.theme.ThemePack;
import com.h.browser.theme.ThemeStore;
import com.h.browser.userscript.CustomTheme;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** 主题包全屏编辑器：CSS / JS 切换、字数统计、导入导出，保存后回到浏览器刷新生效。 */
public class ThemeEditorActivity extends AppCompatActivity {

    private static final int REQ_IMPORT = 4101;
    private static final int REQ_EXPORT = 4102;

    private String packId;
    private boolean local;
    private ThemePack pack;
    private String cssText = "";
    private String jsText = "";
    private String originCss = "";
    private String originJs = "";
    private int mode;

    private EditText editor;
    private TextView countView;
    private TextView cssTab;
    private TextView jsTab;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyMonet(this);
        packId = getIntent().getStringExtra("id");
        local = packId == null || "local".equals(packId);
        if (local) {
            packId = "local";
            cssText = CustomTheme.css();
            jsText = CustomTheme.js();
        } else {
            pack = ThemeStore.load(packId);
            if (pack == null) {
                toast("主题包不存在");
                finish();
                return;
            }
            cssText = ThemeStore.css(packId);
            jsText = ThemeStore.js(packId);
        }
        originCss = cssText;
        originJs = jsText;

        LinearLayout root = Ui.screen(this);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            int bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
            int ime = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            v.setPadding(0, insets.getInsets(WindowInsetsCompat.Type.systemBars()).top,
                    0, Math.max(bars, ime));
            return insets;
        });
        TextView save = Ui.text(this, "保存", 14, R.color.primary);
        save.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        save.setBackground(Ui.ripple(this));
        save.setOnClickListener(v -> save());
        root.addView(Ui.topBar(this, local ? "自定义 CSS / JS" : pack.name, save));

        LinearLayout head = Ui.column(this);
        head.setPadding(Ui.dp(this, 26), Ui.dp(this, 4), Ui.dp(this, 26), Ui.dp(this, 8));
        head.addView(Ui.text(this, summary(), 12, R.color.on_surface_variant));
        root.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(buildTabs(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        editor = new EditText(this);
        editor.setText(cssText);
        editor.setHint("在这里写 CSS，例如 img { filter: invert(1); }");
        editor.setHintTextColor(Ui.color(this, R.color.on_surface_variant));
        editor.setTextSize(13);
        editor.setTypeface(Typeface.MONOSPACE);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setBackground(null);
        editor.setPadding(Ui.dp(this, 26), Ui.dp(this, 8), Ui.dp(this, 26), Ui.dp(this, 24));
        editor.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setSingleLine(false);
        editor.setHorizontallyScrolling(false);
        editor.setVerticalScrollBarEnabled(true);
        root.addView(editor, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout footer = Ui.row(this);
        footer.setPadding(Ui.dp(this, 26), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        countView = Ui.text(this, "", 12, R.color.on_surface_variant);
        footer.addView(countView, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        footer.addView(action("导入", v -> importFile()));
        footer.addView(action("导出", v -> exportFile()));
        root.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        editor.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (mode == 0) {
                    cssText = s.toString();
                } else {
                    jsText = s.toString();
                }
                updateCount();
            }
        });
        updateCount();
        editor.setSelection(0);
        Ui.enterTransition(this);
    }

    private String summary() {
        if (local) {
            return "本机 · 全部站点 · 页面加载后";
        }
        String run = "start".equals(pack.runAt) ? "页面加载前" : "页面加载后";
        return pack.versionLabel() + " · " + pack.authorLabel() + " · "
                + pack.scopeLabel() + " · " + run;
    }

    private LinearLayout buildTabs() {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 26), 0, Ui.dp(this, 26), Ui.dp(this, 6));
        cssTab = tabView("CSS");
        jsTab = tabView("JS");
        cssTab.setOnClickListener(v -> switchMode(0));
        jsTab.setOnClickListener(v -> switchMode(1));
        row.addView(cssTab, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams jsParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        jsParams.setMarginStart(Ui.dp(this, 8));
        row.addView(jsTab, jsParams);
        applyTabStyle();
        return row;
    }

    private TextView tabView(String label) {
        TextView view = Ui.text(this, label, 14, R.color.on_surface_variant);
        view.setGravity(Gravity.CENTER);
        view.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
        view.setBackground(Ui.ripple(this));
        return view;
    }

    private void applyTabStyle() {
        if (cssTab == null || jsTab == null) {
            return;
        }
        styleTab(cssTab, mode == 0);
        styleTab(jsTab, mode == 1);
    }

    private void styleTab(TextView view, boolean selected) {
        view.setTextColor(selected ? Ui.color(this, R.color.primary)
                : Ui.color(this, R.color.on_surface_variant));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(selected ? Ui.color(this, R.color.surface_container) : 0x00000000);
        bg.setCornerRadius(Ui.dp(this, 16));
        view.setBackground(bg);
    }

    private void switchMode(int next) {
        if (next == mode) {
            return;
        }
        mode = next;
        editor.setText(mode == 0 ? cssText : jsText);
        editor.setHint(mode == 0 ? "在这里写 CSS，例如 img { filter: invert(1); }"
                : "在这里写 JS，保存后在页面加载后执行");
        editor.setSelection(0);
        applyTabStyle();
        updateCount();
    }

    private TextView action(String label, View.OnClickListener listener) {
        TextView view = Ui.text(this, label, 13, R.color.primary);
        view.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        view.setBackground(Ui.ripple(this));
        view.setOnClickListener(listener);
        return view;
    }

    private void updateCount() {
        if (countView == null || editor == null) {
            return;
        }
        int length = editor.getText().length();
        countView.setText(length + " / " + ThemeStore.MAX_CHARS);
        countView.setTextColor(Ui.color(this, length > ThemeStore.MAX_CHARS
                ? R.color.error : R.color.on_surface_variant));
    }

    private void save() {
        if (cssText.length() > ThemeStore.MAX_CHARS || jsText.length() > ThemeStore.MAX_CHARS) {
            toast("内容过长（上限 " + ThemeStore.MAX_CHARS + " 字符）");
            return;
        }
        if (local) {
            CustomTheme.setCss(cssText);
            CustomTheme.setJs(jsText);
            // 借用同一个 generation 让浏览器返回时自动刷新当前网页
            ThemeStore.bumpGeneration();
        } else {
            ThemeStore.writeCss(packId, cssText);
            ThemeStore.writeJs(packId, jsText);
            ThemeStore.bumpGeneration();
        }
        originCss = cssText;
        originJs = jsText;
        setResult(RESULT_OK);
        toast("已保存，返回浏览器后自动刷新");
        finish();
    }

    private void importFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "text/css", "text/javascript", "application/javascript", "text/plain"
        });
        try {
            startActivityForResult(intent, REQ_IMPORT);
        } catch (Throwable t) {
            toast("无法打开文件选择器");
        }
    }

    private void exportFile() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        // 用真实 MIME 让系统保留 .css / .js 扩展名（text/plain 会被追加 .txt）
        intent.setType(mode == 0 ? "text/css" : "text/javascript");
        intent.putExtra(Intent.EXTRA_TITLE, mode == 0 ? "theme.css" : "theme.js");
        try {
            startActivityForResult(intent, REQ_EXPORT);
        } catch (Throwable t) {
            toast("无法打开保存位置选择器");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQ_IMPORT) {
            new Thread(() -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) {
                        throw new IllegalStateException("无法读取文件");
                    }
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buffer = new byte[8192];
                    int n;
                    while ((n = in.read(buffer)) > 0) {
                        if (out.size() + n > ThemeStore.MAX_CHARS * 4) {
                            throw new IllegalStateException("文件过大");
                        }
                        out.write(buffer, 0, n);
                    }
                    String text = new String(out.toByteArray(), StandardCharsets.UTF_8);
                    if (text.length() > ThemeStore.MAX_CHARS) {
                        throw new IllegalStateException("内容超过 " + ThemeStore.MAX_CHARS + " 字符");
                    }
                    runOnUiThread(() -> {
                        editor.setText(text);
                        editor.setSelection(0);
                        toast("已导入当前标签页，记得保存");
                    });
                } catch (Throwable t) {
                    runOnUiThread(() -> toast(t.getMessage() == null ? "导入失败" : t.getMessage()));
                }
            }).start();
        } else if (requestCode == REQ_EXPORT) {
            final String text = mode == 0 ? cssText : jsText;
            new Thread(() -> {
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    if (out == null) {
                        throw new IllegalStateException("无法写入文件");
                    }
                    out.write(text.getBytes(StandardCharsets.UTF_8));
                    runOnUiThread(() -> toast("已导出到所选位置"));
                } catch (Throwable t) {
                    runOnUiThread(() -> toast("导出失败"));
                }
            }).start();
        }
    }

    private void toast(String message) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        if (!cssText.equals(originCss) || !jsText.equals(originJs)) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("放弃修改？")
                    .setMessage("未保存的修改会丢失。")
                    .setPositiveButton("放弃", (d, w) -> {
                        setResult(RESULT_CANCELED);
                        super.onBackPressed();
                    })
                    .setNegativeButton("继续编辑", null)
                    .show();
            return;
        }
        super.onBackPressed();
    }
}
