package io.github.lp9258.linkchoice;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.Base64;
import android.util.LruCache;
import java.io.ByteArrayOutputStream;

/** Host package visibility varies. Store one small icon per enabled destination in LSPosed's
 * local snapshot. Never include icons in rule exports, cloud data or the editable local file. */
final class TargetIcon {
    static final int BUDGET=144*1024;
    private static final LruCache<String,String> cache=new LruCache<>(64);
    static String make(Context context,String pkg){
        try{
            ApplicationInfo info=context.getPackageManager().getApplicationInfo(pkg,0);
            String key=pkg+"@"+info.sourceDir;
            String last=cache.get(key);
            if(last!=null)return last;
            Drawable drawable=info.loadIcon(context.getPackageManager()).mutate();
            for(int edge:new int[]{80,48}){
                Bitmap icon=Bitmap.createBitmap(edge,edge,Bitmap.Config.ARGB_8888);
                drawable.setBounds(0,0,edge,edge);
                drawable.draw(new Canvas(icon));
                if(!visible(icon))return null;
                ByteArrayOutputStream buffer=new ByteArrayOutputStream();
                if(!icon.compress(Bitmap.CompressFormat.WEBP,94,buffer) || buffer.size()>12288)continue;
                String data=Base64.encodeToString(buffer.toByteArray(),Base64.NO_WRAP);
                cache.put(key,data);
                return data;
            }
        }catch(Exception ignored){}
        return null;
    }
    static Drawable local(Context ctx,ApplicationInfo app){
        try{
            Drawable drawable=app.loadIcon(ctx.getPackageManager()).mutate();
            Bitmap b=Bitmap.createBitmap(80,80,Bitmap.Config.ARGB_8888);
            drawable.setBounds(0,0,80,80);
            drawable.draw(new Canvas(b));
            return visible(b)?new BitmapDrawable(ctx.getResources(),b):null;
        }catch(RuntimeException ignored){return null;}
    }
    private static boolean visible(Bitmap b){
        int w=b.getWidth(), h=b.getHeight();
        int[] pixels=new int[w*h];
        b.getPixels(pixels,0,w,0,0,w,h);
        for(int pixel:pixels)if((pixel>>>24)>32)return true;
        return false;
    }
    static Drawable letter(Context ctx,String name){
        String clean=name==null?"":name.trim();
        String value=clean.isEmpty()?"↗":clean.substring(0,clean.offsetByCodePoints(0,1)).toUpperCase(java.util.Locale.ROOT);
        Bitmap b=Bitmap.createBitmap(80,80,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(b);
        android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Palette.DAY[Math.floorMod(clean.hashCode(),Palette.DAY.length)]);
        canvas.drawRoundRect(0,0,80,80,22,22,paint);
        paint.setColor(0xffffffff);paint.setTextSize(45);paint.setFakeBoldText(true);
        paint.setTextAlign(android.graphics.Paint.Align.CENTER);
        canvas.drawText(value,40,40-(paint.ascent()+paint.descent())/2,paint);
        return new BitmapDrawable(ctx.getResources(),b);
    }
    static Drawable get(Context ctx,String data){
        if(data==null || data.isEmpty() || data.length()>16384)return null;
        try{
            byte[] bytes=Base64.decode(data,Base64.NO_WRAP);
            BitmapFactory.Options config=new BitmapFactory.Options();
            config.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(bytes,0,bytes.length,config);
            if(config.outWidth<1 || config.outHeight<1 || config.outWidth>80 || config.outHeight>80)return null;
            Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
            return bitmap==null || !visible(bitmap)?null:new BitmapDrawable(ctx.getResources(),bitmap);
        }catch(RuntimeException ignored){return null;}
    }
}
