package com.h.browser.download;

import android.app.DownloadManager;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.h.browser.R;
import com.h.browser.pdf.PdfActivity;
import com.h.browser.ui.Ui;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class DownloadActivity extends AppCompatActivity {

    private LinearLayout content;
    private TextView editButton;
    private boolean editing;
    private boolean hasItems;
    private boolean hasRunning;
    private final android.os.Handler handler = new android.os.Handler(
            android.os.Looper.getMainLooper());
    /** 有任务在下载时定时刷新进度。 */
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            if (isFinishing()) {
                return;
            }
            fill();
            if (hasRunning) {
                handler.postDelayed(this, 1500);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.screen(this);
        root.addView(Ui.topBar(this, "下载"));
        ScrollView scroll = new ScrollView(this);
        content = Ui.column(this);
        content.setPadding(0, 0, 0, Ui.dp(this, 32));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        // 底部操作条：与 Via 下载页一致，左侧「新建」，右侧「编辑」
        View divider = new View(this);
        divider.setBackgroundColor(Ui.color(this, R.color.outline_variant));
        root.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 1) / 2)));
        LinearLayout bottom = Ui.row(this);
        bottom.setMinimumHeight(Ui.dp(this, 48));
        bottom.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        bottom.addView(action("新建", this::newDownloadDialog));
        LinearLayout.LayoutParams spacer = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bottom.addView(new View(this), spacer);
        editButton = action("编辑", this::toggleEdit);
        bottom.addView(editButton);
        root.addView(bottom, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));
        Ui.enterTransition(this);
    }

    private TextView action(String label, Runnable run) {
        TextView view = Ui.text(this, label, 15, R.color.on_surface_variant);
        view.setGravity(android.view.Gravity.CENTER);
        view.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        view.setOnClickListener(v -> run.run());
        view.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 48)));
        return view;
    }

    private void toggleEdit() {
        if (!hasItems) {
            return;
        }
        editing = !editing;
        editButton.setText(editing ? "完成" : "编辑");
        fill();
    }

    private void newDownloadDialog() {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("输入下载链接");
        input.setSingleLine(true);
        int pad = Ui.dp(this, 20);
        input.setPadding(pad, pad, pad, pad);
        new MaterialAlertDialogBuilder(this)
                .setTitle("新建下载")
                .setView(input)
                .setNegativeButton("取消", null)
                .setPositiveButton("下载", (d, w) -> {
                    String url = input.getText().toString().trim();
                    if (!url.isEmpty()) {
                        Downloader.enqueue(this, url, null, null, null);
                    }
                })
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        fill();
        if (hasRunning) {
            handler.postDelayed(refresh, 1500);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refresh);
    }

    private void fill() {
        content.removeAllViews();
        hasItems = false;
        hasRunning = false;
        DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        long[] ids = Downloader.ids(this);
        if (manager == null || ids.length == 0) {
            empty();
            return;
        }
        DownloadManager.Query query = new DownloadManager.Query().setFilterById(ids);
        Cursor cursor = null;
        try {
            cursor = manager.query(query);
            if (cursor == null || !cursor.moveToFirst()) {
                empty();
                return;
            }
            boolean hasCompleted = false;
            do {
                int status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                if (status == DownloadManager.STATUS_SUCCESSFUL) {
                    hasCompleted = true;
                    break;
                }
            } while (cursor.moveToNext());
            cursor.moveToFirst();
            if (hasCompleted) {
                content.addView(Ui.section(this, "操作"));
                LinearLayout clear = Ui.item(this, "清空已完成记录",
                        "只移除记录，不删除已下载文件", () -> clearCompleted(manager, ids));
                Ui.addRow(content, clear);
            }
            content.addView(Ui.section(this, "下载任务"));
            do {
                final long id = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));
                String title = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE));
                int status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                long done = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                long total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                String localUri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI));
                String mime = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE));
                String summary = statusText(status);
                if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PAUSED
                        || status == DownloadManager.STATUS_PENDING) {
                    hasRunning = true;
                }
                if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PAUSED) {
                    if (total > 0) {
                        summary += " · " + (done * 100 / total) + "%";
                    } else {
                        summary += " · " + (done / 1024) + " KB";
                    }
                } else if (status == DownloadManager.STATUS_SUCCESSFUL) {
                    summary += " · 点击打开";
                }
                final String fTitle = title;
                final int fStatus = status;
                final String fLocalUri = localUri;
                final String fMime = mime;
                LinearLayout item = Ui.item(this, title, summary, () -> {
                    if (fStatus == DownloadManager.STATUS_SUCCESSFUL) {
                        open(fLocalUri, fMime);
                    } else {
                        Toast.makeText(this, "文件尚未下载完成", Toast.LENGTH_SHORT).show();
                    }
                });
                item.setOnLongClickListener(v -> {
                    showActions(id, fTitle, fStatus, fLocalUri, fMime);
                    return true;
                });
                if (editing) {
                    TextView del = Ui.text(this, "\u00d7", 18, R.color.on_surface_variant);
                    del.setGravity(android.view.Gravity.CENTER);
                    del.setOnClickListener(v -> {
                        try {
                            if (manager != null) {
                                manager.remove(id);
                            }
                        } catch (Throwable ignored) {
                        }
                        Downloader.forget(this, id);
                        fill();
                    });
                    item.addView(del, new LinearLayout.LayoutParams(
                            Ui.dp(this, 40), Ui.dp(this, 48)));
                }
                Ui.addRow(content, item);
                hasItems = true;
            } while (cursor.moveToNext());
        } catch (Throwable t) {
            empty();
        } finally {
            if (cursor != null) {
                cursor.close();
            }
            updateEditState();
        }
    }

    /** 空列表时「编辑」不可用，与 Via 的灰色禁用态一致。 */
    private void updateEditState() {
        if (editButton == null) {
            return;
        }
        editButton.setEnabled(hasItems);
        editButton.setAlpha(hasItems ? 0.9f : 0.38f);
        if (!hasItems) {
            editing = false;
            editButton.setText("编辑");
        }
    }

    private void showActions(final long id, final String title, final int status,
                             final String localUri, final String mime) {
        final DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        List<String> labels = new ArrayList<>();
        List<Runnable> runs = new ArrayList<>();
        if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING) {
            if (Build.VERSION.SDK_INT >= 24) {
                labels.add("暂停");
                runs.add(() -> Downloader.pause(this, id));
            }
            labels.add("取消并删除");
            runs.add(() -> {
                try {
                    if (manager != null) {
                        manager.remove(id);
                    }
                } catch (Throwable ignored) {
                }
                Downloader.forget(this, id);
                fill();
            });
        } else if (status == DownloadManager.STATUS_PAUSED) {
            if (Build.VERSION.SDK_INT >= 24) {
                labels.add("继续");
                runs.add(() -> Downloader.resume(this, id));
            }
            labels.add("取消并删除");
            runs.add(() -> {
                try {
                    if (manager != null) {
                        manager.remove(id);
                    }
                } catch (Throwable ignored) {
                }
                Downloader.forget(this, id);
                fill();
            });
        } else if (status == DownloadManager.STATUS_SUCCESSFUL) {
            labels.add("打开");
            runs.add(() -> open(localUri, mime));
            labels.add("分享");
            runs.add(() -> share(localUri, mime, false));
            if (mime != null && mime.contains("android.package-archive")) {
                labels.add("安装");
                runs.add(() -> share(localUri, mime, true));
            }
            labels.add("删除记录（保留文件）");
            runs.add(() -> {
                Downloader.forget(this, id);
                fill();
            });
        } else {
            labels.add("重试");
            runs.add(() -> {
                long newId = Downloader.retry(this, id);
                if (newId > 0) {
                    Downloader.forget(this, id);
                    fill();
                } else {
                    Toast.makeText(this, "重试失败", Toast.LENGTH_SHORT).show();
                }
            });
            labels.add("删除记录");
            runs.add(() -> {
                try {
                    if (manager != null) {
                        manager.remove(id);
                    }
                } catch (Throwable ignored) {
                }
                Downloader.forget(this, id);
                fill();
            });
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setItems(labels.toArray(new String[0]), (d, which) -> runs.get(which).run())
                .setNegativeButton("取消", null)
                .show();
    }

    private void clearCompleted(DownloadManager manager, long[] ids) {
        if (manager == null || ids.length == 0) {
            return;
        }
        Cursor cursor = null;
        try {
            cursor = manager.query(new DownloadManager.Query().setFilterById(ids));
            if (cursor == null) {
                return;
            }
            while (cursor.moveToNext()) {
                int status = cursor.getInt(cursor.getColumnIndexOrThrow(
                        DownloadManager.COLUMN_STATUS));
                if (status == DownloadManager.STATUS_SUCCESSFUL) {
                    Downloader.forget(this, cursor.getLong(cursor.getColumnIndexOrThrow(
                            DownloadManager.COLUMN_ID)));
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        fill();
    }

    private void share(String localUri, String mime, boolean install) {
        if (localUri == null) {
            return;
        }
        try {
            Uri uri = Uri.parse(localUri);
            if (!"content".equals(uri.getScheme())) {
                File file = new File(uri.getPath());
                uri = FileProvider.getUriForFile(this, getPackageName() + ".files", file);
            }
            Intent intent = new Intent(install ? Intent.ACTION_VIEW : Intent.ACTION_SEND);
            intent.setDataAndType(uri, mime == null ? "*/*" : mime);
            if (!install) {
                intent.putExtra(Intent.EXTRA_STREAM, uri);
            }
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(this, "没有可处理该文件的应用", Toast.LENGTH_SHORT).show();
        }
    }

    private void empty() {
        content.removeAllViews();
        hasItems = false;
        updateEditState();
        // Via 下载页空状态：一个居中的颜文字
        TextView view = Ui.text(this, "¯\\_(ツ)_/¯", 15, R.color.on_surface_variant);
        view.setGravity(android.view.Gravity.CENTER);
        int pad = (int) (getResources().getDisplayMetrics().heightPixels * 0.40f);
        view.setPadding(Ui.dp(this, 32), pad, Ui.dp(this, 32), 0);
        content.addView(view);
    }

    private void open(String localUri, String mime) {
        if (localUri == null) {
            return;
        }
        try {
            Uri uri = Uri.parse(localUri);
            if ("application/pdf".equals(mime)) {
                Intent pdf = new Intent(this, PdfActivity.class);
                pdf.setData(uri);
                startActivity(pdf);
                return;
            }
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, mime == null ? "*/*" : mime);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(this, "没有可打开该文件的应用", Toast.LENGTH_SHORT).show();
        }
    }

    private String statusText(int status) {
        switch (status) {
            case DownloadManager.STATUS_PENDING:
                return "等待中";
            case DownloadManager.STATUS_RUNNING:
                return "下载中";
            case DownloadManager.STATUS_PAUSED:
                return "已暂停";
            case DownloadManager.STATUS_SUCCESSFUL:
                return "已完成";
            case DownloadManager.STATUS_FAILED:
                return "失败";
            default:
                return "未知";
        }
    }
}
