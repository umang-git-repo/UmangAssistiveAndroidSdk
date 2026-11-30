package com.negd.umangwebview.utils;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebView;

import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Access control for the WebView JavaScript bridge.
 * addJavascriptInterface() exposes the bridge objects to every page (and every
 * frame) the WebView loads. Each @JavascriptInterface method therefore asks this
 * guard whether the page currently committed in the main frame may call it.
 * Two levels:
 *   FIRST_PARTY - UMANG's own web origins only. Used for methods that read or
 *                 write session/identity data (tokens, profile, mobile number,
 *                 NSSO payload, stored key-values).
 *   PARTNER     - first-party origins plus the named sites in PARTNER_HOSTS.
 *                 Used for device capabilities (camera, file picker, RD scanner,
 *                 location, downloads). These sites never receive session or
 *                 identity data.
 * This list controls who may CALL the native bridge. It does not control which
 * sites may be opened in the WebView: any https page still loads, it simply gets
 * no bridge unless its host is listed here.
 * A call is allowed only when BOTH of these are on an allowed https origin:
 *   1. the last main-frame URL reported as committed (doUpdateVisitedHistory), and
 *   2. WebView.getUrl() read on the UI thread at the time of the call.
 * (1) stops a page that has started a navigation to a trusted URL from calling
 * the bridge while it is still the live document; (2) is a second reading that
 * does not depend on callback delivery.
 * Known limit: the check is on the main-frame origin. A cross-origin iframe inside
 * an allowed page still sees the bridge. Allowed pages must not embed untrusted
 * frames (enforce with CSP frame-src), and the long-term fix is to move the bridge
 * to WebViewCompat.addWebMessageListener, which checks the calling frame's origin.
 */
public final class BridgeOriginGuard {

    public enum Level {FIRST_PARTY, PARTNER}

    private static final String TAG = "BridgeOriginGuard";

    /** UMANG web origins: the domain itself and any sub-domain, https only. */
    private static final String[] FIRST_PARTY_DOMAINS = {
            "umang.gov.in"
    };

    /** Other UMANG-owned hosts. Exact host (or its www. form) only, no sub-domains. */
    private static final String[] FIRST_PARTY_HOSTS = {
            "umangapp.in",
            "web.umangapp.in"
    };

    /**
     * Sites outside UMANG that may use the device-capability bridge methods.
     * Exact host (or its www. form) only, no sub-domains. Add a site here only if
     * its pages really call the bridge; a site that just needs to open in the
     * WebView does not belong in this list. Never add a broad suffix such as
     * "gov.in", or a host that serves other people's content (for example
     * google.com), because every page shown under that host would get the bridge.
     */
    private static final String[] PARTNER_HOSTS = {
            "india.gov.in",
            "mygov.in",
            "digilocker.gov.in",
            "merit.gov.in",
            "jeevanpramaan.gov.in",
            "nvsp.in",
            "pib.gov.in",
            "ora.digitalindiacorporation.in",
            "tathya.uidai.gov.in",
            "dh8hame9z1tr1.cloudfront.net"
    };

    private static final long UI_CHECK_TIMEOUT_MS = 5000;

    /** A JS callback must be a plain function reference such as cb or app.handlers.onDone. */
    private static final Pattern SAFE_CALLBACK =
            Pattern.compile("^[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*$");
    private static final int MAX_CALLBACK_LENGTH = 128;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Both fields are read and written on the UI thread only.
    private WeakReference<WebView> webViewRef = new WeakReference<>(null);
    private String committedUrl;

    /** Call on the UI thread once the WebView exists, before the bridge objects are added. */
    public void attach(WebView webView) {
        webViewRef = new WeakReference<>(webView);
    }

    /** Call on the UI thread from WebViewClient.doUpdateVisitedHistory(). */
    public void onMainFrameCommitted(String url) {
        committedUrl = url;
    }

