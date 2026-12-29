/*
 * Copyright (C) 2007 The Android Open Source Project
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

// Katari's model of the Android Open Source Project's Surface: where a virtual display is drawn, for an ImageReader

package android.view;

import app.katari.core.common.web.ExtensionPageScreen;

public class Surface {
    private final ExtensionPageScreen mScreen;

    /** Katari's: a surface that hands what is drawn on it to {@code screen}. */
    public Surface(ExtensionPageScreen screen) {
        mScreen = screen;
    }

    public ExtensionPageScreen getScreen() {
        return mScreen;
    }
}
