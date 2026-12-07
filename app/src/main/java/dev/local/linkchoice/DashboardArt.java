package dev.local.linkchoice;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.widget.LinearLayout;

final class DashboardArt {
    enum Icon { HOME, RULES, LAB, LINK, ARROW, PLUS, SHIELD, REFRESH, EDIT }

    static class Glyph extends View {
        final Icon icon;
        final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(Context c, Icon icon, int color) {
            super(c);
            this.icon = icon;
            pen.setColor(color);
            pen.setStyle(Paint.Style.STROKE);
            pen.setStrokeWidth(1.7f);
            pen.setStrokeJoin(Paint.Join.ROUND);
            pen.setStrokeCap(Paint.Cap.ROUND);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight()) / 24f;
            c.save(); c.translate((getWidth()-24*s)/2, (getHeight()-24*s)/2); c.scale(s,s);
            switch (icon) {
                case HOME:
                    line(c, 3,10,12,3,21,10,21,20,15,20,15,14,9,14,9,20,3,20,3,10); break;
                case RULES:
                    line(c, 3,6,8,6); c.drawCircle(11,6,2.5f,pen); line(c,14,6,21,6);
                    line(c,3,16,13,16); c.drawCircle(16,16,2.5f,pen); line(c,19,16,21,16); break;
                case LAB:
                    line(c,8,3,16,3); line(c,9,3,9,10,3.8f,18.8f,5,21,19,21,20.2f,18.8f,15,10,15,3);
                    line(c,7,15,17,15); break;
                case LINK:
                    c.rotate(-40,12,12); c.drawRoundRect(1,8,13,16,4,4,pen);
                    c.drawRoundRect(11,8,23,16,4,4,pen); break;
                case ARROW: line(c,7,17,17,7); line(c,7,7,17,7,17,17); break;
                case PLUS: line(c,4,12,20,12); line(c,12,4,12,20); break;
                case SHIELD: line(c,12,2,21,6,20,14,17,18,12,22,7,18,4,14,3,6,12,2); line(c,8,12,11,15,16,9); break;
                case REFRESH: c.drawArc(4,4,20,20,0,300,false,pen); line(c,20,3,20,8,15,8); break;
                case EDIT: line(c,4,20,6,14,16,4,20,8,10,18,4,20); break;
            }
            c.restore();
        }
        private void line(Canvas c, float... points) {
            Path p = new Path(); p.moveTo(points[0],points[1]);
            for (int i=2;i<points.length;i+=2) p.lineTo(points[i],points[i+1]);
            c.drawPath(p, pen);
        }
    }

    // A routing diagram for the status card, drawn at native resolution.
    static final class Routes extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Routes(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        @Override protected void onDraw(Canvas c) {
            float s = Math.min(getWidth()/116f, getHeight()/118f);
            c.save(); c.translate(getWidth()-116*s,(getHeight()-118*s)/2); c.scale(s,s);
            p.setColor(0x448EF1C3); p.setStyle(Paint.Style.FILL);
            for (int x=4;x<116;x+=12) for (int y=8;y<116;y+=12) c.drawCircle(x,y,0.8f,p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setStrokeCap(Paint.Cap.ROUND);
            for (int i=0;i<3;i++) {
                int y=22+i*37;
                Path path=new Path(); path.moveTo(3,59); path.lineTo(21,59);
                path.cubicTo(51,59,45,y,71,y); path.lineTo(94,y);
                p.setColor(i==0?0xFFC2F6AC:0x9986CFBA); c.drawPath(path,p);
                c.drawRoundRect(94,y-5,104,y+5,3,3,p);
            }
            p.setStyle(Paint.Style.FILL); p.setColor(0xFFC2F6AC); c.drawCircle(5,59,4,p);
            c.restore();
        }
    }

    static final class Dock extends LinearLayout {
        private final View scene;
        private final GradientDrawable surface;
        private Frost frost;
        Dock(Context c, View scene, boolean dark, int radius) {
            super(c);
            this.scene=scene;
            setWillNotDraw(false);
            GradientDrawable outline = new GradientDrawable();
            outline.setCornerRadius(radius);
            outline.setColor(dark ? 0x25263833 : 0x25F7FAF7);
            setBackground(outline);
            setClipToOutline(true);
            setElevation(c.getResources().getDisplayMetrics().density*9);
            surface = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, dark
                    ? new int[]{0xEF293D36,0xE61F2D29} : new int[]{0xF0FFFFFF,0xD7EFF6F2});
            surface.setCornerRadius(radius);
            surface.setStroke(Math.max(1, Math.round(c.getResources().getDisplayMetrics().density)),
                    dark?0x665B796B:0xFFFFFFFF);
            if (Build.VERSION.SDK_INT>=31) frost=new Frost(c.getResources().getDisplayMetrics().density);
        }
        @Override protected void onDraw(Canvas canvas) {
            if (Build.VERSION.SDK_INT>=31 && canvas.isHardwareAccelerated() && frost!=null)
                frost.draw(canvas, scene, this);
            surface.setBounds(0,0,getWidth(),getHeight()); surface.draw(canvas);
        }
    }

    @android.annotation.TargetApi(31)
    private static final class Frost {
        final RenderNode node=new RenderNode("LinkChoice bottom bar");
        Frost(float density) {
            node.setRenderEffect(RenderEffect.createBlurEffect(12*density,12*density,Shader.TileMode.CLAMP));
        }
        void draw(Canvas out, View scene, View dock) {
            node.setPosition(0,0,dock.getWidth(),dock.getHeight());
            Canvas c=node.beginRecording();
            try {
                c.translate(scene.getLeft()-dock.getLeft(),scene.getTop()-dock.getTop());
                scene.draw(c);
            } finally { node.endRecording(); }
            out.drawRenderNode(node);
        }
    }
}
