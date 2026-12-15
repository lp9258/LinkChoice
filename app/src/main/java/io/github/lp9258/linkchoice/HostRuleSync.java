package io.github.lp9258.linkchoice;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.content.SharedPreferences;
import org.json.JSONException;
import java.util.Collections;

final class HostRuleSync {
    private final Handler worker;
    private SharedPreferences preferences;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(prefs,key)->{ synchronized(this){nextCheck=0;} refresh(); };
    private String previous;
    private long nextCheck;
    private boolean queued;

    HostRuleSync() {
        HandlerThread thread = new HandlerThread("LinkChoice rules", android.os.Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();
        worker = new Handler(thread.getLooper());
        refresh();
    }

    void afterInitialLoad(Runnable action) {
        worker.post(action);
    }

    synchronized void refresh() {
        long now = SystemClock.elapsedRealtime();
        if (queued || now < nextCheck) return;
        queued=true;
        nextCheck = now + 1000;
        worker.post(() -> {
            synchronized(HostRuleSync.this){queued=false;}
            try {
                if (preferences == null) {
                    preferences=Hooks.api.getRemotePreferences(RuleBook.FILE);
                    preferences.registerOnSharedPreferenceChangeListener(listener);
                }
                RuleBook.options(preferences);
                String json = preferences.getString(RuleBook.KEY, null);
                if (json == null) {
                    RuleBook.hostRules = Collections.emptyList();
                    previous = null;
                } else if (!json.equals(previous)) {
                    RuleBook.hostRules = RuleBook.decode(json);
                    previous = json;
                }
            } catch (RuntimeException | JSONException | LinkageError unavailable) {
                if(preferences!=null)try{preferences.unregisterOnSharedPreferenceChangeListener(listener);}
                catch(RuntimeException | LinkageError ignored){}
                preferences = null;
                previous = null;
                RuleBook.hostRules = Collections.emptyList();
            }
        });
    }
}
