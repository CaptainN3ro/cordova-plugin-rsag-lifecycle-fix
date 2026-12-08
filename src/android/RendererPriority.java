package org.lifecyclefix.cordova;

import android.os.Build;
import android.view.View;
import android.webkit.WebView;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.apache.cordova.LOG;
import org.json.JSONArray;

/**
 * 1) Haelt den WebView-Renderer-Prozess so wichtig wie die App selbst, auch wenn der
 *    WebView nicht sichtbar ist (Geraet gesperrt). Ohne das stuft Android den Renderer
 *    im Hintergrund als "cached" ein und friert ihn ein.
 *
 * 2) Stellt die Aktion "resumeWebView" bereit: Setzt einen im Hintergrund pausierten
 *    WebView fort (onResume + resumeTimers). Wird beim Nacht-Sync aufgerufen, damit
 *    JS-Timer und Netzwerk-Requests im gesperrten Zustand weiterlaufen.
 */
public class RendererPriority extends CordovaPlugin {

    private static final String TAG = "RendererPriority";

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
        return false;
    }
}
