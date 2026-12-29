package org.chromium.support_lib_glue;

import app.katari.extension.compat.webkit.WebViewSupportLibraryKt;

import java.lang.reflect.InvocationHandler;

// Where AndroidX's WebKit library, and extensions that do without it, look for what Android's web view offers beyond
// the SDK's classes. They find it by its name and this method's.
public class SupportLibReflectionUtil {
    public static InvocationHandler createWebViewProviderFactory() {
        return WebViewSupportLibraryKt.webViewProviderFactory();
    }
}
