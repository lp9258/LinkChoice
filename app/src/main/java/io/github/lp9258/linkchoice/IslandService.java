package io.github.lp9258.linkchoice;

import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Messenger;

/** Short-lived alternative to the live receiver for a user-initiated copy. */
public final class IslandService extends Service {
    @Override public IBinder onBind(Intent request){
        if(Build.VERSION.SDK_INT<34)return null;
        return new Messenger(new Handler(Looper.getMainLooper(),message->{
            if(!(message.obj instanceof Intent) || message.sendingUid<0)return true;
            String[] origins=getPackageManager().getPackagesForUid(message.sendingUid);
            // Reject shared UIDs: there is no unambiguous scoped sender in that case.
            if(origins!=null && origins.length==1)
                IslandReceiver.receive(this,(Intent)message.obj,origins[0],message.sendingUid);
            return true;
        })).getBinder();
    }
}
