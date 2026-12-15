package io.github.lp9258.linkchoice;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;

public final class BrowserActivity extends Activity {
    static final String PACKAGE = "io.github.lp9258.linkchoice";
    static final String SHORT = PACKAGE + ".SHORT";

    private static Intent view(Uri uri) {
        return new Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE);
    }

    static Intent defaultBrowser(Context caller, Uri address) {
        Intent open = view(address);
        Intent probe = view(Uri.parse(address.getScheme() + "://browser-check.invalid/"));
        ResolveInfo app = caller.getPackageManager().resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY);
        if (app != null && app.activityInfo != null && app.activityInfo.exported && app.match != 0) {
            return open.setComponent(new ComponentName(app.activityInfo.packageName, app.activityInfo.name));
        }
        // Let Android resolve the browser even when the caller cannot enumerate installed apps.
        // The selector controls resolution; the browser receives the real URL in the outer intent.
        open.setSelector(probe);
        return open;
    }

    static void openDefault(Activity source, Uri address) {
        openSelected(source, defaultBrowser(source, address));
    }

    // Both external menu rows represent the same explicit foreground user gesture.
    static void openSelected(Activity source, Intent open) {
        if (WebRoute.QQ.equals(source.getPackageName())) {
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent selected = PendingIntent.getActivity(source, 0, open,
                    PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            try {
                selected.send();
            } catch (PendingIntent.CanceledException canceled) {
                source.startActivity(open);
            }
        } else {
            source.startActivity(open);
        }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setResult(RESULT_CANCELED);
        Uri address = WebRoute.webUri(getIntent().getDataString());
        if (SHORT.equals(getIntent().getAction()) && address!=null) {
            String pkg=getIntent().getStringExtra("pkg");
            if(NativeLinks.shortLink(pkg,address)
                    && IslandReceiver.consume(getIntent().getStringExtra("grant"),pkg)){
                RuleBook.Rule rule=RuleBook.match(RuleBook.local(this),address.toString(),address,true);
                if(rule!=null && pkg.equals(rule.pkg)){
                    AppRoute route=AppRoute.find(this,address.toString(),address,rule);
                    if(route!=null){route.open(this,true,ok->finish());return;}
                }
            }
        }
        finish();
    }

    @Override protected void onPause(){
        super.onPause();
        if(AppRoute.cancelPending(this))finish();
    }
}
