package com.h.browser.ui;

import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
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
import com.h.browser.userscript.UserScripts;

/** 用户脚本全屏编辑器：避免弹窗过小、被键盘遮挡，支持保存/复制/粘贴替换。 */
public class ScriptEditorActivity extends AppCompatActivity {

    private static final int MAX_CHARS = 200000;

    private String scriptId;
    private EditText editor;
    private TextView countView;
    private String original = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyMonet(this);
        scriptId = getIntent().getStringExtra("id");
        original = UserScripts.readSource(scriptId);
        UserScripts.Script meta = UserScripts.preview(original);
        meta.installUrl = UserScripts.installUrl(scriptId);

        LinearLayout root = Ui.screen(this);
        // 编辑页需要键盘不遮挡输入区：底部内边距取「导航栏 / 键盘」的较大值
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
        root.addView(Ui.topBar(this, meta.name, save));

        LinearLayout head = Ui.column(this);
        head.setPadding(Ui.dp(this, 26), Ui.dp(this, 4), Ui.dp(this, 26), Ui.dp(this, 8));
        head.addView(Ui.text(this, metaSummary(meta), 12, R.color.on_surface_variant));
        root.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        editor = new EditText(this);
        editor.setText(original);
        editor.setHint("在这里写脚本，保存后按匹配站点注入");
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
        footer.addView(action("详情", v -> showInfo(meta)));
        footer.addView(action("复制", v -> copyAll()));
        footer.addView(action("粘贴", v -> replaceFromClipboard()));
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
                updateCount();
            }
        });
        updateCount();
        editor.setSelection(0);
        Ui.enterTransition(this);
    }

    private TextView action(String label, View.OnClickListener listener) {
        TextView view = Ui.text(this, label, 13, R.color.primary);
        view.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        view.setBackground(Ui.ripple(this));
        view.setOnClickListener(listener);
        return view;
    }

    private String metaSummary(UserScripts.Script meta) {
        // 没写 @version 的脚本不显示「v?」，直接省略版本段
        boolean hasVersion = meta.version != null && !meta.version.isEmpty();
        int sites = meta.matches.size() + meta.includes.size();
        return (hasVersion ? "v" + meta.version + " · " : "")
                + (sites == 0 ? "全部站点" : sites + " 条匹配规则")
                + " · " + ("document-start".equals(meta.runAt) ? "页面加载前" : "页面加载后");
    }

    private void updateCount() {
        if (countView == null || editor == null) {
            return;
        }
        int length = editor.getText().length();
        countView.setText(length + " / " + MAX_CHARS);
        countView.setTextColor(Ui.color(this, length > MAX_CHARS
                ? R.color.error : R.color.on_surface_variant));
    }

    private void save() {
        String source = editor.getText().toString();
        if (!source.contains("==UserScript==") || !source.contains("==/UserScript==")) {
            toast("缺少 UserScript 元数据，未保存");
            return;
        }
        if (source.length() > MAX_CHARS) {
            toast("源码超过 200000 字符，未保存");
            return;
        }
        try {
            UserScripts.writeSource(scriptId, source);
            original = source;
            setResult(RESULT_OK);
            toast("已保存，重新加载页面后生效");
            finish();
        } catch (Throwable t) {
            toast("保存失败");
        }
    }

    private void copyAll() {
        ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager == null) {
            return;
        }
        manager.setPrimaryClip(android.content.ClipData.newPlainText("userscript",
                editor.getText().toString()));
        toast("已复制源码");
    }

    private void replaceFromClipboard() {
        ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        String source = "";
        if (manager != null && manager.getPrimaryClip() != null
                && manager.getPrimaryClip().getItemCount() > 0) {
            CharSequence text = manager.getPrimaryClip().getItemAt(0).coerceToText(this);
            source = text == null ? "" : text.toString();
        }
        if (!source.contains("==UserScript==")) {
            toast("剪贴板里没有用户脚本");
            return;
        }
        final String value = source;
        new MaterialAlertDialogBuilder(this)
                .setTitle("用剪贴板内容替换")
                .setMessage("当前编辑内容会被覆盖，且不会自动保存。")
                .setPositiveButton("替换", (d, w) -> editor.setText(value))
                .setNegativeButton("取消", null)
                .show();
    }

    private void showInfo(UserScripts.Script meta) {
        StringBuilder sb = new StringBuilder();
        sb.append("名称：").append(meta.name).append('\n');
        sb.append("版本：").append(meta.version.isEmpty() ? "未知" : meta.version).append('\n');
        if (!meta.description.isEmpty()) {
            sb.append("说明：").append(meta.description).append('\n');
        }
        if (!meta.installUrl.isEmpty()) {
            sb.append("来源：").append(meta.installUrl).append('\n');
        }
        if (!meta.matches.isEmpty()) {
            sb.append("匹配：").append(android.text.TextUtils.join("、", meta.matches)).append('\n');
        }
        if (!meta.requires.isEmpty()) {
            sb.append("依赖：").append(android.text.TextUtils.join("、", meta.requires));
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("脚本详情")
                .setMessage(sb.toString().trim())
                .setPositiveButton("好", null)
                .show();
    }

    private void toast(String message) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        if (editor != null && !editor.getText().toString().equals(original)) {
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
