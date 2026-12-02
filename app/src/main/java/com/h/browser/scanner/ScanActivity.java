package com.h.browser.scanner;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.hardware.Camera;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.common.HybridBinarizer;

import java.util.EnumMap;
import java.util.Map;

public class ScanActivity extends Activity implements SurfaceHolder.Callback, Camera.PreviewCallback {

    private SurfaceView surfaceView;
    private Camera camera;
    private HandlerThread decodeThread;
    private Handler decodeHandler;
    private MultiFormatReader reader;
    private volatile boolean decoding;
    private boolean previewing;
    private boolean cameraUnavailable;
    private boolean torchOn;
    private TextView torchButton;
    private TextView hintView;
    private static final int REQ_GALLERY = 2101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FrameLayout root = new FrameLayout(this);
        surfaceView = new SurfaceView(this);
        root.addView(surfaceView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        TextView hint = new TextView(this);
        hint.setText("将二维码放入取景框");
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(16);
        hint.setGravity(Gravity.CENTER);
        hint.setBackgroundColor(0x66000000);
        hintView = hint;
        FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        hint.setPadding(0, dp(12), 0, dp(24));
        root.addView(hint, hintParams);

        // 全屏取景页没有标题栏，左上角留一个明确的退出入口，避免只能靠系统返回键
        TextView close = actionButton("关闭");
        close.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        closeParams.leftMargin = dp(16);
        closeParams.topMargin = dp(40);
        root.addView(close, closeParams);

        android.widget.LinearLayout actions = new android.widget.LinearLayout(this);
        actions.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER);
        torchButton = actionButton("手电筒");
        torchButton.setOnClickListener(v -> toggleTorch());
        TextView gallery = actionButton("相册");
        gallery.setOnClickListener(v -> pickFromGallery());
        actions.addView(torchButton);
        actions.addView(gallery);
        FrameLayout.LayoutParams actionParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        actionParams.bottomMargin = 130;
        root.addView(actions, actionParams);
        setContentView(root);

