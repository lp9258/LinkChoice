package io.github.lp9258.linkchoice;

import android.graphics.Color;
import static io.github.lp9258.linkchoice.RuleBook.t;

final class Palette {
    static final int OCEAN=1, AURORA=11;
    static final int DEFAULT_COLOR=AURORA;
    // Stable indices are stored in preferences and in the two sets of launcher aliases.
    // Foreground colors are independent of the artwork. DAY is tuned for white,
    // light gray (#F0F0F0) and the tinted icon tiles. NIGHT also fills buttons
    // with #151925 labels. Keep the contrast of each pair at 4.5:1 or higher.
    static final int[] DAY={
            0xFF0C7B67, 0xFF1E63EE, 0xFF674CE6, 0xFFC83065,
            0xFFB35009, 0xFF0A7697, 0xFF3B52D9, 0xFF3E4C5E,
            0xFFC43E33, 0xFF437A14, 0xFFA83CA6, 0xFF0E7983};
    static final int[] NIGHT={
            0xFF4EE0BC, 0xFF66A6FF, 0xFFA994FF, 0xFFFF7EA8,
            0xFFFFB057, 0xFF52D1F0, 0xFF839BFF, 0xFF9FB1C8,
            0xFFFF8C7A, 0xFF9EE052, 0xFFE68CE8, 0xFF5AE3D4};

    // Each ramp runs from bottom left to top right, without a shared color cast.
    private static final int[][] HERO_LIGHT={
            {0xFF0A6B5C, 0xFF129E84, 0xFF3FD4B0}, // green
            {0xFF1C42C8, 0xFF256BFF, 0xFF45B6FF}, // blue
            {0xFF4632B8, 0xFF6F54F0, 0xFF9E82FF}, // violet
            {0xFF9E1F52, 0xFFDB3874, 0xFFFF739E}, // rose
            {0xFFC74B16, 0xFFEC761C, 0xFFFFB03B}, // amber
            {0xFF0B567A, 0xFF0E88AD, 0xFF38C6DE}, // teal
            {0xFF242F8F, 0xFF3E56E0, 0xFF6B85FF}, // indigo
            {0xFF1E2633, 0xFF3A485C, 0xFF64778F}, // graphite
            {0xFFB83238, 0xFFE65548, 0xFFFF8A6B}, // coral
            {0xFF2E6E24, 0xFF549922, 0xFF8FD147}, // lime
            {0xFF7A2488, 0xFFB342B5, 0xFFE37AD6}, // orchid
            {0xFF1B3B8C, 0xFF0E7E9C, 0xFF32D4A4}  // aurora
    };
    private static final int[][] HERO_DARK={
            {0xFF0A3F3A, 0xFF0E7262, 0xFF28AE90}, // green
            {0xFF152972, 0xFF1E4EC2, 0xFF3388E6}, // blue
            {0xFF2B206E, 0xFF4F3BB8, 0xFF7C65DE}, // violet
            {0xFF5E1535, 0xFFA8285A, 0xFFDE5888}, // rose
            {0xFF7A2C0E, 0xFFB85314, 0xFFE0862E}, // amber
            {0xFF0A354D, 0xFF0D6482, 0xFF289BB5}, // teal
            {0xFF171F5C, 0xFF2B3EA8, 0xFF516CE0}, // indigo
            {0xFF161B24, 0xFF2B3545, 0xFF4C5B70}, // graphite
            {0xFF6E1E24, 0xFFB03B34, 0xFFDC6A56}, // coral
            {0xFF1D4718, 0xFF3B731A, 0xFF6BA834}, // lime
            {0xFF4A1757, 0xFF852C8A, 0xFFB85CB3}, // orchid
            {0xFF14265E, 0xFF0D5D78, 0xFF22A386}  // aurora
    };

    private static final String[] ICONS={
            "ic_launcher","ic_launcher_blue","ic_launcher_violet",
            "ic_launcher_rose","ic_launcher_amber","ic_launcher_teal",
            "ic_launcher_indigo","ic_launcher_graphite","ic_launcher_coral",
            "ic_launcher_lime","ic_launcher_orchid","ic_launcher_aurora"};
    static String icon(int key){return ICONS[key];}
    static String[] names(){
        return new String[]{
            t("薄荷翡翠","Mint Jade"),t("晴空蓝","Sky Ocean"),t("鸢尾微光","Iris Glow"),
            t("樱雾绯红","Berry Rose"),t("日落琥珀","Sunset Amber"),t("冰川青","Glacier Cyan"),
            t("星夜钴蓝","Cobalt Indigo"),t("钛金岩灰","Titanium Slate"),t("蜜桃珊瑚","Peach Coral"),
            t("初夏青提","Matcha Lime"),t("落樱兰紫","Sakura Orchid"),t("北境极光","Nordic Aurora")};
    }
    static int[] sample(int key){return HERO_LIGHT[key];}
    static int[] hero(int key,boolean dark){return dark?HERO_DARK[key]:HERO_LIGHT[key];}
    static int surface(int accent,boolean dark){
        return mix(dark?0xFF0E1016:0xFFF8F9FC,accent,dark?.015f:.028f);
    }
    static int tile(int paper,int accent,boolean dark){
        return mix(paper,accent,dark?.135f:.08f);
    }
    static int mix(int a,int b,float t){
        return Color.rgb(Math.round(Color.red(a)*(1-t)+Color.red(b)*t),
                Math.round(Color.green(a)*(1-t)+Color.green(b)*t),
                Math.round(Color.blue(a)*(1-t)+Color.blue(b)*t));
    }
}
