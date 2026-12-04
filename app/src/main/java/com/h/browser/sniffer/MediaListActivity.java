package com.h.browser.sniffer;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.h.browser.R;
import com.h.browser.core.BrowserActivity;
import com.h.browser.download.Downloader;
import com.h.browser.ui.Ui;
import com.h.browser.ui.UndoBar;

import java.util.List;

public class MediaListActivity extends AppCompatActivity {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_VIDEO = 1;
    private static final int FILTER_AUDIO = 2;

    private LinearLayout content;
    private int filter = FILTER_ALL;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.screen(this);
        root.addView(Ui.topBar(this, "资源嗅探"));
        ScrollView scroll = new ScrollView(this);
        content = Ui.column(this);
        content.setPadding(0, 0, 0, Ui.dp(this, 32));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        fill();
        Ui.enterTransition(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        fill();
    }

    private void fill() {
        content.removeAllViews();
        List<String> all = MediaSniffer.list();
        content.addView(Ui.sectionMuted(this, "筛选"));
        LinearLayout filters = Ui.row(this);
        filters.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 6));
        String[] labels = {"全部", "视频", "音频"};
        for (int i = 0; i < labels.length; i++) {
            final int value = i;
            // 与 Via 顶栏页签同款：当前项黑色、其余灰色，只有按下时才有底色
            TextView chip = Ui.text(this, labels[i], 16,
                    i == filter ? R.color.on_surface : R.color.on_surface_variant);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
            chip.setBackground(Ui.ripple(this));
            chip.setOnClickListener(v -> {
                filter = value;
                fill();
            });
            filters.addView(chip, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        content.addView(filters);
        List<String> urls = new java.util.ArrayList<>();
        for (String url : all) {
            if (filter == FILTER_ALL
                    || (filter == FILTER_VIDEO && !isAudio(url))
                    || (filter == FILTER_AUDIO && isAudio(url))) {
                urls.add(url);
            }
        }
        // 没有地址时这两行点了也没有意义，置灰并去掉箭头，避免出现「可点但无反馈」的假入口
        LinearLayout copyRow = Ui.item(this, "复制全部",
                urls.size() + " / " + all.size() + " 个媒体地址",
                urls.isEmpty() ? null : () -> copyAll(urls));
        content.addView(Ui.sectionMuted(this, "操作"));
        Ui.addRow(content, copyRow);
        LinearLayout clearRow = Ui.item(this, "清空列表", all.size() + " 个媒体地址",
                all.isEmpty() ? null : () -> {
                    final List<String> before = new java.util.ArrayList<>(all);
                    MediaSniffer.clear();
                    fill();
                    UndoBar.show(this, "已清空媒体列表", "撤销", () -> {
                        for (String url : before) {
                            MediaSniffer.add(url);
                        }
                        fill();
                    });
                });
        Ui.addRow(content, clearRow);
        if (urls.isEmpty()) {
            copyRow.setAlpha(0.45f);
        }
        if (all.isEmpty()) {
            clearRow.setAlpha(0.45f);
        }
        content.addView(Ui.sectionMuted(this, "结果"));
        if (urls.isEmpty()) {
            TextView empty = Ui.text(this, all.isEmpty()
                            ? "当前页面没有发现音视频。播放网页中的媒体后，地址会出现在这里。"
                            : "当前筛选下没有媒体，切换到「全部」看看。",
                    Ui.ROW_SUB, R.color.on_surface_variant);
            empty.setGravity(android.view.Gravity.CENTER);
            empty.setPadding(Ui.dp(this, 32), Ui.dp(this, 64), Ui.dp(this, 32), Ui.dp(this, 8));
            content.addView(empty);
            return;
        }
        for (int i = 0; i < urls.size(); i++) {
            final String url = urls.get(i);
            String name = url;
            int slash = url.lastIndexOf('/');
            if (slash >= 0 && slash + 1 < url.length()) {
                name = url.substring(slash + 1);
                int question = name.indexOf('?');
                if (question > 0) {
                    name = name.substring(0, question);
                }
            }
            LinearLayout item = Ui.item(this, name, url, () -> play(url));
            final String label = name;
            item.setOnLongClickListener(v -> {
                String[] actions = {"下载", "在浏览器播放", "播放（系统）", "复制链接"};
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setTitle(isHls(url) ? label + "（HLS 建议用系统播放器）" : label)
                        .setItems(actions, (dialog, which) -> {
                            if (which == 0) {
                                Downloader.enqueue(this, url, null, null, null);
                            } else if (which == 1) {
                                play(url);
                            } else if (which == 2) {
                                playExternal(url);
                            } else {
                                ClipboardManager manager = (ClipboardManager)
                                        getSystemService(Context.CLIPBOARD_SERVICE);
                                if (manager != null) {
                                    manager.setPrimaryClip(ClipData.newPlainText("media", url));
                                    Toast.makeText(this, "已复制 " + label,
                                            Toast.LENGTH_SHORT).show();
                                }
                            }
                        })
                        .show();
                return true;
            });
            content.addView(item);
        }
    }

    private void copyAll(List<String> urls) {
        if (urls.isEmpty()) {
            Toast.makeText(this, "没有可复制的地址", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (String url : urls) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(url);
        }
        ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager != null) {
            manager.setPrimaryClip(ClipData.newPlainText("media", sb.toString()));
            Toast.makeText(this, "已复制 " + urls.size() + " 个地址", Toast.LENGTH_SHORT).show();
        }
    }

    private static boolean isHls(String url) {
        String path = url == null ? "" : url.toLowerCase(java.util.Locale.US);
        return path.contains(".m3u8");
    }

    private static boolean isAudio(String url) {
        String path = url == null ? "" : url.toLowerCase(java.util.Locale.US);
        int question = path.indexOf('?');
        if (question >= 0) {
            path = path.substring(0, question);
        }
        return path.endsWith(".mp3") || path.endsWith(".m4a") || path.endsWith(".aac")
                || path.endsWith(".ogg") || path.endsWith(".oga") || path.endsWith(".opus")
                || path.endsWith(".flac") || path.endsWith(".wav");
    }

    private void play(String url) {
        Intent intent = new Intent(this, BrowserActivity.class);
        intent.putExtra("url", url);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
    }

    private void playExternal(String url) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(android.net.Uri.parse(url), guessMime(url));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "没有可播放此格式的应用", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "无法交给系统播放", Toast.LENGTH_SHORT).show();
        }
    }

    private static String guessMime(String url) {
        String path = url == null ? "" : url.toLowerCase(java.util.Locale.US);
        int question = path.indexOf('?');
        if (question >= 0) {
            path = path.substring(0, question);
        }
        if (path.endsWith(".m3u8")) return "application/x-mpegURL";
        if (path.endsWith(".mpd")) return "application/dash+xml";
        if (path.endsWith(".mp4") || path.endsWith(".m4v")) return "video/mp4";
        if (path.endsWith(".webm")) return "video/webm";
        if (path.endsWith(".mkv")) return "video/x-matroska";
        if (path.endsWith(".ts")) return "video/mp2t";
        if (path.endsWith(".mov")) return "video/quicktime";
        if (path.endsWith(".avi")) return "video/x-msvideo";
        if (path.endsWith(".flv")) return "video/x-flv";
        if (path.endsWith(".mp3")) return "audio/mpeg";
        if (path.endsWith(".m4a")) return "audio/mp4";
        if (path.endsWith(".aac")) return "audio/aac";
        if (path.endsWith(".ogg") || path.endsWith(".oga")) return "audio/ogg";
        if (path.endsWith(".opus")) return "audio/opus";
        if (path.endsWith(".flac")) return "audio/flac";
        if (path.endsWith(".wav")) return "audio/wav";
        return "video/*";
    }
}
