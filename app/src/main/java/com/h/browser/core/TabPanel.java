package com.h.browser.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.h.browser.R;
import com.h.browser.ui.G2Path;
import com.h.browser.ui.GlassSheet;
import com.h.browser.ui.Motion;
import com.h.browser.ui.Ui;

import java.util.List;

/**
 * 标签面板：列表 / 网格两种样式，支持左滑关闭、长按菜单与最近关闭恢复。
 * 只负责视图与手势，标签的增删切由宿主通过 {@link Callbacks} 完成。
 */
final class TabPanel {

    /** 面板中的一行（列表）或一格（网格）。 */
    static final class Entry {
        final int index;
        final String title;
        final String url;
        final boolean incognito;
        final boolean current;
        final Bitmap thumb;

        Entry(int index, String title, String url, boolean incognito, boolean current,
              Bitmap thumb) {
            this.index = index;
            this.title = title;
            this.url = url;
            this.incognito = incognito;
            this.current = current;
            this.thumb = thumb;
        }
    }

    /** 最近关闭的一条记录。 */
    static final class Closed {
        final String title;
        final String url;

        Closed(String title, String url) {
            this.title = title;
            this.url = url;
        }
    }

    interface Callbacks {
        void onSelect(int index);

        void onClose(int index);

        void onLongPress(int index);

        void onNewTab();

        void onRestore(int closedIndex);
    }

    private TabPanel() {
    }

