package org.lifecyclefix.cordova;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebView;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.apache.cordova.LOG;
import org.json.JSONArray;

/**
 * 1) Haelt den WebView-Renderer-Prozess so wichtig wie die App selbst (auch unsichtbar).
 * 2) "resumeWebView": setzt einen pausierten WebView fort (onResume + resumeTimers).
 * 3) "wakeScreen":   schaltet den Bildschirm ein und zeigt die App ueber dem Sperrbildschirm,
 *                    damit der WebView sichtbar ist und normal arbeitet (Nacht-Sync).
 * 4) "releaseScreen": nimmt das wieder zurueck; der Bildschirm geht nach dem normalen
 *                    Timeout aus, der Sperrbildschirm bleibt bestehen.
 */
public class RendererPriority extends CordovaPlugin {

    private static final String TAG = "RendererPriority";
    private static final long MAX_SCREEN_MS = 10 * 60 * 1000L;   // Sicherheitsgrenze: 10 Minuten

    private PowerManager.WakeLock screenLock;

    @Override
    protected void pluginInitialize() {
        cordova.getActivity().runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    View view = webView.getView();
                    if (view instanceof WebView && Build.VERSION.SDK_INT >= 26) {
                        ((WebView) view).setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false);
                        LOG.d(TAG, "Renderer-Prioritaet gesetzt: IMPORTANT, waivedWhenNotVisible=false");
                    } else {
                        LOG.d(TAG, "Renderer-Prioritaet nicht gesetzt (kein android.webkit.WebView oder API < 26)");
                    }
                } catch (Exception e) {
                    LOG.e(TAG, "Renderer-Prioritaet konnte nicht gesetzt werden", e);
                }
            }
        });
    }

    @Override
    public boolean execute(String action, JSONArray args, final CallbackContext callbackContext) {
        if ("resumeWebView".equals(action)) {
            cordova.getActivity().runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        View view = webView.getView();
                        if (view instanceof WebView) {
                            WebView wv = (WebView) view;
                            wv.onResume();
                            wv.resumeTimers();
                            LOG.d(TAG, "WebView fortgesetzt (onResume + resumeTimers)");
                            callbackContext.success();
                        } else {
                            callbackContext.error("Kein android.webkit.WebView");
                        }
                    } catch (Exception e) {
                        LOG.e(TAG, "WebView konnte nicht fortgesetzt werden", e);
                        callbackContext.error(e.getMessage());
                    }
                }
            });
            return true;
        }

        if ("wakeScreen".equals(action)) {
            final Activity activity = cordova.getActivity();
            activity.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (Build.VERSION.SDK_INT >= 27) {
                            activity.setShowWhenLocked(true);
                            activity.setTurnScreenOn(true);
                            activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                        } else {
                            activity.getWindow().addFlags(
                                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                                  | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                                  | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                        }

                        PowerManager pm = (PowerManager) activity.getSystemService(Context.POWER_SERVICE);
                        if (screenLock == null) {
                            screenLock = pm.newWakeLock(
                                    PowerManager.SCREEN_DIM_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                                    "rsag:nightsync");
                            screenLock.setReferenceCounted(false);
                        }
                        screenLock.acquire(MAX_SCREEN_MS);

                        LOG.d(TAG, "Bildschirm geweckt, App ueber Sperrbildschirm");
                        callbackContext.success();
                    } catch (Exception e) {
                        LOG.e(TAG, "Bildschirm konnte nicht geweckt werden", e);
                        callbackContext.error(e.getMessage());
                    }
                }
            });
            return true;
        }

        if ("releaseScreen".equals(action)) {
            final Activity activity = cordova.getActivity();
            activity.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (Build.VERSION.SDK_INT >= 27) {
                            activity.setShowWhenLocked(false);
                            activity.setTurnScreenOn(false);
                            activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                        } else {
                            activity.getWindow().clearFlags(
                                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                                  | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                                  | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                        }
                        if (screenLock != null && screenLock.isHeld()) {
                            screenLock.release();
                        }
                        LOG.d(TAG, "Bildschirm freigegeben");
                        callbackContext.success();
                    } catch (Exception e) {
                        LOG.e(TAG, "Bildschirm konnte nicht freigegeben werden", e);
                        callbackContext.error(e.getMessage());
                    }
                }
            });
            return true;
        }

        return false;
    }
}
