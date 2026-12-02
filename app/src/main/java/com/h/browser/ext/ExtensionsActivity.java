package com.h.browser.ext;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.h.browser.R;
import com.h.browser.ui.Ui;

import java.util.List;

public class ExtensionsActivity extends AppCompatActivity {

    private static final int REQ_ZIP = 2201;
    private LinearLayout content;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.screen(this);
        root.addView(Ui.topBar(this, "扩展"));
        ScrollView scroll = new ScrollView(this);
        content = Ui.column(this);
        content.setPadding(0, 0, 0, Ui.dp(this, 32));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        Ui.enterTransition(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        fill();
    }

    private void fill() {
        content.removeAllViews();
        content.addView(Ui.section(this, "已安装"));
        List<Extension> extensions = ExtensionManager.list(this);
        if (extensions.isEmpty()) {
            TextView empty = Ui.text(this,
                    "还没有扩展。扩展是可选的页面增强包，支持 content scripts 与 popup。",
                    Ui.ROW_SUB, R.color.on_surface_variant);
            empty.setPadding(Ui.dp(this, 26), Ui.dp(this, 10), Ui.dp(this, 26), Ui.dp(this, 8));
            content.addView(empty);
        } else {
            for (Extension ext : extensions) {
                String summary = "v" + (ext.version.isEmpty() ? "?" : ext.version)
                        + " · " + ext.contentScripts.size() + " 个内容脚本 · "
                        + (ext.enabled ? "已启用" : "已停用");
                Ui.addRow(content, Ui.item(this, ext.name, summary, () -> actions(ext)));
            }
        }
        content.addView(Ui.section(this, "安装"));
        Ui.addRow(content, Ui.item(this, "安装扩展（.zip）",
                "选择包含 manifest.json 的扩展压缩包", this::pickZip));
    }

    private void actions(Extension ext) {
        java.util.List<String> labels = new java.util.ArrayList<>();
        java.util.List<Runnable> runs = new java.util.ArrayList<>();
        labels.add(ext.enabled ? "停用" : "启用");
        runs.add(() -> {
            ExtensionManager.setEnabled(this, ext.id, !ext.enabled);
            fill();
        });
        if (ext.popup != null && !ext.popup.isEmpty()) {
            labels.add("打开弹窗");
            runs.add(() -> openPopup(ext));
        }
        if (ext.options != null && !ext.options.isEmpty()) {
            labels.add("打开设置页");
            runs.add(() -> openOptions(ext));
        }
        labels.add("卸载");
        runs.add(() -> new MaterialAlertDialogBuilder(this)
                .setTitle("卸载 " + ext.name)
                .setMessage("扩展数据会一并删除，确定吗？")
                .setPositiveButton("卸载", (d, w) -> {
                    ExtensionManager.uninstall(this, ext.id);
                    fill();
                })
                .setNegativeButton("取消", null)
                .show());
        new MaterialAlertDialogBuilder(this)
                .setTitle(ext.name)
                .setItems(labels.toArray(new String[0]), (d, which) -> runs.get(which).run())
                .setNegativeButton("关闭", null)
                .show();
    }

    private void openPopup(Extension ext) {
        Intent intent = new Intent(this, PopupActivity.class);
        intent.putExtra("ext_id", ext.id);
        intent.putExtra("popup", true);
        startActivity(intent);
    }

    private void openOptions(Extension ext) {
        Intent intent = new Intent(this, PopupActivity.class);
        intent.putExtra("ext_id", ext.id);
        intent.putExtra("popup", false);
        startActivity(intent);
    }

    private void pickZip() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,
                new String[]{"application/zip", "application/x-zip-compressed", "*/*"});
        try {
            startActivityForResult(intent, REQ_ZIP);
        } catch (Throwable t) {
            Toast.makeText(this, "没有可用的文件选择器", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_ZIP || resultCode != Activity.RESULT_OK || data == null) {
            return;
        }
        final Uri uri = data.getData();
        if (uri == null) {
            return;
        }
        Toast.makeText(this, "正在安装…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String error = null;
            String name = null;
            try {
                Extension ext = ExtensionManager.install(getApplicationContext(), uri);
                name = ext == null ? null : ext.name;
            } catch (Throwable t) {
                error = t.getMessage();
            }
            final String message = error;
            final String installed = name;
            runOnUiThread(() -> {
                if (message == null) {
                    Toast.makeText(this, "已安装：" + installed, Toast.LENGTH_SHORT).show();
                    fill();
                } else {
                    Toast.makeText(this, "安装失败：" + message, Toast.LENGTH_LONG).show();
                }
            });
        }, "ext-install").start();
    }
}