    static void show(GlassSheet sheet, List<Entry> entries, List<Closed> closed,
                     boolean grid, Callbacks callbacks) {
        Context context = sheet.activity();
        LinearLayout list = sheet.content();
        list.setPadding(dp(context, 8), dp(context, 10), dp(context, 8), dp(context, 8));

        if (closed != null && !closed.isEmpty()) {
            final LinearLayout box = new LinearLayout(context);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setVisibility(View.GONE);
            for (int i = 0; i < closed.size(); i++) {
                final int index = i;
                Closed item = closed.get(i);
                TextView row = new TextView(context);
                row.setText(item.title == null || item.title.isEmpty() ? item.url : item.title);
                row.setTextSize(14);
                row.setSingleLine(true);
                row.setEllipsize(TextUtils.TruncateAt.END);
                row.setTextColor(Ui.color(context, R.color.on_surface_variant));
                row.setPadding(dp(context, 40), dp(context, 10), dp(context, 12), dp(context, 10));
                row.setBackground(selectable(context));
                row.setOnClickListener(v -> callbacks.onRestore(index));
                box.addView(row);
            }
            list.addView(actionRow(context, R.drawable.ic_history,
                    "最近关闭 (" + closed.size() + ")", v -> box.setVisibility(
                            box.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE)));
            list.addView(box);
        }

        if (grid) {
            LinearLayout row = null;
            for (int i = 0; i < entries.size(); i++) {
                if (i % 2 == 0) {
                    row = Ui.row(context);
                    list.addView(row, new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT));
                }
                View cell = gridCell(context, entries.get(i), callbacks);
                row.addView(cell, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            if (row != null && entries.size() % 2 == 1) {
                View filler = new View(context);
                row.addView(filler, new LinearLayout.LayoutParams(0, 1, 1f));
            }
        } else {
            for (Entry entry : entries) {
                list.addView(listRow(context, entry, callbacks));
            }
        }

        // Via：新建标签是列表末尾居中的「+」行
        list.addView(addRow(context, callbacks));

        sheet.setPaneTitle("标签页");
        sheet.show();
    }

    private static View listRow(Context context, Entry entry, Callbacks callbacks) {
        SwipeRow row = new SwipeRow(context, dp(context, 88));
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(context, 64));
        row.setPadding(dp(context, 16), 0, dp(context, 4), 0);
        row.setBackground(selectable(context));

        row.addView(leadingIcon(context, entry),
                new LinearLayout.LayoutParams(dp(context, 24), dp(context, 24)));

        TextView text = new TextView(context);
        text.setText(label(entry));
        text.setTextSize(15);
        text.setPadding(dp(context, 12), 0, 0, 0);
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setTextColor(Ui.color(context, entry.current
                ? R.color.primary : R.color.on_surface));
        row.addView(text, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageButton close = iconButton(context, R.drawable.ic_close, "关闭标签");
        close.setOnClickListener(v -> callbacks.onClose(entry.index));
        row.addView(close, new LinearLayout.LayoutParams(dp(context, 40), dp(context, 40)));

        row.setOnClickListener(v -> callbacks.onSelect(entry.index));
        row.setOnLongClickListener(v -> {
            callbacks.onLongPress(entry.index);
            return true;
        });
        row.setSwipeAction(() -> callbacks.onClose(entry.index));
        return row;
    }

    /** Via 标签列表末尾的新建行：只有一个居中的「+」。 */
    private static View addRow(Context context, Callbacks callbacks) {
        LinearLayout row = Ui.row(context);
        row.setMinimumHeight(dp(context, 64));
        row.setGravity(Gravity.CENTER);
        row.setBackground(selectable(context));
        ImageView plus = new ImageView(context);
        plus.setImageResource(R.drawable.ic_add);
        plus.setColorFilter(Ui.color(context, R.color.on_surface_variant));
        plus.setContentDescription("新建标签");
        row.addView(plus, new LinearLayout.LayoutParams(dp(context, 22), dp(context, 22)));
        row.setOnClickListener(v -> callbacks.onNewTab());
        return row;
    }

    /** 标签行左侧的圆形首字母图标。 */
    private static View leadingIcon(Context context, Entry entry) {
        TextView letter = new TextView(context);
        letter.setText(initial(entry));
        letter.setTextSize(11);
        letter.setGravity(Gravity.CENTER);
        letter.setTextColor(Ui.color(context, entry.current
                ? R.color.primary : R.color.on_surface_variant));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(entry.current ? 0x1F00A7B5 : 0x14808080);
        letter.setBackground(bg);
        return letter;
    }

    private static View gridCell(Context context, Entry entry, Callbacks callbacks) {
        LinearLayout cell = new LinearLayout(context);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setPadding(dp(context, 6), dp(context, 6), dp(context, 6), dp(context, 8));
        cell.setBackground(selectable(context));

        FrameLayout thumbHost = new FrameLayout(context);
        thumbHost.addView(thumbView(context, entry), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (entry.current) {
            GradientDrawable ring = new GradientDrawable();
            ring.setColor(0x00000000);
            ring.setCornerRadius(dp(context, 13));
            ring.setStroke(Math.max(1, dp(context, 2)),
                    Ui.color(context, R.color.primary));
            thumbHost.setForeground(ring);
        }
        ImageButton close = iconButton(context, R.drawable.ic_close, "关闭标签");
        FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(
                dp(context, 28), dp(context, 28), Gravity.TOP | Gravity.END);
        closeParams.setMargins(0, dp(context, 4), dp(context, 4), 0);
        thumbHost.addView(close, closeParams);
        cell.addView(thumbHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 96)));

        TextView name = new TextView(context);
        name.setText(label(entry));
        name.setTextSize(12);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setTextColor(Ui.color(context, entry.current
                ? R.color.primary : R.color.on_surface));
        name.setPadding(dp(context, 2), dp(context, 6), dp(context, 2), 0);
        cell.addView(name);

        cell.setOnClickListener(v -> callbacks.onSelect(entry.index));
        cell.setOnLongClickListener(v -> {
            callbacks.onLongPress(entry.index);
            return true;
        });
        return cell;
    }

