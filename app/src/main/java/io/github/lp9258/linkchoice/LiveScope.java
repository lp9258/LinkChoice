package io.github.lp9258.linkchoice;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import java.util.HashSet;
import java.util.Set;
import java.util.function.IntConsumer;

/** Samples responding package identities without starting applications or reading their content. */
final class LiveScope {
    private static final String PING = BrowserActivity.PACKAGE + ".PING_LOADED";
    private static final String PERMISSION = BrowserActivity.PACKAGE + ".permission.PROBE";
    private final Context ctx;
    private final IntConsumer display;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Set<String> packages = new HashSet<>();
    private final Messenger reply;
    private boolean active, collecting;
    private int generation;

    LiveScope(Context ctx, Set<String> allowed, IntConsumer display) {
        this.ctx=ctx; this.display=display;
        reply=new Messenger(new Handler(Looper.getMainLooper(), message -> {
            if (!active || message.arg1!=generation) return true;
            try{
                PendingIntent identity=message.getData().getParcelable("identity");
                if (identity!=null && identity.getCreatorUid()==message.sendingUid
                        && allowed.contains(identity.getCreatorPackage()) && packages.add(identity.getCreatorPackage()) && !collecting)
                    display.accept(packages.size());
            }catch(RuntimeException invalid){ /* ignore malformed replies */ }
            return true;
        }));
    }

    void start() {
        if (active) return;
        active=true;
        poll.run();
    }
    void stop() {
        active=false;
        generation++;
        ui.removeCallbacksAndMessages(null);
    }
    private final Runnable poll=new Runnable() {
        public void run() {
            if (!active) return;
            generation++;
            packages.clear();
            collecting=true;
            ctx.sendBroadcast(new Intent(PING).addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY | Intent.FLAG_RECEIVER_FOREGROUND)
                    .putExtra("round",generation).putExtra("reply",reply));
            ui.postDelayed(() -> { collecting=false; display.accept(packages.size()); },1200);
            ui.postDelayed(this,5000);
        }
    };
    static void listen(Context ctx) {
        BroadcastReceiver receiver=new BroadcastReceiver() {
            public void onReceive(Context host, Intent ping) {
                try {
                    Messenger recipient=ping.getParcelableExtra("reply");
                    if (recipient==null) return;
                    PendingIntent identity=PendingIntent.getBroadcast(host,0,
                            new Intent(PING+".IDENTITY").setPackage(host.getPackageName()),PendingIntent.FLAG_IMMUTABLE);
                    Message msg=Message.obtain();
                    msg.arg1=ping.getIntExtra("round",0);
                    msg.getData().putParcelable("identity",identity);
                    recipient.send(msg);
                } catch (RemoteException | RuntimeException ignored) { }
            }
        };
        try {
            if (Build.VERSION.SDK_INT>=33)
                ctx.registerReceiver(receiver,new IntentFilter(PING),PERMISSION,null,Context.RECEIVER_EXPORTED);
            else ctx.registerReceiver(receiver,new IntentFilter(PING),PERMISSION,null);
        } catch (RuntimeException unavailable) { /* Link handling works independently. */ }
    }
}
