package io.github.lp9258.linkchoice;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Messenger;

/** Short-lived alternative to the live receiver for a user-initiated copy. */
public final class IslandService extends Service {
    @Override public IBinder onBind(Intent request){
        IslandReceiver.debug("service bind");
        return new Messenger(new Handler(IslandReceiver.Dispatch.handler.getLooper(),message->{
            if(message.sendingUid<0){IslandReceiver.debug("service no uid");return true;}
            String[] origins=getPackageManager().getPackagesForUid(message.sendingUid);
            // Reject shared UIDs: there is no unambiguous scoped sender in that case.
            if(origins!=null && origins.length==1){
                try{
                    Intent offer=message.obj instanceof Intent?(Intent)message.obj:
                            new Intent().putExtras(message.getData());
                    IslandReceiver.receive(this,offer,origins[0],message.sendingUid,"service",message.replyTo);
                }catch(RuntimeException malformed){IslandReceiver.debug("service invalid parcel");}
            }else IslandReceiver.debug("service ambiguous uid");
            return true;
        })).getBinder();
    }
}
