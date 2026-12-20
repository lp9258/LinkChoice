package io.github.lp9258.linkchoice;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.Canvas;
import io.github.lp9258.linkchoice.glass.GlassLensRenderer;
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
    enum Icon { HOME, RULES, LAB, LINK, ARROW, PLUS, SHIELD, REFRESH, EDIT, SEARCH, NEXT, CLOSE, APPS, SETTINGS, COPY, CLOUD, HEART, POWER, GLOBE, MOON, EYE, DOCK, FEEDBACK, PEOPLE, PALETTE, BELL, WINDOW }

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
                case PALETTE:
                    Path palette=new Path();
                    palette.moveTo(12,22);palette.cubicTo(-1,22,-2,2,12,2);
                    palette.cubicTo(24,2,25,16,17,15);palette.cubicTo(10,14,20,22,12,22);
                    c.drawPath(palette,pen);
                    c.drawCircle(7,12,.75f,pen);c.drawCircle(10,7,.75f,pen);c.drawCircle(16,8,.75f,pen);
                    break;
                case BELL:
                    Path bell=new Path();
                    bell.moveTo(3,17);bell.cubicTo(7,13,2,4,12,3);bell.cubicTo(22,4,17,13,21,17);
                    bell.close();c.drawPath(bell,pen);c.drawArc(9,17,15,22,25,130,false,pen);break;
                case PEOPLE:
                    c.drawCircle(9,8,3.6f,pen);
                    c.drawArc(2,14,16,25,180,180,false,pen);
                    c.drawArc(12,4.5f,19,11.5f,-90,180,false,pen);
                    c.drawArc(10,14,22,25,-80,80,false,pen);break;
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
                case WINDOW:
                    c.drawRoundRect(2,4,22,20,4,4,pen);line(c,2,9,22,9);break;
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
        private final int shadow;
        Links(Context c,int key,int heroStart) {
            super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            shadow=(heroStart & 0x00FFFFFF) | 0x45000000;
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
                paint.setColor(0x22FFFFFF); paint.setStrokeWidth(.55f); c.drawPath(wave,paint);
            }
            c.scale(.81f,.81f); c.rotate(-42);
            paint.setStyle(Paint.Style.STROKE);
            // Two overlapping glass links with one strand passing under the other.
            for (int i=0;i<3;i++) {
                c.save();
                if (i==2) c.clipRect(-16,-22,18,1);
                int x=i==1?18:-18;
                paint.setStrokeWidth(10); paint.setColor(shadow);
                c.drawRoundRect(x-26,-13,x+26,17,15,15,paint);
                paint.setStrokeWidth(9); paint.setColor(0xFFFFFFFF); paint.setShader(glass);
                c.drawRoundRect(x-26,-15,x+26,15,15,15,paint); paint.setShader(null);
                paint.setStrokeWidth(1); paint.setColor(0xC2FFFFFF);
                c.drawRoundRect(x-30,-19,x+30,19,19,19,paint);
                paint.setColor(0x75FFFFFF); c.drawRoundRect(x-22,-11,x+22,11,11,11,paint);
                c.restore();
            }
            c.restore();
        }
    }

    static final class SwitchThumb extends android.graphics.drawable.Drawable {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int size;
        private final boolean dark;
        SwitchThumb(int size,boolean dark) {this.size=size;this.dark=dark;paint.setColor(0xFFFFFFFF);}
        @Override public boolean isStateful(){return dark;}
        @Override protected boolean onStateChange(int[] state){
            if(!dark)return false;
            int color=0xFFFFFFFF;
            for(int attr:state)if(attr==android.R.attr.state_checked)color=0xff151925;
            if(color==paint.getColor())return false;
            paint.setColor(color);invalidateSelf();return true;
        }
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
        private boolean dirty=true;
        private final boolean reduced;
        void sceneChanged() {dirty=true;invalidate();}
        @Override public void onWindowFocusChanged(boolean focused){
            super.onWindowFocusChanged(focused);
            // Redraw the entire lens once when a modal window opens or closes.
            if(frost!=null){
                if(focused)sceneChanged();else invalidate();
            }
        }
        void setFloating(boolean value) {
            floating=value;
            if (!floating) {
                setElevation(0);setClipToOutline(false);
                setBackgroundColor(0);surface.setCornerRadius(0f);
            }
        }
        void selectTab(int index) {
            dirty=true;
            if (motion!=null) motion.cancel();
            stretch=0;
            if (!isLaidOut() || position==index || reduced || !ValueAnimator.areAnimatorsEnabled()) {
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
            if(Build.VERSION.SDK_INT>=31 && frost!=null)frost.release();
            dirty=true;
            super.onDetachedFromWindow();
        }
        Dock(Context c, View scene, boolean dark, int radius, int accent) {
            super(c);
            this.scene=scene;
            android.os.PowerManager power=c.getSystemService(android.os.PowerManager.class);
            reduced=power!=null && power.isPowerSaveMode();
            this.dark=dark;
            density=c.getResources().getDisplayMetrics().density;
            setWillNotDraw(false);
            GradientDrawable outline=new GradientDrawable();
            outline.setCornerRadius(radius);
            outline.setColor(dark?0x11161B22:0x0AFFFFFF);
            setBackground(outline); setClipToOutline(true); setElevation(density*10);
            // Keep the cast shadow independent of the almost transparent glass fill.
            setOutlineProvider(new android.view.ViewOutlineProvider(){
                @Override public void getOutline(View v,android.graphics.Outline shape){
                    shape.setRoundRect(0,0,v.getWidth(),v.getHeight(),v.getHeight()*.5f);
                    shape.setAlpha(dark?.68f:.50f);
                }
            });
            if (Build.VERSION.SDK_INT>=28) {
                setOutlineAmbientShadowColor(dark?0xFF000000:0xFF45505B);
                setOutlineSpotShadowColor(dark?0xFF000000:0xFF556977);
            }
            surface=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,dark
                    ?new int[]{0x573F4857,0x30141B25,0x4A27303F}
                    :new int[]{0x65FFFFFF,0x15F6FAFF,0x3DDCEAFF});
            surface.setCornerRadius(radius);
            // The lens is already tinted. Keep enough neutral frost behind the
            // selected label when high-contrast list content scrolls under it.
            int base=Palette.mix(dark?0xFF161A22:0xFFFFFFFF,accent,dark?.08f:.06f)&0xFFFFFF;
            selection=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,dark
                    ?new int[]{0x68404A59,base|0x76000000,base|0x86000000}
                    :new int[]{0x8CFFFFFF,base|0x70000000,base|0x90000000});
            selection.setCornerRadius(radius);
            if(Build.VERSION.SDK_INT>=31 && !reduced) {
                try {frost=new Frost(density,dark,accent);}
                catch(RuntimeException | LinkageError unsupported){frost=null;}
            }
            if(frost==null)opaqueSurface();
            // A pressed row behind the dock can invalidate just a sliver of the
            // window. Keep the two refracting nodes in one complete dock-sized
            // layer so the ripple's damage rect cannot crop their input.
            else if(Build.VERSION.SDK_INT>=33)setLayerType(View.LAYER_TYPE_HARDWARE,null);
            rim.setStyle(Paint.Style.STROKE);
        }
        private void opaqueSurface(){
            surface.setColors(dark?new int[]{0xFB2B3139,0xF51B2028}:new int[]{0xFBFFFFFF,0xF5EEF2F7});
        }
        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
            super.onSizeChanged(w,h,oldW,oldH);
            dirty=true;
            if (w==0 || h==0) return;
            rim.setShader(new LinearGradient(0,0,0,h,dark
                    ?new int[]{0xA2FFFFFF,0x26FFFFFF,0x174B5565,0x66B6C2CA}
                    :new int[]{0xFFFFFFFF,0xB6FFFFFF,0x51597391,0xF5FFFFFF},
                    new float[]{0,.20f,.72f,1},Shader.TileMode.CLAMP));
        }
        @Override protected void onDraw(Canvas canvas) {
            if (getChildCount()==0) return;
            float size=(getWidth()-getPaddingLeft()-getPaddingRight())/(float)getChildCount();
            float center=getPaddingLeft()+size*(position+.5f);
            float half=size*(.5f+stretch);
            int left=Math.max(getPaddingLeft(),Math.round(center-half));
            int right=Math.min(getWidth()-getPaddingRight(),Math.round(center+half));
            int top=getPaddingTop(),bottom=getHeight()-getPaddingBottom();
            if (Build.VERSION.SDK_INT>=31 && frost!=null) {
                try {
                    if(!canvas.isHardwareAccelerated())opaqueSurface();
                    else {
                        frost.draw(canvas,scene,this,left,right,Math.round(size),dirty);
                        dirty=false;
                    }
                } catch (RuntimeException | LinkageError unavailable) {
                    frost.release();frost=null;opaqueSurface();
                }
            }
            surface.setBounds(0,0,getWidth(),getHeight());surface.draw(canvas);
            float inset=density*.68f, r=getHeight()/2f-inset;
            rim.setStrokeWidth(inset*2);
            if(floating)canvas.drawRoundRect(inset,inset,getWidth()-inset,getHeight()-inset,r,r,rim);
            else canvas.drawLine(0,inset,getWidth(),inset,rim);
            selection.setBounds(left,top,right,bottom);selection.draw(canvas);
            r=(bottom-top)/2f;
            rim.setStrokeWidth(density*1.05f);rim.setAlpha(dark?175:218);
            canvas.drawRoundRect(left,top,right,bottom,r,r,rim);
            rim.setAlpha(255);
        }
    }

    /** Only the bottom strip is recorded, at a bounded resolution. The two lenses
     * reuse this blurred strip, even while the selection translates and stretches. */
    @android.annotation.TargetApi(31)
    private static final class Frost {
        final Paint veil=new Paint();
        final RenderNode strip=new RenderNode("LinkChoice dock backdrop");
        final RenderNode shell=new RenderNode("LinkChoice dock shell");
        final RenderNode tab=new RenderNode("LinkChoice dock selection");
        final boolean dark;
        final int accent;
        final float scale;
        int width,height,pillWidth,pillHeight,offsetX,offsetY;
        float lastCenter=Float.NaN;
        boolean optics=Build.VERSION.SDK_INT>=33;

        Frost(float density,boolean dark,int accent) {
            this.dark=dark;this.accent=accent;
            veil.setColor(dark?0x8F151A22:0x66FCFDFF);
            scale=Math.min(1f,1.5f/density);
            float blur=4.2f*density*scale;
            strip.setRenderEffect(RenderEffect.createBlurEffect(blur,blur,Shader.TileMode.CLAMP));
        }
        void draw(Canvas out,View scene,Dock dock,int left,int right,int baseWidth,boolean dirty) {
            int w=Math.max(1,Math.round(dock.getWidth()*scale)),h=Math.max(1,Math.round(dock.getHeight()*scale));
            int pw=Math.max(1,Math.round(baseWidth*scale));
            int ph=Math.max(1,Math.round((dock.getHeight()-dock.getPaddingTop()-dock.getPaddingBottom())*scale));
            int dx=scene.getLeft()-dock.getLeft()-scene.getScrollX();
            int dy=scene.getTop()-dock.getTop()-scene.getScrollY();
            if(width!=w || height!=h || pillWidth!=pw || pillHeight!=ph || !strip.hasDisplayList()){
                width=w;height=h;pillWidth=pw;pillHeight=ph;
                strip.setPosition(0,0,w,h);
                dirty=true;
                if (optics) {
                    try {
                        shell.setPosition(0,0,w,h);
                        tab.setPosition(0,0,pw,ph);
                        shell.setRenderEffect(GlassLensRenderer.dockEffect(w,h,dock.floating,false,dark,accent));
                        tab.setRenderEffect(GlassLensRenderer.dockEffect(pw,ph,true,true,dark,accent));
                        lastCenter=Float.NaN;
                    }catch(RuntimeException | LinkageError unavailable){optics=false;}
                }
            }
            if(dirty || dx!=offsetX || dy!=offsetY){
                offsetX=dx;offsetY=dy;
                Canvas c=strip.beginRecording();
                try{
                    c.drawColor(dark?0xFF101317:0xFFF3F5F8);
                    c.scale(scale,scale);c.translate(dx,dy);
                    scene.draw(c);
                }finally{strip.endRecording();}
                if(optics){
                    Canvas base=shell.beginRecording();
                    try{base.drawRenderNode(strip);}finally{shell.endRecording();}
                    lastCenter=Float.NaN;
                }
            }
            int saved=out.save();
            try {
                out.scale(dock.getWidth()/(float)w,dock.getHeight()/(float)h);
                if(!optics || !dock.hasWindowFocus()){
                    // Behind a modal, reuse the blurred strip without resampling a
                    // clipped backdrop. Keep the same tint, outline and selection.
                    out.drawRenderNode(strip);
                    if(optics)out.drawRect(0,0,w,h,veil);
                    return;
                }
                out.drawRenderNode(shell);
                float center=(left+right)*.5f*scale,top=(h-ph)*.5f;
                if(center!=lastCenter || !tab.hasDisplayList()){
                    Canvas c=tab.beginRecording();
                    try{c.translate(pw*.5f-center,-top);c.drawRenderNode(strip);}
                    finally{tab.endRecording();}
                    lastCenter=center;
                }
                out.translate(left*scale,top);
                out.scale((right-left)*scale/pw,1f);
                out.drawRenderNode(tab);
            }finally{out.restoreToCount(saved);}
        }
        void release(){
            tab.discardDisplayList();shell.discardDisplayList();strip.discardDisplayList();
        }
    }
}
