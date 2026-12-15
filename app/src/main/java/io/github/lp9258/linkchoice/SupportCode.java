package io.github.lp9258.linkchoice;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapRegionDecoder;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import static io.github.lp9258.linkchoice.RuleBook.t;

/** Local artwork only. No payment payloads, network lookups or storage permissions. */
enum SupportCode {
    WECHAT("wechat", WebRoute.WECHAT, 290,438,698),
    ALIPAY("alipay", "com.eg.android.AlipayGphone", 287,753,606);

    static final int CREATE_FILE=3100;
    final String name, pkg;
    private final Rect preview;
    SupportCode(String name,String pkg,int x,int y,int side){
        this.name=name;
        this.pkg=pkg;
        this.preview=new Rect(x,y,x+side,y+side);
    }
    String label(){
        return this==WECHAT?t("微信支付","WeChat Pay"):t("支付宝","Alipay");
    }
    String app(){
        return this==WECHAT?t("微信","WeChat"):label();
    }
    private InputStream original(Context ctx) throws IOException {
        return ctx.getAssets().open("support/"+name+".png");
    }
    // Decode only the visible part of the poster. Keep the surrounding quiet zone white.
    Bitmap preview(Context ctx) throws IOException {
        try(InputStream input=original(ctx)){
            BitmapRegionDecoder decoder=BitmapRegionDecoder.newInstance(input,false);
            if(decoder==null)throw new IOException();
            try{
                Bitmap bitmap=decoder.decodeRegion(preview,null);
                if(bitmap==null)throw new IOException();
                return bitmap;
            }finally{decoder.recycle();}
        }
    }

    private String filename(){return "LinkChoice-"+name+".png";}

    void chooseDocument(Activity page){
        Intent file=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/png").putExtra(Intent.EXTRA_TITLE,filename());
        page.startActivityForResult(file,CREATE_FILE+ordinal());
    }

    // Android 10+ publishes only completed copies. On older versions the user picks a file.
    void save(ContentResolver resolver,Context ctx,Uri document) throws IOException {
        if(document!=null){
            write(resolver,ctx,document);
            return;
        }
        if(Build.VERSION.SDK_INT<29)throw new IOException();
        ContentValues values=new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME,filename());
        values.put(MediaStore.MediaColumns.MIME_TYPE,"image/png");
        values.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/LinkChoice");
        values.put(MediaStore.MediaColumns.IS_PENDING,1);
        Uri item=resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
        if(item==null)throw new IOException();
        try{
            write(resolver,ctx,item);
            values.clear();
            values.put(MediaStore.MediaColumns.IS_PENDING,0);
            if(resolver.update(item,values,null,null)!=1)throw new IOException();
        }catch(IOException|RuntimeException failure){
            try{resolver.delete(item,null,null);}catch(RuntimeException ignored){}
            throw failure;
        }
    }
    private void write(ContentResolver resolver,Context ctx,Uri dest) throws IOException {
        try(InputStream input=original(ctx);OutputStream output=resolver.openOutputStream(dest,"w")){
            if(output==null)throw new IOException();
            byte[] buffer=new byte[16384];
            int n;
            while((n=input.read(buffer))!=-1)output.write(buffer,0,n);
        }
    }
}