        reader = new MultiFormatReader();
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, java.util.Arrays.asList(
                com.google.zxing.BarcodeFormat.QR_CODE,
                com.google.zxing.BarcodeFormat.CODE_128,
                com.google.zxing.BarcodeFormat.EAN_13));
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        reader.setHints(hints);

        decodeThread = new HandlerThread("qr-decode");
        decodeThread.start();
        decodeHandler = new Handler(decodeThread.getLooper());

        surfaceView.getHolder().addCallback(this);
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        openCamera(holder);
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        if (camera != null && !previewing) {
            try {
                camera.startPreview();
                previewing = true;
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        release();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView actionButton(String label) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextColor(Color.WHITE);
        view.setTextSize(15);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(18), dp(8), dp(18), dp(8));
        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(0x66000000);
        bg.setCornerRadius(dp(20));
        view.setBackground(bg);
        android.widget.LinearLayout.LayoutParams params =
                new android.widget.LinearLayout.LayoutParams(
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(12, 0, 12, 0);
        view.setLayoutParams(params);
        return view;
    }

    private void toggleTorch() {
        if (camera == null) {
            Toast.makeText(this, "相机未就绪", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Camera.Parameters parameters = camera.getParameters();
            java.util.List<String> modes = parameters.getSupportedFlashModes();
            if (modes == null || !modes.contains(Camera.Parameters.FLASH_MODE_TORCH)) {
                Toast.makeText(this, "该设备不支持手电筒", Toast.LENGTH_SHORT).show();
                return;
            }
            torchOn = !torchOn;
            parameters.setFlashMode(torchOn
                    ? Camera.Parameters.FLASH_MODE_TORCH : Camera.Parameters.FLASH_MODE_OFF);
            camera.setParameters(parameters);
            if (torchButton != null) {
                torchButton.setText(torchOn ? "关闭手电筒" : "手电筒");
            }
        } catch (Throwable t) {
            Toast.makeText(this, "手电筒切换失败", Toast.LENGTH_SHORT).show();
        }
    }

    private void pickFromGallery() {
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_GALLERY);
        } catch (Throwable t) {
            Toast.makeText(this, "无法打开相册", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_GALLERY || resultCode != Activity.RESULT_OK
                || data == null || data.getData() == null) {
            return;
        }
        try {
            android.graphics.Bitmap bitmap = android.provider.MediaStore.Images.Media
                    .getBitmap(getContentResolver(), data.getData());
            if (bitmap == null) {
                Toast.makeText(this, "无法读取图片", Toast.LENGTH_SHORT).show();
                return;
            }
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            int[] pixels = new int[width * height];
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
            com.google.zxing.RGBLuminanceSource source =
                    new com.google.zxing.RGBLuminanceSource(width, height, pixels);
            BinaryBitmap binary = new BinaryBitmap(new HybridBinarizer(source));
            String text = reader.decodeWithState(binary).getText();
            reader.reset();
            if (text == null || text.isEmpty()) {
                Toast.makeText(this, "图片里没有识别到二维码", Toast.LENGTH_SHORT).show();
                return;
            }
            succeed(text);
        } catch (Throwable t) {
            Toast.makeText(this, "识别失败：请换一张更清晰的图片", Toast.LENGTH_LONG).show();
        }
    }

    private void openCamera(SurfaceHolder holder) {
        if (cameraUnavailable) {
            return;
        }
        try {
            camera = Camera.open();
            Camera.Parameters parameters = camera.getParameters();
            Camera.Size size = chooseSize(parameters);
            if (size != null) {
                parameters.setPreviewSize(size.width, size.height);
                parameters.setPictureSize(size.width, size.height);
            }
            if (parameters.getSupportedFocusModes() != null
                    && parameters.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO)) {
                parameters.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO);
            }
            camera.setParameters(parameters);
            camera.setDisplayOrientation(90);
            camera.setPreviewDisplay(holder);
            camera.setPreviewCallback(this);
            camera.startPreview();
            previewing = true;
            if (torchOn) {
                Camera.Parameters torch = camera.getParameters();
                torch.setFlashMode(Camera.Parameters.FLASH_MODE_TORCH);
                camera.setParameters(torch);
            }
        } catch (Throwable t) {
            // 相机不可用时不要直接退出：保留“相册”入口，用户仍可从图片识别
            if (hintView != null) {
                hintView.setText("无法使用相机，可点「相册」选择二维码图片");
            }
            Toast.makeText(this, "无法打开相机", Toast.LENGTH_LONG).show();
            cameraUnavailable = true;
            release();
        }
    }

    private Camera.Size chooseSize(Camera.Parameters parameters) {
        Camera.Size best = null;
        long target = 1280L * 720L;
        for (Camera.Size size : parameters.getSupportedPreviewSizes()) {
            if (best == null || Math.abs((long) size.width * size.height - target)
                    < Math.abs((long) best.width * best.height - target)) {
                best = size;
            }
        }
        return best;
    }

    @Override
    public void onPreviewFrame(final byte[] data, final Camera source) {
        if (decoding || data == null || source == null) {
            return;
        }
        decoding = true;
        final Camera.Size size = source.getParameters().getPreviewSize();
        decodeHandler.post(() -> {
            try {
                PlanarYUVLuminanceSource luminance = new PlanarYUVLuminanceSource(data,
                        size.width, size.height, 0, 0, size.width, size.height, false);
                BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(luminance));
                final String text = reader.decodeWithState(bitmap).getText();
                if (text != null && !text.isEmpty()) {
                    succeed(text);
                    return;
                }
            } catch (NotFoundException ignored) {
            } catch (Throwable ignored) {
            } finally {
                decoding = false;
                try {
                    reader.reset();
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private void succeed(final String text) {
        runOnUiThread(() -> {
            Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null) {
                vibrator.vibrate(60);
            }
            Intent result = new Intent();
            result.putExtra("url", text);
            setResult(Activity.RESULT_OK, result);
            finish();
        });
    }

    private void release() {
        previewing = false;
        if (camera != null) {
            try {
                camera.setPreviewCallback(null);
                camera.stopPreview();
            } catch (Throwable ignored) {
            }
            try {
                camera.release();
            } catch (Throwable ignored) {
            }
            camera = null;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (camera == null && surfaceView.getHolder().getSurface().isValid()) {
            openCamera(surfaceView.getHolder());
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        release();
    }

    @Override
    protected void onDestroy() {
        release();
        if (decodeThread != null) {
            decodeThread.quit();
            decodeThread = null;
        }
        super.onDestroy();
    }
}
