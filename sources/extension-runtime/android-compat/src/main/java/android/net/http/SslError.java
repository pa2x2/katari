/*
 * Copyright (C) 2010 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

// Katari's model of the Android Open Source Project's SslError: without the certificate, which no extension reads

package android.net.http;

import android.annotation.NonNull;

public class SslError {
    public static final int SSL_NOTYETVALID = 0;
    public static final int SSL_EXPIRED = 1;
    public static final int SSL_IDMISMATCH = 2;
    public static final int SSL_UNTRUSTED = 3;
    public static final int SSL_DATE_INVALID = 4;
    public static final int SSL_INVALID = 5;

    private final int mError;
    private final String mUrl;

    public SslError(int error, @NonNull String url) {
        mError = error;
        mUrl = url;
    }

    public String getUrl() {
        return mUrl;
    }

    public boolean hasError(int error) {
        return mError == error;
    }

    public int getPrimaryError() {
        return mError;
    }

    @Override
    public String toString() {
        return "primary error: " + mError + " on URL: " + mUrl;
    }
}
