package dev.local.linkchoice;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import de.robv.android.xposed.XSharedPreferences;
import org.json.JSONException;
import java.util.Collections;

final class HostRuleSync {
    private final Handler worker;
    private XSharedPreferences preferences;
    private String previous;
    private long nextCheck;

    HostRuleSync() {
        HandlerThread thread = new HandlerThread("LinkChoice rules", android.os.Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();
        worker = new Handler(thread.getLooper());
        refresh();
    }

    synchronized void refresh() {
        long now = SystemClock.elapsedRealtime();
        if (now < nextCheck) return;
        nextCheck = now + 1000;
        worker.post(() -> {
            try {
                if (preferences == null) preferences = new XSharedPreferences(BrowserActivity.PACKAGE, RuleBook.FILE);
                preferences.reload();
                String json = preferences.getString(RuleBook.KEY, null);
                if (json == null) {
                    RuleBook.hostRules = Collections.emptyList();
                    previous = null;
                } else if (!json.equals(previous)) {
                    RuleBook.hostRules = RuleBook.decode(json);
                    previous = json;
                }
            } catch (RuntimeException | JSONException | LinkageError unavailable) {
                preferences = null;
                previous = null;
                RuleBook.hostRules = Collections.emptyList();
            }
        });
    }
}
