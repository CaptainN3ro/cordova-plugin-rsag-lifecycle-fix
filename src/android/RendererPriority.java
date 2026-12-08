package org.lifecyclefix.cordova;

import android.os.Build;
import android.view.View;
import android.webkit.WebView;

import org.apache.cordova.CordovaPlugin;
import org.apache.cordova.LOG;

/**
 * Haelt den WebView-Renderer-Prozess so wichtig wie die App selbst, auch wenn der
 * WebView nicht sichtbar ist (Geraet gesperrt). Ohne das stuft Android den Renderer
 * im Hintergrund als "cached" ein und friert ihn ein - JS-Timer und Netzwerk-Requests
 * stehen dann still, obwohl die App einen Hintergrund-Job ausfuehrt.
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
}
