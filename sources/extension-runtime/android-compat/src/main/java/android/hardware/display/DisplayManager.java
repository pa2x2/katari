/*
 * Copyright (C) 2012 The Android Open Source Project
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

// Katari's model of the Android Open Source Project's DisplayManager: the virtual displays an extension draws a web
// view on out of the user's sight. One shows at the app's own density, whatever density it is made with

package android.hardware.display;

import android.view.Display;
import android.view.Surface;

public final class DisplayManager {
    public static final DisplayManager INSTANCE = new DisplayManager();

    public static final int VIRTUAL_DISPLAY_FLAG_PRESENTATION = 1 << 1;
    public static final int VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY = 1 << 3;

    private DisplayManager() {
    }

    public VirtualDisplay createVirtualDisplay(
            String name, int width, int height, int densityDpi, Surface surface, int flags) {
        // Any other would show the screen or be seen by other apps
        if ((flags & VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY) == 0
                || (flags & ~(VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY | VIRTUAL_DISPLAY_FLAG_PRESENTATION)) != 0) {
            throw new RuntimeException("Stub!");
        }
        if (!surface.isSize(width, height)) {
            throw new UnsupportedOperationException("Desktop draws a virtual display only on a surface of its size");
        }
        return new VirtualDisplay(new Display(width, height, surface));
    }
}