    private static View thumbView(Context context, Entry entry) {
        if (entry.thumb != null && !entry.thumb.isRecycled()) {
            ImageView image = new ImageView(context);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setImageBitmap(entry.thumb);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFFE8EDED);
            bg.setCornerRadius(dp(context, 12));
            image.setBackground(bg);
            image.setClipToOutline(true);
            G2Path.applyOutline(image, dp(context, 12), 0f);
            return image;
        }
        TextView letter = new TextView(context);
        letter.setText(initial(entry));
        letter.setTextSize(20);
        letter.setGravity(Gravity.CENTER);
        letter.setTextColor(Ui.color(context, R.color.on_surface_variant));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFE3EAEA, 0xFFF1F5F4});
        bg.setCornerRadius(dp(context, 12));
        letter.setBackground(bg);
        return letter;
    }

    private static LinearLayout actionRow(Context context, int icon, String label,
                                          View.OnClickListener click) {
        LinearLayout row = Ui.row(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(context, 48));
        row.setPadding(dp(context, 12), 0, dp(context, 12), 0);
        row.setBackground(selectable(context));
        ImageView image = new ImageView(context);
        image.setImageResource(icon);
        image.setColorFilter(Ui.color(context, R.color.on_surface_variant));
        row.addView(image, new LinearLayout.LayoutParams(dp(context, 22), dp(context, 22)));
        TextView text = new TextView(context);
        text.setText(label);
        text.setTextSize(15);
        text.setTextColor(Ui.color(context, R.color.on_surface));
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textParams.setMarginStart(dp(context, 16));
        row.addView(text, textParams);
        row.setOnClickListener(click);
        return row;
    }

    private static ImageButton iconButton(Context context, int icon, String description) {
        androidx.appcompat.widget.AppCompatImageButton button =
                new androidx.appcompat.widget.AppCompatImageButton(context);
        button.setImageResource(icon);
        button.setBackground(selectable(context));
        button.setContentDescription(description);
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8));
        button.setImageTintList(android.content.res.ColorStateList.valueOf(
                Ui.color(context, R.color.on_surface_variant)));
        return button;
    }

    private static String label(Entry entry) {
        String title = entry.title;
        if (title == null || title.isEmpty()) {
            title = entry.url == null ? "" : entry.url;
        }
        return entry.incognito ? "无痕 · " + title : title;
    }

    private static String initial(Entry entry) {
        String host = null;
        try {
            host = Uri.parse(entry.url == null ? "" : entry.url).getHost();
        } catch (Throwable ignored) {
        }
        if (host == null || host.isEmpty()) {
            host = entry.title == null ? "?" : entry.title.trim();
        }
        if (host.isEmpty()) {
            return "?";
        }
        char first = host.charAt(0);
        if (first >= 'a' && first <= 'z') {
            first = (char) (first - 32);
        }
        return String.valueOf(first);
    }

    private static Drawable selectable(Context context) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        if (value.resourceId == 0) {
            return null;
        }
        return androidx.core.content.ContextCompat.getDrawable(context, value.resourceId);
    }

    private static int dp(Context context, int value) {
        return Ui.dp(context, value);
    }

    /**
     * 可左滑关闭的行：横向拖动超过阈值后回调关闭，否则回弹；
     * 点按与长按在这里统一识别，避免与父级手势竞争时丢事件。
     */
    private static final class SwipeRow extends LinearLayout {

        private final int threshold;
        private final int slop;
        private final Runnable longPress;
        private float downX;
        private float downY;
        private boolean moved;
        private boolean swiping;
        private Runnable swipeAction;

        SwipeRow(Context context, int threshold) {
            super(context);
            this.threshold = threshold;
            this.slop = ViewConfiguration.get(context).getScaledTouchSlop();
            longPress = () -> {
                if (!moved) {
                    performLongClick();
                }
            };
            setClickable(true);
        }

        void setSwipeAction(Runnable action) {
            swipeAction = action;
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    downX = ev.getX();
                    downY = ev.getY();
                    moved = false;
                    swiping = false;
                    setPressed(true);
                    removeCallbacks(longPress);
                    postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
                    return true;
                }
                case MotionEvent.ACTION_MOVE: {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (!moved && (Math.abs(dx) > slop || Math.abs(dy) > slop)) {
                        moved = true;
                        removeCallbacks(longPress);
                    }
                    if (!swiping && dx < -slop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                        swiping = true;
                        ViewGroup parent = (ViewGroup) getParent();
                        if (parent != null) {
                            parent.requestDisallowInterceptTouchEvent(true);
                        }
                    }
                    if (swiping) {
                        float offset = Math.min(0f, dx);
                        setTranslationX(offset);
                        setAlpha(1f + Math.max(-0.55f, offset / Math.max(1f, getWidth())));
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    removeCallbacks(longPress);
                    setPressed(false);
                    float dx = Math.min(0f, ev.getX() - downX);
                    boolean fire = swiping && dx < -threshold;
                    swiping = false;
                    if (fire) {
                        animate().translationX(-getWidth()).alpha(0f)
                                .setDuration(Motion.duration(getContext(), Motion.OUT))
                                .setInterpolator(Motion.exit())
                                .withEndAction(() -> {
                                    Runnable action = swipeAction;
                                    if (action != null) {
                                        action.run();
                                    }
                                }).start();
                    } else if (moved) {
                        animate().translationX(0f).alpha(1f)
                                .setDuration(Motion.duration(getContext(), Motion.FAST))
                                .setInterpolator(Motion.enter()).start();
                    } else if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
                        performClick();
                    }
                    return true;
                }
                default:
                    return super.onTouchEvent(ev);
            }
        }
    }
}
