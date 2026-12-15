package io.github.lp9258.linkchoice;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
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
    enum Icon { HOME, RULES, LAB, LINK, ARROW, PLUS, SHIELD, REFRESH, EDIT, SEARCH, NEXT, CLOSE, APPS, SETTINGS, COPY, CLOUD, HEART, POWER, GLOBE, MOON, EYE, DOCK, FEEDBACK }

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
            float s = Math.min(getWidth()-getPaddingLeft()-getPaddingRight(),
                    getHeight()-getPaddingTop()-getPaddingBottom()) / 24f;
            c.save(); c.translate((getWidth()-24*s)/2, (getHeight()-24*s)/2); c.scale(s,s);
            switch (icon) {
                case SETTINGS:
                    c.drawCircle(12,12,3.1f,pen);
                    Path gear=new Path();
                    for(int k=0;k<32;k++){
                        double a=(k+.5)*Math.PI/16;
                        float r=k%4<2?10:8.15f;
                        float x=12+r*(float)Math.cos(a),y=12+r*(float)Math.sin(a);
                        if(k==0)gear.moveTo(x,y);else gear.lineTo(x,y);
                    }
                    gear.close();c.drawPath(gear,pen);break;
                case COPY: c.drawRoundRect(8,7,20,21,3,3,pen);line(c,5,16,3,15,3,5,5,3,14,3,15,4);break;
                case CLOUD: Path p=new Path();p.moveTo(7,18); p.cubicTo(-2,18,1,8,6,9);
                    p.cubicTo(7,1,18,1,18,9); p.cubicTo(25,10,23,18,17,18);c.drawPath(p,pen);
                    line(c,12,11,12,21);line(c,8,17,12,21,16,17);break;
                case FEEDBACK:
                    Path chat=new Path();chat.moveTo(7,4);chat.lineTo(17,4);chat.quadTo(21,4,21,8);
                    chat.lineTo(21,14);chat.quadTo(21,18,17,18);chat.lineTo(10,18);chat.lineTo(5,21);
                    chat.lineTo(5,17.5f);chat.quadTo(3,17,3,14);chat.lineTo(3,8);chat.quadTo(3,4,7,4);
                    c.drawPath(chat,pen);line(c,8,9,16,9);line(c,8,13,13,13);break;
                case HEART: Path heart=new Path();heart.moveTo(12,21);heart.cubicTo(-7,8,6,-1,12,7);
                    heart.cubicTo(18,-1,31,8,12,21);c.drawPath(heart,pen);break;
                case POWER: c.drawRoundRect(2,6,20,18,3,3,pen);line(c,22,10,22,14);line(c,12,8,9,12,13,12,10,16);break;
                case GLOBE: c.drawCircle(12,12,9.5f,pen);c.drawOval(8,2.5f,16,21.5f,pen);line(c,3,12,21,12);break;
                case MOON: Path moon=new Path();moon.moveTo(10,3);moon.cubicTo(0,6,2,22,14,21);
                    moon.quadTo(20,20,21,14);moon.cubicTo(14,17,7,10,10,3);c.drawPath(moon,pen);break;
                case DOCK: c.drawRoundRect(2,6,22,18,6,6,pen);c.drawCircle(8,12,2.6f,pen);line(c,14,12,17,12);break;
                case EYE: Path eye=new Path();eye.moveTo(2,12);eye.quadTo(12,-2,22,12);eye.quadTo(12,26,2,12);c.drawPath(eye,pen); c.drawCircle(12,12,3,pen);break;
                case SEARCH: c.drawCircle(10.5f,10.5f,6.8f,pen); line(c,15.5f,15.5f,21,21); break;
                case NEXT: line(c,9,6,15,12,9,18); break;
                case CLOSE: line(c,6,6,18,18); line(c,18,6,6,18); break;
                case APPS:
                    for(int x=3;x<=14;x+=11) for(int y=3;y<=14;y+=11)
                        c.drawRoundRect(x,y,x+7,y+7,2,2,pen);
                    break;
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

    // Paint the artwork separately from the labels, so large text can grow the card.
    static final class Links extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path wave=new Path();
        private final LinearGradient glass;
        private final RadialGradient halo;
        Links(Context c,int key) {
            super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            int light=Palette.NIGHT[key];
            glass=new LinearGradient(-52,-19,45,23,new int[]{0xFFFFFFFF,light,
                    light & 0x99FFFFFF,Palette.mix(light,0xffffffff,.35f),0xFFFFFFFF},null,Shader.TileMode.CLAMP);
            halo=new RadialGradient(0,0,102,light & 0x54FFFFFF,light & 0x00FFFFFF,Shader.TileMode.CLAMP);
        }
        @Override protected void onMeasure(int width, int height) {
            // FrameLayout first measures its content, then gives this overlay its final bounds.
            setMeasuredDimension(MeasureSpec.getSize(width),resolveSize(0,height));
        }
        @Override protected void onDraw(Canvas c) {
            float unit=Math.min(getWidth()/330f, getResources().getDisplayMetrics().density*1.2f);
            c.save();
            c.translate(getWidth()-63*unit,Math.min(49*unit,getHeight()*.268f));
            c.scale(unit,unit);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(halo); c.drawCircle(0,0,102,paint); paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            for (int i=0;i<19;i++) {
                wave.rewind(); wave.moveTo(-260,110+i*3);
                wave.cubicTo(-110,72+i*4,7,126-i*3,90,-50+i*2);
                paint.setColor(0x20CDFFEE); paint.setStrokeWidth(.55f); c.drawPath(wave,paint);
            }
            c.scale(.81f,.81f); c.rotate(-42);
            paint.setStyle(Paint.Style.STROKE);
            // Two overlapping glass links with one strand passing under the other.
            for (int i=0;i<3;i++) {
                c.save();
                if (i==2) c.clipRect(-16,-22,18,1);
                int x=i==1?18:-18;
                paint.setStrokeWidth(10); paint.setColor(0x401B705F);
                c.drawRoundRect(x-26,-13,x+26,17,15,15,paint);
                paint.setStrokeWidth(9); paint.setColor(0xFFFFFFFF); paint.setShader(glass);
                c.drawRoundRect(x-26,-15,x+26,15,15,15,paint); paint.setShader(null);
                paint.setStrokeWidth(1); paint.setColor(0xC2FFFFFF);
                c.drawRoundRect(x-30,-19,x+30,19,19,19,paint);
                paint.setColor(0x75E5FFF4); c.drawRoundRect(x-22,-11,x+22,11,11,11,paint);
                c.restore();
            }
            c.restore();
        }
    }

    static final class SwitchThumb extends android.graphics.drawable.Drawable {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int size;
        SwitchThumb(int size) { this.size=size; paint.setColor(0xFFFFFFFF); }
        @Override public void draw(Canvas c) {
            android.graphics.Rect r=getBounds();
            c.drawCircle(r.exactCenterX(),r.exactCenterY(),Math.min(r.width(),r.height())*.39f,paint);
        }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public int getIntrinsicWidth() { return size; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    static final class Dock extends LinearLayout {
        private final View scene;
        private final GradientDrawable surface;
        private Frost frost;
        private final GradientDrawable selection;
        private final Paint rim=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;
        private final boolean dark;
        private ValueAnimator motion;
        private float position, stretch;
        private boolean floating=true;
        void setFloating(boolean value) {
            floating=value;
            if (!floating) {
                setElevation(0);setClipToOutline(false);
                setBackgroundColor(dark?0xFF1D2228:0xFFFFFFFF);
            }
        }
        void selectTab(int index) {
            if (motion!=null) motion.cancel();
            stretch=0;
            if (!isLaidOut() || position==index || !ValueAnimator.areAnimatorsEnabled()) {
                position=index; invalidate(); return;
            }
            motion=ValueAnimator.ofFloat(position,index);
            motion.setDuration(320);
            motion.setInterpolator(new android.view.animation.PathInterpolator(.2f,.75f,.24f,1f));
            motion.addUpdateListener(a->{
                position=(float)a.getAnimatedValue();
                stretch=(float)Math.sin(Math.PI*a.getAnimatedFraction())*.105f;
                invalidate();
            });
            motion.start();
        }
        @Override protected void onDetachedFromWindow() {
            if (motion!=null) motion.cancel();
            super.onDetachedFromWindow();
        }
        Dock(Context c, View scene, boolean dark, int radius) {
            super(c);
            this.scene=scene;
            this.dark=dark;
            density=c.getResources().getDisplayMetrics().density;
            setWillNotDraw(false);
            GradientDrawable outline=new GradientDrawable();
            outline.setCornerRadius(radius);
            outline.setColor(dark?0x11161B22:0x0AFFFFFF);
            setBackground(outline); setClipToOutline(true); setElevation(density*13);
            if (Build.VERSION.SDK_INT>=28) {
                setOutlineAmbientShadowColor(dark?0xFF000000:0xFF45505B);
                setOutlineSpotShadowColor(dark?0xFF000000:0xFF556977);
            }
            surface=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,dark
                    ?new int[]{0x96343A44,0x85161B23,0xA5222730}
                    :new int[]{0xA8FFFFFF,0x61F7F9FC,0x93F9FBFF});
            surface.setCornerRadius(radius);
            selection=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,dark
                    ?new int[]{0x63576269,0x3F75818D,0x675E676F}
                    :new int[]{0x4D88959F,0x2F939FA6,0x4FA7B2B8});
            selection.setCornerRadius(radius);
            if (Build.VERSION.SDK_INT>=31) frost=new Frost(density);
            else surface.setColors(dark?new int[]{0xF02B3139,0xE21B2028}:new int[]{0xEBFFFFFF,0xDDEEF2F7});
            rim.setStyle(Paint.Style.STROKE);
        }
        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
            super.onSizeChanged(w,h,oldW,oldH);
            if (w==0 || h==0) return;
            rim.setShader(new LinearGradient(0,0,0,h,dark
                    ?new int[]{0xA2FFFFFF,0x26FFFFFF,0x174B5565,0x66B6C2CA}
                    :new int[]{0xFFFFFFFF,0xB6FFFFFF,0x30657080,0xEAFFFFFF},
                    new float[]{0,.20f,.72f,1},Shader.TileMode.CLAMP));
        }
        @Override protected void onDraw(Canvas canvas) {
            if (!floating) {
                Paint hair=new Paint();hair.setColor(dark?0xFF30363C:0xFFE4E7EB);
                canvas.drawRect(0,0,getWidth(),1,hair);return;
            }
            if (getChildCount()==0) return;
            float size=(getWidth()-getPaddingLeft()-getPaddingRight())/(float)getChildCount();
            int left=getPaddingLeft()+Math.round(size*(position-stretch));
            int right=getPaddingLeft()+Math.round(size*(position+1+stretch));
            int top=getPaddingTop(),bottom=getHeight()-getPaddingBottom();
            if (Build.VERSION.SDK_INT>=31 && canvas.isHardwareAccelerated() && frost!=null)
                frost.draw(canvas,scene,this,left,right,bottom-top);
            surface.setBounds(0,0,getWidth(),getHeight()); surface.draw(canvas);
            float inset=density*.7f, r=getHeight()/2f-inset;
            rim.setStrokeWidth(inset*2);
            canvas.drawRoundRect(inset,inset,getWidth()-inset,getHeight()-inset,r,r,rim);
            selection.setBounds(left,top,right,bottom); selection.draw(canvas);
            r=(bottom-top)/2f;
            rim.setStrokeWidth(density); rim.setAlpha(195);
            canvas.drawRoundRect(left,top,right,bottom,r,r,rim);
            rim.setAlpha(255);
        }
    }

    @android.annotation.TargetApi(31)
    private static final class Frost {
        final RenderNode node=new RenderNode("LinkChoice glass");
        final RenderEffect blur;
        Lens lens;
        Frost(float density) {
            blur=RenderEffect.createBlurEffect(5.2f*density,5.2f*density,Shader.TileMode.CLAMP);
            node.setRenderEffect(blur);
            if (Build.VERSION.SDK_INT>=33) {
                try { lens=new Lens(blur,node); }
                catch (RuntimeException unsupported) { lens=null; }
            }
        }
        void draw(Canvas out,View scene,View dock,int left,int right,int height) {
            node.setPosition(0,0,dock.getWidth(),dock.getHeight());
            if (Build.VERSION.SDK_INT>=33 && lens!=null) {
                try { lens.update(dock.getWidth(),dock.getHeight(),left,right,height); }
                catch (RuntimeException unavailable) { lens=null; node.setRenderEffect(blur); }
            }
            Canvas c=node.beginRecording();
            try {
                c.translate(scene.getLeft()-dock.getLeft()-scene.getScrollX(),
                        scene.getTop()-dock.getTop()-scene.getScrollY());
                scene.draw(c);
            } finally { node.endRecording(); }
            out.drawRenderNode(node);
        }
    }

    // Both the outer capsule and the moving inner lens refract only the backdrop.
    @android.annotation.TargetApi(33)
    private static final class Lens {
        final android.graphics.RuntimeShader shader=new android.graphics.RuntimeShader(
                "uniform shader scene; uniform float2 extent; uniform float3 pill; " +
                "float3 lensAt(float2 p, float2 halfSize) { float r=halfSize.y; " +
                "float w=max(0.0, halfSize.x-r); float2 n=p-float2(clamp(p.x,-w,w),0); " +
                "float d=length(n); return float3(n/max(d,1.0),d/max(r,1.0)); } " +
                "half4 main(float2 p) { float2 q=p-extent*0.5; float3 outer=lensAt(q,extent*.5); " +
                "float3 inner=lensAt(float2(p.x-pill.x,q.y),pill.yz); " +
                "float e=smoothstep(0.53,1.0,outer.z); " +
                "float f=smoothstep(0.42,1.0,inner.z)*(1.0-smoothstep(0.99,1.08,inner.z)); " +
                "float2 uv=p-extent.y*(outer.xy*e*e*.165+inner.xy*f*f*.15); " +
                "half4 col=scene.eval(clamp(uv,float2(0),extent-float2(1))); " +
                "float2 light=float2(-.59,-.8); float shine=pow(e,3.0)*max(0.0,dot(outer.xy,light))*.66 " +
                "+ pow(f,3.0)*max(0.0,dot(inner.xy,light))*.65; " +
                "return mix(col,half4(1.0),half(min(shine,.82))); }");
        final RenderEffect blur;
        final RenderNode node;
        int width,height,lastLeft,lastRight,lastHeight;
        Lens(RenderEffect blur,RenderNode node) { this.blur=blur; this.node=node; }
        void update(int w,int h,int l,int r,int ph) {
            if (width==w && height==h && lastLeft==l && lastRight==r && lastHeight==ph) return;
            width=w; height=h; lastLeft=l; lastRight=r; lastHeight=ph;
            shader.setFloatUniform("extent",(float)w,(float)h);
            shader.setFloatUniform("pill",(l+r)*.5f,(r-l)*.5f,ph*.5f);
            node.setRenderEffect(RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(shader,"scene"),blur));
        }
    }
}