    /** Safe to call from the JavaBridge thread or from the UI thread. Fails closed. */
    public boolean isAllowed(final Level level) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return checkOnUiThread(level);
        }
        FutureTask<Boolean> task = new FutureTask<>(new Callable<Boolean>() {
            @Override
            public Boolean call() {
                return checkOnUiThread(level);
            }
        });
        mainHandler.post(task);
        try {
            return Boolean.TRUE.equals(task.get(UI_CHECK_TIMEOUT_MS, TimeUnit.MILLISECONDS));
        } catch (Exception e) {
            task.cancel(false);
            LogUtil.d(TAG, "Bridge call blocked: origin check did not complete");
            return false;
        }
    }

    private boolean checkOnUiThread(Level level) {
        WebView webView = webViewRef.get();
        if (webView == null) {
            return false;
        }
        String visibleUrl = webView.getUrl();
        boolean allowed = matches(committedUrl, level) && matches(visibleUrl, level);
        if (!allowed) {
            LogUtil.d(TAG, "Bridge call blocked (" + level + "): committed=" + hostOf(committedUrl)
                    + " visible=" + hostOf(visibleUrl));
        }
        return allowed;
    }

    static boolean matches(String url, Level level) {
        String host = httpsHostOf(url);
        if (host == null) {
            return false;
        }
        if (inDomains(host, FIRST_PARTY_DOMAINS) || inHosts(host, FIRST_PARTY_HOSTS)) {
            return true;
        }
        return level == Level.PARTNER && inHosts(host, PARTNER_HOSTS);
    }

    /** Lower-cased host of an https URL with no user-info part, else null. */
    private static String httpsHostOf(String url) {
        if (url == null || url.indexOf('\\') >= 0) {
            return null;
        }
        try {
            Uri uri = Uri.parse(url);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo() != null) {
                return null;
            }
            String host = uri.getHost();
            if (host == null || host.isEmpty()) {
                return null;
            }
            host = host.toLowerCase(Locale.ROOT);
            if (host.endsWith(".")) {
                host = host.substring(0, host.length() - 1);
            }
            return host;
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean inDomains(String host, String[] domains) {
        for (String domain : domains) {
            if (host.equals(domain) || host.endsWith("." + domain)) {
                return true;
            }
        }
        return false;
    }

    private static boolean inHosts(String host, String[] hosts) {
        for (String allowed : hosts) {
            if (host.equals(allowed) || host.equals("www." + allowed)) {
                return true;
            }
        }
        return false;
    }

    private static String hostOf(String url) {
        if (url == null) {
            return "null";
        }
        try {
            return String.valueOf(Uri.parse(url).getHost());
        } catch (Exception e) {
            return "unparseable";
        }
    }

    /**
     * Callback names supplied by a page are later concatenated into
     * "javascript:" + name + "(...)". UMANG's own pages are trusted and may pass any
     * callback, exactly as before. Any other allowed site must pass a plain function
     * reference, so it cannot smuggle script that would later run inside a UMANG
     * page and reach the first-party methods. A null or empty name means no callback.
     */
    public boolean areCallbacksAllowed(String... names) {
        if (arePlainCallbacks(names) || isAllowed(Level.FIRST_PARTY)) {
            return true;
        }
        LogUtil.d(TAG, "Bridge call blocked: callback is not a plain function reference");
        return false;
    }

    static boolean arePlainCallbacks(String... names) {
        if (names == null) {
            return true;
        }
        for (String name : names) {
            if (name == null || name.isEmpty()) {
                continue;
            }
            if (name.length() > MAX_CALLBACK_LENGTH || !SAFE_CALLBACK.matcher(name).matches()) {
                return false;
            }
        }
        return true;
    }

    /** Link schemes a page may never hand to another app through the bridge. */
    private static final String[] BLOCKED_LINK_SCHEMES = {
            "file", "content", "javascript", "data", "blob", "about", "intent",
            "android-app", "android.resource"
    };

    /**
     * Used before a page-supplied link is passed to an Intent. Web links and ordinary
     * app links (tel:, mailto:, market:, upi: and so on) are allowed as before; links
     * that could expose local files or run script are refused.
     */
    public static boolean isLinkAllowed(String url) {
        if (url == null) {
            return false;
        }
        try {
            String scheme = Uri.parse(url.trim()).getScheme();
            if (scheme == null) {
                return false;
            }
            scheme = scheme.toLowerCase(Locale.ROOT);
            for (String blocked : BLOCKED_LINK_SCHEMES) {
                if (blocked.equals(scheme)) {
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
