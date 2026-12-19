package io.github.lp9258.linkchoice;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.util.AtomicFile;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Refresh only when opening Contributors. The profile supplies data, never the navigation target. */
final class Contributor {
    static final String PROFILE="https://www.coolapk.com/u/22673085";
    private static final String SNAPSHOT="女娲获奖作品";
    private static final Pattern NAME=Pattern.compile("查看的是\\s*「([^<>\\r\\n]{1,160}?)」的主页");
    private static final Pattern IMAGE=Pattern.compile(
            "//avatar\\.coolapk\\.com(/data/022/67/30/85_avatar_big\\.jpg(?:\\?t=[0-9]{1,18})?)[\"']");
    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor();
    private static final int MAX_IMAGE=1024*1024;
    private final Handler main=new Handler(Looper.getMainLooper());
    private String name;
    private Bitmap photo;
    private TextView label;
    private ImageView icon;

    void bind(TextView label,ImageView icon){
        this.label=label;
        this.icon=icon;
        Context c=label.getContext().getApplicationContext();
        if(name==null){
            SharedPreferences cache=c.getSharedPreferences("contributors",Context.MODE_PRIVATE);
            name=cache.getString("name",SNAPSHOT);
            WORKER.execute(()->refresh(c,cache));
        }
        label.setText(name);
        if(photo!=null)icon.setImageBitmap(photo);
        else icon.setImageResource(c.getResources().getIdentifier("contributor_22673085","drawable",c.getPackageName()));
    }

    private void refresh(Context context,SharedPreferences cache){
        AtomicFile file=new AtomicFile(new File(context.getCacheDir(),"contributor-22673085"));
        try {
            if(file.getBaseFile().length()<=MAX_IMAGE && file.getBaseFile().isFile())display(decode(file.readFully()));
        } catch(IOException | RuntimeException ignored){}
        try {
            String page=new String(fetch(PROFILE,256*1024),StandardCharsets.UTF_8);
            String current=parseName(page);
            if(current!=null){
                cache.edit().putString("name",current).apply();
                main.post(()->{name=current;label.setText(name);});
            }
            String url=avatarUrl(page);
            if(url==null)return;
            byte[] data=fetch(url,MAX_IMAGE);
            Bitmap bitmap=decode(data);
            if(bitmap==null)return;
            display(bitmap);
            FileOutputStream stream=file.startWrite();
            try {stream.write(data);file.finishWrite(stream);}
            catch(IOException failure){file.failWrite(stream);}
        } catch(IOException | RuntimeException unavailable){
            // A missing or rate-limited avatar must not replace a good cached picture.
        }
    }

    private void display(Bitmap bitmap){
        if(bitmap!=null)main.post(()->{photo=bitmap;icon.setImageBitmap(bitmap);});
    }

    static String parseName(String page){
        Matcher match=NAME.matcher(page);
        if(!match.find())return null;
        String value=Html.fromHtml(match.group(1),Html.FROM_HTML_MODE_LEGACY).toString().trim();
        return value.isEmpty() || value.length()>64 ? null : value;
    }

    static String avatarUrl(String page){
        Matcher match=IMAGE.matcher(page);
        return match.find()?"https://avatar.coolapk.com"+match.group(1):null;
    }

    private static Bitmap decode(byte[] data){
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(data,0,data.length,options);
        if(options.outWidth<1 || options.outHeight<1 || options.outWidth>4096 || options.outHeight>4096)return null;
        options.inJustDecodeBounds=false;
        options.inSampleSize=1;
        while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>512)options.inSampleSize*=2;
        return BitmapFactory.decodeByteArray(data,0,data.length,options);
    }

    private static byte[] fetch(String url,int limit) throws IOException {
        HttpURLConnection connection=(HttpURLConnection)new URL(url).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setConnectTimeout(3500);
        connection.setReadTimeout(4000);
        try{
            if(connection.getResponseCode()!=200 || connection.getContentLength()>limit)
                throw new IOException("Profile unavailable");
            try(InputStream in=connection.getInputStream();ByteArrayOutputStream data=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];
                for(int n;(n=in.read(buffer))!=-1;){
                    if(data.size()+n>limit)throw new IOException("Response too large");
                    data.write(buffer,0,n);
                }
                return data.toByteArray();
            }
        }finally{connection.disconnect();}
    }
}
