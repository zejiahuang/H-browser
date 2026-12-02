package com.h.browser.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.QRCodeWriter;
import com.h.browser.R;

import java.util.EnumMap;
import java.util.Map;

/** 当前网址的二维码：本地生成，不联网、不需要权限。 */
public final class QrDialog {

    private QrDialog() {
    }

    public static void show(Activity activity, String url, String title) {
        if (activity == null || url == null || url.isEmpty()) {
            return;
        }
        LinearLayout box = Ui.column(activity);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 12), Ui.dp(activity, 20), 0);
        Bitmap bitmap = encode(url, 480);
        if (bitmap != null) {
            ImageView image = new ImageView(activity);
            image.setImageBitmap(bitmap);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            box.addView(image, new LinearLayout.LayoutParams(
                    Ui.dp(activity, 208), Ui.dp(activity, 208)));
        }
        TextView label = Ui.text(activity, url, 12, R.color.on_surface_variant);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(false);
        label.setPadding(0, Ui.dp(activity, 10), 0, 0);
        box.addView(label, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        new MaterialAlertDialogBuilder(activity)
                .setTitle(title == null || title.isEmpty() ? "分享二维码" : title)
                .setView(box)
                .setPositiveButton("复制网址", (d, w) -> {
                    ClipboardManager manager =
                            (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (manager != null) {
                        manager.setPrimaryClip(ClipData.newPlainText("link", url));
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private static Bitmap encode(String url, int size) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, 1);
            com.google.zxing.common.BitMatrix matrix = new QRCodeWriter()
                    .encode(url, BarcodeFormat.QR_CODE, size, size, hints);
            int width = matrix.getWidth();
            int height = matrix.getHeight();
            int[] pixels = new int[width * height];
            for (int y = 0; y < height; y++) {
                int offset = y * width;
                for (int x = 0; x < width; x++) {
                    pixels[offset + x] = matrix.get(x, y) ? Color.BLACK : Color.WHITE;
                }
            }
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
            return bitmap;
        } catch (Throwable t) {
            return null;
        }
    }
}
