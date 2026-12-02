package com.h.browser.ai;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageButton;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.h.browser.R;
import com.h.browser.data.Prefs;
import com.h.browser.ui.SettingsActivity;
import com.h.browser.ui.Ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class AiChatActivity extends AppCompatActivity {

    private static final int MAX_ROUNDS = 20;

    private TextView transcript;
    private EditText input;
    private AppCompatImageButton send;
    private ScrollView scroll;
    private TextView contextToggle;
    private TextView retryButton;
    private final List<String[]> turns = new ArrayList<>();
    private final JSONArray messages = new JSONArray();
    private AiClient.Handle handle;
    private boolean streaming;
    private boolean contextAdded;
    private boolean includeContext;
    private String lastQuestion = "";
    private String pageText = "";
    private String pageUrl = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.screen(this);
        contextToggle = Ui.text(this, "带入本页", 14, R.color.on_surface);
        contextToggle.setGravity(Gravity.CENTER);
        contextToggle.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        contextToggle.setBackground(Ui.ripple(this));
        contextToggle.setOnClickListener(v -> {
            includeContext = !includeContext;
            updateContextToggle();
        });
        retryButton = Ui.text(this, "重试", 14, R.color.on_surface);
        retryButton.setGravity(Gravity.CENTER);
        retryButton.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        retryButton.setBackground(Ui.ripple(this));
        retryButton.setOnClickListener(v -> retryLast());
        // 还没有提问时「重试」点了没有任何反馈，先隐藏，提交后再出现
        retryButton.setVisibility(View.GONE);
        root.addView(Ui.topBar(this, "AI 助手", contextToggle, retryButton));

        scroll = new ScrollView(this);
        transcript = Ui.text(this, "", 15, R.color.on_surface);
        transcript.setPadding(Ui.dp(this, 26), Ui.dp(this, 8), Ui.dp(this, 26), Ui.dp(this, 16));
        scroll.addView(transcript);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 10));
        input = Ui.input(this, "向 AI 提问…");
        input.setSingleLine(false);
        input.setMaxLines(4);
        bar.addView(input, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        send = new AppCompatImageButton(this);
        send.setImageResource(R.drawable.ic_forward);
        send.setImageTintList(android.content.res.ColorStateList.valueOf(
                Ui.color(this, R.color.primary)));
        send.setContentDescription("发送");
        send.setBackground(Ui.ripple(this));
        send.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        send.setOnClickListener(v -> {
            if (streaming) {
                stop();
            } else {
                submit();
            }
        });
        bar.addView(send, new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48)));
        root.addView(bar);

        pageText = getIntent().getStringExtra("text");
        pageUrl = getIntent().getStringExtra("url");
        if (pageText == null) {
            pageText = "";
        }
        if (pageUrl == null) {
            pageUrl = "";
        }
        // 有本页正文时默认带上，与开场白「可以总结当前页面」保持一致；没有正文就没有可带的内容
        includeContext = !pageText.isEmpty();
        contextToggle.setVisibility(includeContext ? View.VISIBLE : View.GONE);
        updateContextToggle();
        append("AI", includeContext
                ? "你好，我是氢浏览器的 AI 助手。可以总结当前页面、解释选中内容或回答你的问题。"
                : "你好，我是氢浏览器的 AI 助手。当前页面没有可读取的正文，直接提问即可。");
        input.requestFocus();
    }

    private void updateContextToggle() {
        contextToggle.setText(includeContext ? "已带入本页" : "带入本页");
        contextToggle.setTextColor(includeContext
                ? Ui.color(this, R.color.primary) : Ui.color(this, R.color.on_surface));
    }

    private void append(String who, String text) {
        turns.add(new String[]{who, text});
        renderAll();
    }

    private void renderAll() {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int i = 0; i < turns.size(); i++) {
            if (i > 0) {
                sb.append("\n\n");
            }
            sb.append(turns.get(i)[0]).append("：");
            sb.append("AI".equals(turns.get(i)[0])
                    ? markdown(turns.get(i)[1]) : turns.get(i)[1]);
        }
        transcript.setText(sb);
        scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
    }

    private static CharSequence markdown(String text) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        String[] lines = text.split("\n", -1);
        boolean code = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.trim().startsWith("```")) {
                code = !code;
                continue;
            }
            if (code) {
                int start = out.length();
                out.append(line).append('\n');
                out.setSpan(new BackgroundColorSpan(0x22888888), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new TypefaceSpan("monospace"), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                continue;
            }
            String trimmed = line.trim();
            if (trimmed.matches("^#{1,6}\\s+.*")) {
                String heading = trimmed.replaceFirst("^#{1,6}\\s+", "");
                int start = out.length();
                out.append(heading);
                out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                String body = trimmed.matches("^[-*+]\\s+.*")
                        ? "• " + trimmed.substring(2) : line;
                out.append(inline(body));
            }
            if (i < lines.length - 1) {
                out.append('\n');
            }
        }
        return out;
    }

    private static CharSequence inline(String text) {
        SpannableStringBuilder sb = new SpannableStringBuilder(text);
        applyPair(sb, "**", new StyleSpan(Typeface.BOLD));
        applyPair(sb, "`", new TypefaceSpan("monospace"));
        int index = 0;
        while (true) {
            int open = sb.toString().indexOf('[', index);
            if (open < 0) {
                break;
            }
            int close = sb.toString().indexOf(']', open);
            int end = close < 0 ? -1 : sb.toString().indexOf(')', close);
            if (close < 0 || end < 0) {
                break;
            }
            String label = sb.subSequence(open + 1, close).toString();
            int start = open;
            sb.replace(end, end + 1, "");
            sb.replace(close, close + 1, "");
            sb.replace(open, open + 1, "");
            int labelEnd = start + label.length();
            sb.setSpan(new ForegroundColorSpan(0xFF4FD8E4), start, labelEnd,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            index = labelEnd;
        }
        return sb;
    }

    private static void applyPair(SpannableStringBuilder sb, String marker, Object span) {
        while (true) {
            String value = sb.toString();
            int open = value.indexOf(marker);
            if (open < 0) {
                return;
            }
            int close = value.indexOf(marker, open + marker.length());
            if (close < 0) {
                return;
            }
            sb.delete(close, close + marker.length());
            sb.delete(open, open + marker.length());
            sb.setSpan(span, open, close - marker.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private void stop() {
        if (handle != null) {
            handle.cancel();
            handle = null;
        }
        streaming = false;
        setSendMode(false);
        append("系统", "已停止");
    }

    private void setSendMode(boolean streaming) {
        this.streaming = streaming;
        send.setImageResource(streaming ? R.drawable.ic_close : R.drawable.ic_forward);
        send.setContentDescription(streaming ? "停止" : "发送");
        send.setEnabled(true);
    }

    private void retryLast() {
        if (streaming || lastQuestion.isEmpty()) {
            return;
        }
        // 末尾可能有「系统/已停止」与半截 AI 回复，先清掉，再删掉那条提问，避免重发后重复
        while (!turns.isEmpty() && !"你".equals(turns.get(turns.size() - 1)[0])) {
            turns.remove(turns.size() - 1);
        }
        if (!turns.isEmpty()) {
            turns.remove(turns.size() - 1);
        }
        if (messages.length() > 0) {
            messages.remove(messages.length() - 1);
        }
        input.setText(lastQuestion);
        submit();
    }

    private void submit() {
        if (streaming) {
            return;
        }
        final String question = input.getText().toString().trim();
        if (question.isEmpty()) {
            return;
        }
        if (Prefs.aiBase().isEmpty()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("未配置 AI 接口")
                    .setMessage("请先在设置中填写 OpenAI 兼容接口地址与 API Key。")
                    .setPositiveButton("去设置", (d, w) -> {
                        startActivity(new android.content.Intent(this, SettingsActivity.class));
                        finish();
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }
        lastQuestion = question;
        retryButton.setVisibility(View.VISIBLE);
        input.setText("");
        String content = question;
        if (includeContext && !contextAdded && !pageText.isEmpty()) {
            String clipped = pageText.length() > 6000 ? pageText.substring(0, 6000) : pageText;
            content = "网页地址：" + pageUrl + "\n网页内容：\n" + clipped
                    + "\n\n用户问题：" + question;
            contextAdded = true;
        }
        try {
            messages.put(new JSONObject().put("role", "user").put("content", content));
            while (messages.length() > MAX_ROUNDS * 2) {
                messages.remove(0);
            }
        } catch (Throwable ignored) {
        }
        append("你", question);
        final int turnIndex = turns.size();
        turns.add(new String[]{"AI", ""});
        setSendMode(true);
        handle = AiClient.stream(Prefs.aiBase(), Prefs.aiKey(), Prefs.aiModel(),
                "你是氢浏览器内置助手。回答简洁、准确，优先使用中文，可使用 Markdown。",
                messages, new AiClient.Listener() {
                    @Override
                    public void onDelta(final String text) {
                        runOnUiThread(() -> {
                            String current = turns.get(turnIndex)[1];
                            turns.set(turnIndex, new String[]{"AI", current + text});
                            if (turns.get(turnIndex)[1].length() > 400) {
                                transcript.setText(plain());
                                scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
                            } else {
                                renderAll();
                            }
                        });
                    }

                    @Override
                    public void onDone() {
                        runOnUiThread(() -> {
                            handle = null;
                            setSendMode(false);
                            renderAll();
                            try {
                                messages.put(new JSONObject().put("role", "assistant")
                                        .put("content", turns.get(turnIndex)[1]));
                            } catch (Throwable ignored) {
                            }
                        });
                    }

                    @Override
                    public void onError(final String message) {
                        runOnUiThread(() -> {
                            handle = null;
                            setSendMode(false);
                            turns.set(turnIndex, new String[]{"AI", friendlyError(message)});
                            renderAll();
                        });
                    }
                });
    }

    private String plain() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < turns.size(); i++) {
            if (i > 0) {
                sb.append("\n\n");
            }
            sb.append(turns.get(i)[0]).append("：").append(turns.get(i)[1]);
        }
        return sb.toString();
    }

    private static String friendlyError(String message) {
        String lower = message == null ? "" : message.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("401") || lower.contains("403") || lower.contains("key")) {
            return "鉴权失败：请检查 API Key 是否正确。（" + message + "）";
        }
        if (lower.contains("timeout") || lower.contains("timed out")) {
            return "请求超时：网络较慢或服务无响应，请重试。（" + message + "）";
        }
        if (lower.contains("unknownhost") || lower.contains("connect")
                || lower.contains("network")) {
            return "网络不可用：请检查网络或接口地址。（" + message + "）";
        }
        return "请求失败：" + message;
    }
}
