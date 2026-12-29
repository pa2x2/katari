/*
 * Copyright (C) 2006 The Android Open Source Project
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

// Katari's model of the Android Open Source Project's SslErrorHandler: a page whose certificate fails is never shown

package android.webkit;

import android.os.Handler;
import android.os.Looper;

public class SslErrorHandler extends Handler {
    public SslErrorHandler(Looper looper) {
        super(looper);
    }

    public void proceed() {
        throw new RuntimeException("Stub!");
    }

    /** The load has failed already. */
    public void cancel() {
    }
}
