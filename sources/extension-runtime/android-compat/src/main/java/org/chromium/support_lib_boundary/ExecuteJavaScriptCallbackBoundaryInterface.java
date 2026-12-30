package org.chromium.support_lib_boundary;

// Chromium's, by whose name AndroidX's WebKit library finds the method called in its own copy
public interface ExecuteJavaScriptCallbackBoundaryInterface {
    void onSuccess(String result);

    void onFailure(int errorType, String errorMessage);
}
