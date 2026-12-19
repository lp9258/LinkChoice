package io.github.lp9258.linkchoice;

import android.graphics.Color;
import static io.github.lp9258.linkchoice.RuleBook.t;

final class Palette {
    static final int OCEAN=1;
    static final int[] DAY={0xFF007860,0xFF1F5BB1,0xFF6F46AB,0xFFA33462,0xFF9B4C12,0xFF006D82,0xFF444BB2,0xFF424B58};
    static final int[] NIGHT={0xFF73E6CA,0xFF91C6FF,0xFFCEB1FF,0xFFFFA9CB,0xFFFFBD80,0xFF7BE1EE,0xFFB6BCFF,0xFFD4DCE8};
    static String[] names(){
        return new String[]{t("松石绿","Jade"),t("海蓝","Ocean"),t("紫藤","Wisteria"),t("玫瑰","Rose"),
                t("琥珀","Amber"),t("湖青","Lagoon"),t("靛蓝","Indigo"),t("石墨","Graphite")};
    }
    static int mix(int a,int b,float t){
        return Color.rgb(Math.round(Color.red(a)*(1-t)+Color.red(b)*t),
                Math.round(Color.green(a)*(1-t)+Color.green(b)*t),
                Math.round(Color.blue(a)*(1-t)+Color.blue(b)*t));
    }
    static int[] hero(int key){
        int c=DAY[key];
        return new int[]{mix(c,0xff09131f,.63f),mix(c,0xff09131f,.23f),mix(c,NIGHT[key],.11f)};
    }
}
