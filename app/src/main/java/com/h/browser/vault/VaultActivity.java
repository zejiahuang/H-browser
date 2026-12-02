package com.h.browser.vault;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.h.browser.R;
import com.h.browser.ui.Ui;

import java.util.ArrayList;
import java.util.List;

public class VaultActivity extends AppCompatActivity {

    private static final int REQ_EXPORT_CSV = 4101;
    private static final int REQ_IMPORT_CSV = 4102;
    /** 生物识别或设备锁屏密码任一即可。 */
    private static final int AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_WEAK
            | BiometricManager.Authenticators.DEVICE_CREDENTIAL;

    private LinearLayout content;
    private final List<VaultStore.Entry> entries = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean fillMode;
    private boolean verified;
    private boolean authenticating;
    private String fillUrl = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        fillMode = getIntent().getBooleanExtra("fill", false);
        String url = getIntent().getStringExtra("url");
        fillUrl = url == null ? "" : url;
        LinearLayout root = Ui.screen(this);
        root.addView(Ui.topBar(this, fillMode ? "选择账号" : "密码库"));
        ScrollView scroll = new ScrollView(this);
        content = Ui.column(this);
        content.setPadding(0, 0, 0, Ui.dp(this, 32));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        Ui.enterTransition(this);

        // 验证通过前不解密，避免密码库内容在未授权时就进入内存
        content.addView(Ui.item(this, "正在验证…", "需要生物识别或设备验证后才能查看", null));
        authenticate();
    }

    private void authenticate() {
        BiometricManager manager = BiometricManager.from(this);
        int can = manager.canAuthenticate(AUTHENTICATORS);
        if (can != BiometricManager.BIOMETRIC_SUCCESS) {
            // 设备没有可用的锁屏/生物识别时不能明文放行，否则密码库等于裸奔
            content.removeAllViews();
            content.addView(Ui.item(this, "无法解锁密码库",
                    "设备还没有设置锁屏密码，请先在系统设置里设置后再回来", null));
            Toast.makeText(this, "未解锁密码库", Toast.LENGTH_SHORT).show();
            return;
        }
        authenticating = true;
        BiometricPrompt prompt = new BiometricPrompt(this,
                ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                        authenticating = false;
                        verified = true;
                        entries.clear();
                        entries.addAll(VaultStore.load(VaultActivity.this));
                        showList();
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, CharSequence errString) {
                        authenticating = false;
                        Toast.makeText(VaultActivity.this, "未解锁密码库", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });
        // 用设备验证兜底：没有指纹也能用锁屏密码进，避免"没指纹就看不了"
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("解锁密码库")
                .setSubtitle("验证后查看或填充保存的账号")
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build();
        prompt.authenticate(info);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations() && verified && !authenticating && !fillMode) {
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void showList() {
        content.removeAllViews();
        if (fillMode) {
            sortForSite();
        }
        if (entries.isEmpty()) {
            content.addView(Ui.section(this, fillMode ? "匹配本页" : "已保存"));
            Ui.addRow(content, Ui.item(this, "还没有保存的账号",
                    "点击添加，数据仅保存在本机", () -> edit(null)));
        } else {
            content.addView(Ui.section(this, fillMode ? "匹配本页" : "已保存"));
            for (int i = 0; i < entries.size(); i++) {
                final int index = i;
                final VaultStore.Entry entry = entries.get(i);
                String title = entry.title.isEmpty()
                        ? (entry.url.isEmpty() ? entry.user : entry.url) : entry.title;
                LinearLayout row = Ui.item(this, title,
                        entry.url.isEmpty() ? entry.user : entry.user + " · " + entry.url,
                        () -> {
                    if (fillMode) {
                        Intent data = new Intent();
                        data.putExtra("username", entry.user);
                        data.putExtra("password", entry.pass);
                        setResult(Activity.RESULT_OK, data);
                        finish();
                    } else {
                        edit(entry);
                    }
                });
                row.setOnLongClickListener(v -> {
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(title)
                            .setItems(new String[]{"复制密码", "删除账号"}, (d, which) -> {
                                if (which == 0) {
                                    copyPassword(entry.pass);
                                } else {
                                    confirmDelete(index, title);
                                }
                            })
                            .setNegativeButton("取消", null)
                            .show();
                    return true;
                });
                Ui.addRow(content, row);
            }
        }
        if (!fillMode) {
            content.addView(Ui.section(this, "管理"));
            Ui.addRow(content, Ui.item(this, "添加账号", "AES-GCM + 系统密钥库加密", () -> edit(null)));
            Ui.addRow(content, Ui.item(this, "从 CSV 导入", "列：name,url,username,password",
                    this::importCsv));
            Ui.addRow(content, Ui.item(this, "导出为 CSV", "明文导出，请妥善保存", this::exportCsv));
        }
    }

    /** 填充列表按当前站点排序，同 host 优先。 */
    private void sortForSite() {
        final String host = hostOf(fillUrl);
        if (host.isEmpty()) {
            return;
        }
        java.util.Collections.sort(entries, (a, b) -> {
            boolean ma = hostOf(a.url).equals(host);
            boolean mb = hostOf(b.url).equals(host);
            if (ma == mb) {
                return 0;
            }
            return ma ? -1 : 1;
        });
    }

    private static String hostOf(String url) {
        if (url == null) {
            return "";
        }
        try {
            String host = android.net.Uri.parse(url).getHost();
            return host == null ? "" : host.toLowerCase(java.util.Locale.US);
        } catch (Throwable t) {
            return "";
        }
    }

    private void exportCsv() {
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("text/csv");
            intent.putExtra(Intent.EXTRA_TITLE, "h-passwords.csv");
            startActivityForResult(intent, REQ_EXPORT_CSV);
        } catch (Throwable t) {
            Toast.makeText(this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
        }
    }

    private void importCsv() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQ_IMPORT_CSV);
        } catch (Throwable t) {
            Toast.makeText(this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        android.net.Uri uri = data.getData();
        if (requestCode == REQ_EXPORT_CSV) {
            writeCsv(uri);
        } else if (requestCode == REQ_IMPORT_CSV) {
            readCsv(uri);
        }
    }

    private void writeCsv(final android.net.Uri uri) {
        new Thread(() -> {
            try {
                StringBuilder sb = new StringBuilder("name,url,username,password\n");
                for (VaultStore.Entry entry : entries) {
                    sb.append(csv(entry.title)).append(',').append(csv(entry.url)).append(',')
                            .append(csv(entry.user)).append(',').append(csv(entry.pass))
                            .append('\n');
                }
                java.io.OutputStream out = getContentResolver().openOutputStream(uri);
                if (out == null) {
                    throw new IllegalStateException("无法写入");
                }
                out.write(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                out.close();
                runOnUiThread(() -> Toast.makeText(this, "已导出 " + entries.size() + " 个账号",
                        Toast.LENGTH_SHORT).show());
            } catch (Throwable t) {
                runOnUiThread(() -> Toast.makeText(this, "导出失败：" + t.getMessage(),
                        Toast.LENGTH_LONG).show());
            }
        }, "vault-csv-export").start();
    }

    private void readCsv(final android.net.Uri uri) {
        new Thread(() -> {
            try {
                java.io.InputStream in = getContentResolver().openInputStream(uri);
                java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int n;
                while ((n = in.read(chunk)) > 0) {
                    buffer.write(chunk, 0, n);
                }
                in.close();
                final List<VaultStore.Entry> parsed = parseCsv(
                        new String(buffer.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));
                runOnUiThread(() -> confirmImport(parsed));
            } catch (Throwable t) {
                runOnUiThread(() -> Toast.makeText(this, "读取失败：" + t.getMessage(),
                        Toast.LENGTH_LONG).show());
            }
        }, "vault-csv-import").start();
    }

    private void confirmImport(final List<VaultStore.Entry> parsed) {
        if (parsed.isEmpty()) {
            Toast.makeText(this, "文件里没有可导入的账号", Toast.LENGTH_SHORT).show();
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("导入 " + parsed.size() + " 个账号")
                .setMessage("相同地址与用户名的条目会被覆盖，其余追加。导入后仅保存在本机。")
                .setPositiveButton("导入", (d, w) -> {
                    merge(parsed);
                    persist();
                    showList();
                    Toast.makeText(this, "已导入", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void merge(List<VaultStore.Entry> parsed) {
        for (VaultStore.Entry incoming : parsed) {
            VaultStore.Entry same = null;
            for (VaultStore.Entry existing : entries) {
                if (existing.user.equals(incoming.user)
                        && hostOf(existing.url).equals(hostOf(incoming.url))
                        && !hostOf(incoming.url).isEmpty()) {
                    same = existing;
                    break;
                }
            }
            if (same != null) {
                same.title = incoming.title;
                same.pass = incoming.pass;
                if (!incoming.url.isEmpty()) {
                    same.url = incoming.url;
                }
            } else {
                entries.add(incoming);
            }
        }
    }

    private static String csv(String value) {
        String text = value == null ? "" : value;
        if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    private static List<VaultStore.Entry> parseCsv(String text) {
        List<VaultStore.Entry> result = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < normalized.length() && normalized.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (c == '\n') {
                row.add(field.toString());
                field.setLength(0);
                addRow(result, row);
                row = new ArrayList<>();
            } else {
                field.append(c);
            }
        }
        row.add(field.toString());
        addRow(result, row);
        return result;
    }

    private static void addRow(List<VaultStore.Entry> result, List<String> row) {
        if (row.size() < 4) {
            return;
        }
        String name = row.get(0).trim();
        String url = row.get(1).trim();
        String user = row.get(2).trim();
        String pass = row.get(3);
        if (user.isEmpty() && pass.isEmpty()) {
            return;
        }
        if ("name".equalsIgnoreCase(name) && "url".equalsIgnoreCase(url)) {
            return;
        }
        VaultStore.Entry entry = new VaultStore.Entry();
        entry.title = name;
        entry.url = url;
        entry.user = user;
        entry.pass = pass;
        result.add(entry);
    }

    private void copyPassword(String value) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard == null) {
            return;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("密码", value));
        Toast.makeText(this, "密码已复制，30 秒后自动清除", Toast.LENGTH_SHORT).show();
        handler.postDelayed(() -> {
            try {
                ClipData clip = clipboard.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) {
                    CharSequence text = clip.getItemAt(0).coerceToText(this);
                    if (value.contentEquals(text)) {
                        clipboard.setPrimaryClip(ClipData.newPlainText("", ""));
                    }
                }
            } catch (Throwable ignored) {
            }
        }, 30000);
    }

    private void confirmDelete(final int index, String title) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("删除账号")
                .setMessage(title)
                .setPositiveButton("删除", (d, w) -> {
                    if (index >= 0 && index < entries.size()) {
                        entries.remove(index);
                        persist();
                        showList();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void edit(final VaultStore.Entry existing) {
        LinearLayout wrapper = Ui.column(this);
        int pad = Ui.dp(this, 20);
        wrapper.setPadding(pad, Ui.dp(this, 8), pad, 0);
        final EditText title = Ui.input(this, "名称，如 GitHub");
        final EditText site = Ui.input(this, "网址，如 https://github.com");
        final EditText user = Ui.input(this, "用户名 / 邮箱");
        final EditText pass = Ui.input(this, "密码");
        pass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pass.setTransformationMethod(PasswordTransformationMethod.getInstance());
        if (existing != null) {
            title.setText(existing.title);
            site.setText(existing.url);
            user.setText(existing.user);
            pass.setText(existing.pass);
        }
        wrapper.addView(title);
        wrapper.addView(site);
        wrapper.addView(user);
        wrapper.addView(pass);
        new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "添加账号" : "编辑账号")
                .setView(wrapper)
                .setPositiveButton("保存", (d, w) -> {
                    VaultStore.Entry entry = existing == null ? new VaultStore.Entry() : existing;
                    entry.title = title.getText().toString().trim();
                    entry.url = site.getText().toString().trim();
                    entry.user = user.getText().toString().trim();
                    entry.pass = pass.getText().toString();
                    if (existing == null) {
                        entries.add(entry);
                    }
                    persist();
                    showList();
                    Toast.makeText(VaultActivity.this, "已保存", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void persist() {
        try {
            VaultStore.save(this, entries);
        } catch (Throwable t) {
            Toast.makeText(this, "保存失败：" + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
