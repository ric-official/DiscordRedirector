package com.redirect.discordpopup;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

/**
 * Invisible redirector. Shows up in Samsung Game Booster's pop-up apps list,
 * opens Discord in the same pop-up window (same bounds), then closes itself.
 */
public class RedirectActivity extends Activity {

    private static final String DISCORD_PACKAGE = "com.discord";
    private static final String KEY_LAUNCHED = "launched";
    private static final long FALLBACK_CLOSE_MS = 4000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean launched = false;
    private boolean closing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        launched = savedInstanceState != null && savedInstanceState.getBoolean(KEY_LAUNCHED, false);
        if (!launched) {
            launchDiscord();
        }
    }

    private void launchDiscord() {
        Intent intent = getPackageManager().getLaunchIntentForPackage(DISCORD_PACKAGE);
        if (intent == null) {
            Toast.makeText(this, R.string.discord_missing, Toast.LENGTH_LONG).show();
            handler.postDelayed(this::close, 1500);
            return;
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        // Inside a pop-up / multi-window: ask for Discord to open in the exact same window bounds.
        Bundle options = null;
        if (isInMultiWindowMode()) {
            Rect bounds = new Rect(getWindowManager().getCurrentWindowMetrics().getBounds());
            if (!bounds.isEmpty()) {
                options = ActivityOptions.makeBasic().setLaunchBounds(bounds).toBundle();
            }
        }

        try {
            startActivity(intent, options);
            launched = true;
            // Normal path: onTopResumedActivityChanged(false) fires once Discord takes focus.
            // This is only a safety net in case that callback never arrives.
            handler.postDelayed(this::close, FALLBACK_CLOSE_MS);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.discord_missing, Toast.LENGTH_LONG).show();
            handler.postDelayed(this::close, 1500);
        }
    }

    /** Discord has taken focus -> the hand-off worked, so remove this redirector. */
    @Override
    public void onTopResumedActivityChanged(boolean isTopResumedActivity) {
        super.onTopResumedActivityChanged(isTopResumedActivity);
        if (!isTopResumedActivity && launched) {
            close();
        }
    }

    private void close() {
        if (closing) {
            return;
        }
        closing = true;
        handler.removeCallbacksAndMessages(null);
        finishAndRemoveTask();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_LAUNCHED, launched);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
