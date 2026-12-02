package com.h.browser.tts;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import com.h.browser.R;
import com.h.browser.core.BrowserActivity;
import com.h.browser.data.Prefs;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 分段朗读：按段落/句号切成不超过 300 字的片段依次入队，
 * 通知栏提供上一段、暂停/继续、停止，暂停后从当前段继续。
 */
public class ReadAloudService extends Service {

    public static final String ACTION_STOP = "com.h.browser.tts.STOP";
    public static final String ACTION_PAUSE = "com.h.browser.tts.PAUSE";
    public static final String ACTION_RESUME = "com.h.browser.tts.RESUME";
    public static final String ACTION_PREV = "com.h.browser.tts.PREV";

    private static final String CHANNEL = "read_aloud";
    private static final int NOTIFICATION_ID = 42;
    private static final int MAX_CHARS = 30000;
    private static final int SEGMENT_CHARS = 300;

    private TextToSpeech tts;
    private boolean ready;
    private final List<String> segments = new ArrayList<>();
    private int index;
    private boolean paused;

    public static void start(Context context, String text) {
        try {
            Intent intent = new Intent(context, ReadAloudService.class);
            intent.putExtra("text", text);
            context.startService(intent);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_PAUSE.equals(action)) {
            paused = true;
            if (tts != null) {
                tts.stop();
            }
            notifyState();
            return START_NOT_STICKY;
        }
        if (ACTION_RESUME.equals(action)) {
            if (!segments.isEmpty()) {
                paused = false;
                speakFrom(index);
                notifyState();
            }
            return START_NOT_STICKY;
        }
        if (ACTION_PREV.equals(action)) {
            if (!segments.isEmpty()) {
                index = Math.max(0, index - 1);
                paused = false;
                speakFrom(index);
                notifyState();
            }
            return START_NOT_STICKY;
        }
        String text = intent == null ? null : intent.getStringExtra("text");
        if (text == null || text.trim().isEmpty()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        segments.clear();
        segments.addAll(split(text.length() > MAX_CHARS ? text.substring(0, MAX_CHARS) : text));
        index = 0;
        paused = false;
        if (segments.isEmpty()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startForeground(NOTIFICATION_ID, buildNotification());
        ensureTts();
        return START_NOT_STICKY;
    }

    private static List<String> split(String text) {
        List<String> result = new ArrayList<>();
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        StringBuilder buffer = new StringBuilder();
        for (String paragraph : normalized.split("\n+")) {
            String line = paragraph.trim();
            if (line.isEmpty()) {
                continue;
            }
            for (String sentence : line.split("(?<=[。！？!?；;])")) {
                String part = sentence.trim();
                if (part.isEmpty()) {
                    continue;
                }
                while (part.length() > SEGMENT_CHARS) {
                    buffer.append(part, 0, SEGMENT_CHARS);
                    result.add(buffer.toString());
                    buffer.setLength(0);
                    part = part.substring(SEGMENT_CHARS);
                }
                if (buffer.length() + part.length() > SEGMENT_CHARS) {
                    result.add(buffer.toString());
                    buffer.setLength(0);
                }
                buffer.append(part);
            }
            if (buffer.length() > 0) {
                result.add(buffer.toString());
                buffer.setLength(0);
            }
        }
        if (buffer.length() > 0) {
            result.add(buffer.toString());
        }
        return result;
    }

    private PendingIntent serviceIntent(int requestCode, String action) {
        Intent intent = new Intent(this, ReadAloudService.class).setAction(action);
        return PendingIntent.getService(this, requestCode, intent,
                Build.VERSION.SDK_INT >= 23
                        ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                        : PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private Notification buildNotification() {
        PendingIntent stopIntent = serviceIntent(1, ACTION_STOP);
        PendingIntent prevIntent = serviceIntent(3, ACTION_PREV);
        PendingIntent pauseIntent = serviceIntent(4, paused ? ACTION_RESUME : ACTION_PAUSE);
        Intent open = new Intent(this, BrowserActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openIntent = PendingIntent.getActivity(this, 2, open,
                Build.VERSION.SDK_INT >= 23
                        ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                        : PendingIntent.FLAG_UPDATE_CURRENT);
        if (Build.VERSION.SDK_INT >= 26) {
            return Builder26.build(this, openIntent, prevIntent, pauseIntent, stopIntent,
                    title(), subtitle());
        }
        Notification.Builder builder = new Notification.Builder(this);
        builder.setSmallIcon(R.drawable.ic_tts)
                .setContentTitle(title())
                .setContentText(subtitle())
                .setContentIntent(openIntent)
                .setOngoing(true)
                .addAction(0, "上一段", prevIntent)
                .addAction(0, paused ? "继续" : "暂停", pauseIntent)
                .addAction(0, "停止", stopIntent)
                .setPriority(Notification.PRIORITY_LOW);
        return builder.build();
    }

    private String title() {
        if (paused) {
            return "朗读已暂停";
        }
        if (segments.isEmpty()) {
            return "正在朗读";
        }
        return "正在朗读 " + Math.min(index + 1, segments.size()) + "/" + segments.size();
    }

    private String subtitle() {
        return "氢 · 点击返回浏览器";
    }

    private void notifyState() {
        try {
            NotificationManager manager = (NotificationManager)
                    getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) {
                manager.notify(NOTIFICATION_ID, buildNotification());
            }
        } catch (Throwable ignored) {
        }
        if (segments.isEmpty()) {
            stopSelf();
        }
    }

    private static final class Builder26 {
        static Notification build(ReadAloudService service, PendingIntent openIntent,
                                  PendingIntent prevIntent, PendingIntent pauseIntent,
                                  PendingIntent stopIntent, String title, String subtitle) {
            NotificationManager manager = (NotificationManager)
                    service.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) {
                NotificationChannel channel = new NotificationChannel(CHANNEL,
                        service.getString(R.string.channel_read_aloud),
                        NotificationManager.IMPORTANCE_LOW);
                channel.setShowBadge(false);
                manager.createNotificationChannel(channel);
            }
            Notification.Builder builder = new Notification.Builder(service, CHANNEL);
            builder.setSmallIcon(R.drawable.ic_tts)
                    .setContentTitle(title)
                    .setContentText(subtitle)
                    .setContentIntent(openIntent)
                    .setOngoing(true)
                    .addAction(0, "上一段", prevIntent)
                    .addAction(0, service.paused ? "继续" : "暂停", pauseIntent)
                    .addAction(0, "停止", stopIntent);
            return builder.build();
        }
    }

    private void ensureTts() {
        if (tts != null) {
            if (ready) {
                speakFrom(index);
            }
            return;
        }
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                ready = true;
                tts.setSpeechRate(Prefs.ttsSpeed());
                if (tts.isLanguageAvailable(Locale.CHINA) >= TextToSpeech.LANG_AVAILABLE) {
                    tts.setLanguage(Locale.CHINA);
                }
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override
                    public void onStart(String utteranceId) {
                    }

                    @Override
                    public void onDone(String utteranceId) {
                        int done = parseId(utteranceId);
                        if (done < 0) {
                            return;
                        }
                        index = Math.max(index, done + 1);
                        if (index >= segments.size()) {
                            stopSelf();
                            return;
                        }
                        notifyState();
                    }

                    @Override
                    public void onError(String utteranceId) {
                        stopSelf();
                    }
                });
                speakFrom(index);
            } else {
                android.widget.Toast.makeText(this, "系统缺少可用的语音引擎",
                        android.widget.Toast.LENGTH_SHORT).show();
                stopSelf();
            }
        });
    }

    private static int parseId(String id) {
        try {
            return id != null && id.startsWith("seg:") ? Integer.parseInt(id.substring(4)) : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    private void speakFrom(int from) {
        if (tts == null || !ready || segments.isEmpty() || paused) {
            return;
        }
        tts.stop();
        for (int i = Math.max(0, from); i < segments.size(); i++) {
            int queue = i == from ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD;
            if (Build.VERSION.SDK_INT >= 21) {
                tts.speak(segments.get(i), queue, null, "seg:" + i);
            } else {
                tts.speak(segments.get(i), queue, null);
            }
        }
    }

    @Override
    public void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        ready = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
