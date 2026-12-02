package com.h.browser.ui;

import android.content.Context;
import android.os.Build;

import com.h.browser.data.Prefs;

/**
 * 主页皮肤：内置三套，只在代码里定义颜色，不占用安装包体积。
 * 主页背景图（home_bg.jpg）优先于皮肤背景。
 */
public final class Skins {

    public static final class Skin {
        public final String id;
        public final String name;
        public final String summary;
        private final int lightBg;
        private final int lightFg;
        private final int lightAccent;
        private final int lightPill;
        private final int lightStroke;
        private final int darkBg;
        private final int darkFg;
        private final int darkAccent;
        private final int darkPill;
        private final int darkStroke;
        public final int logoStart;
        public final int logoEnd;

        Skin(String id, String name, String summary,
             int lightBg, int lightFg, int lightAccent, int lightPill, int lightStroke,
             int darkBg, int darkFg, int darkAccent, int darkPill, int darkStroke,
             int logoStart, int logoEnd) {
            this.id = id;
            this.name = name;
            this.summary = summary;
            this.lightBg = lightBg;
            this.lightFg = lightFg;
            this.lightAccent = lightAccent;
            this.lightPill = lightPill;
            this.lightStroke = lightStroke;
            this.darkBg = darkBg;
            this.darkFg = darkFg;
            this.darkAccent = darkAccent;
            this.darkPill = darkPill;
            this.darkStroke = darkStroke;
            this.logoStart = logoStart;
            this.logoEnd = logoEnd;
        }

        public boolean night(Context context) {
            return (context.getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                    == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        }

        public int background(Context context) {
            return night(context) ? darkBg : lightBg;
        }

        public int foreground(Context context) {
            return night(context) ? darkFg : lightFg;
        }

        public int accent(Context context) {
            return night(context) ? darkAccent : lightAccent;
        }

        public int pill(Context context) {
            return night(context) ? darkPill : lightPill;
        }

        public int pillStroke(Context context) {
            return night(context) ? darkStroke : lightStroke;
        }
    }

    public static final Skin HYDROGEN = new Skin("h", "氢青", "清爽的青绿渐变，跟随深浅色主题",
            0xFFF5FAFA, 0xFF171D1E, 0xFF006A71, 0xCCFFFFFF, 0x44AEB7B8,
            0xFF0E1415, 0xFFDEE4E4, 0xFF4FD8E4, 0xB31C1C1C, 0x664A5154,
            0xFF5BE7F0, 0xFF00A7B5);

    public static final Skin SPACE = new Skin("space", "深空", "纯黑底配氢青字，夜间更安静",
            0xFF05080A, 0xFFDFF7FA, 0xFF4FD8E4, 0xCC101719, 0x3350C8D4,
            0xFF05080A, 0xFFDFF7FA, 0xFF4FD8E4, 0xCC101719, 0x3350C8D4,
            0xFF5BE7F0, 0xFF00A7B5);

    public static final Skin PAPER = new Skin("paper", "纸白", "米白底墨色字，像一本旧书",
            0xFFF4EEE3, 0xFF2B2620, 0xFF8A5A2B, 0xE6FFFDF8, 0x338A5A2B,
            0xFFF4EEE3, 0xFF2B2620, 0xFF8A5A2B, 0xE6FFFDF8, 0x338A5A2B,
            0xFFB07A42, 0xFF6B4320);

    public static final Skin[] ALL = {HYDROGEN, SPACE, PAPER};

    private Skins() {
    }

    public static Skin get(String id) {
        for (Skin skin : ALL) {
            if (skin.id.equals(id)) {
                return skin;
            }
        }
        return HYDROGEN;
    }

    public static Skin current() {
        return get(Prefs.skinId());
    }

    /** 莫奈取色是否生效（Android 12+ 且已开启）。 */
    public static boolean monetActive(Context context) {
        return Prefs.monet() && Build.VERSION.SDK_INT >= 31;
    }
}
