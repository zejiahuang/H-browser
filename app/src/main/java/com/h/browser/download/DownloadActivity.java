package com.h.browser.download;

import android.app.DownloadManager;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.screen(this);
        root.addView(Ui.topBar(this, "下载管理"));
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
                Ui.addRow(content, item);
            } while (cursor.moveToNext());
        } catch (Throwable t) {
            empty();
        } finally {
            if (cursor != null) {
                cursor.close();
            }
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
        TextView view = Ui.text(this, "还没有下载任务。长按网页中的链接或媒体即可下载。",
                Ui.ROW_SUB, R.color.on_surface_variant);
        view.setPadding(Ui.dp(this, 26), Ui.dp(this, 16), Ui.dp(this, 26), 0);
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
