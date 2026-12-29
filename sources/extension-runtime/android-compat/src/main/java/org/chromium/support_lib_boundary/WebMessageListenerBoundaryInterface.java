package org.chromium.support_lib_boundary;

import android.net.Uri;
import android.webkit.WebView;

import java.lang.reflect.InvocationHandler;

// Chromium's, by whose name AndroidX's WebKit library finds the method called in its own copy
public interface WebMessageListenerBoundaryInterface {
    void onPostMessage(WebView view, InvocationHandler message, Uri sourceOrigin, boolean isMainFrame,
            InvocationHandler replyProxy);
}
