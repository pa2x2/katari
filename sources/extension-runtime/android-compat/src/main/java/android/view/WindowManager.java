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

// Katari's model of the Android Open Source Project's WindowManager, limited to the attributes of a dialog's window, which
// android.view.Window keeps; no window is ever added to one here. Constants are left out, as the compiler puts their
// values into the code that names them.

package android.view;

import android.os.IBinder;

public interface WindowManager extends ViewManager {
    class InvalidDisplayException extends RuntimeException {
        public InvalidDisplayException() {
        }

        public InvalidDisplayException(String name) {
            super(name);
        }
    }

    class BadTokenException extends RuntimeException {
        public BadTokenException() {
        }

        public BadTokenException(String name) {
            super(name);
        }
    }

    class LayoutParams extends ViewGroup.LayoutParams {
        public int x;
        public int y;
        public float horizontalWeight;
        public float verticalWeight;
        public int type = 2; // TYPE_APPLICATION
        public int flags;
        public int softInputMode;
        public int gravity;
        public float horizontalMargin;
        public float verticalMargin;
        public int format = -1; // PixelFormat.OPAQUE
        public int windowAnimations;
        public float alpha = 1.0f;
        public float dimAmount = 1.0f;
        public float screenBrightness = -1.0f;
        public float buttonBrightness = -1.0f;
        public int rotationAnimation;
        public IBinder token;
        public String packageName;
        public int screenOrientation = -1; // SCREEN_ORIENTATION_UNSPECIFIED
        public float preferredRefreshRate;
        public int preferredDisplayModeId;
        public int systemUiVisibility;
        public int layoutInDisplayCutoutMode;

        private CharSequence mTitle;

        public LayoutParams() {
            super(MATCH_PARENT, MATCH_PARENT);
        }

        public LayoutParams(int _type) {
            this();
            type = _type;
        }

        public LayoutParams(int _type, int _flags) {
            this(_type);
            flags = _flags;
        }

        public LayoutParams(int _type, int _flags, int _format) {
            this(_type, _flags);
            format = _format;
        }

        public LayoutParams(int w, int h, int _type, int _flags, int _format) {
            this(_type, _flags, _format);
            width = w;
            height = h;
        }

        public LayoutParams(int w, int h, int xpos, int ypos, int _type, int _flags, int _format) {
            this(w, h, _type, _flags, _format);
            x = xpos;
            y = ypos;
        }

        public final void setTitle(CharSequence title) {
            mTitle = title;
        }

        public final CharSequence getTitle() {
            return mTitle != null ? mTitle : "";
        }

        /** Android returns which attributes changed; here nothing asks, so it is always all of them. */
        public final int copyFrom(LayoutParams o) {
            width = o.width;
            height = o.height;
            x = o.x;
            y = o.y;
            horizontalWeight = o.horizontalWeight;
            verticalWeight = o.verticalWeight;
            type = o.type;
            flags = o.flags;
            softInputMode = o.softInputMode;
            gravity = o.gravity;
            horizontalMargin = o.horizontalMargin;
            verticalMargin = o.verticalMargin;
            format = o.format;
            windowAnimations = o.windowAnimations;
            alpha = o.alpha;
            dimAmount = o.dimAmount;
            screenBrightness = o.screenBrightness;
            buttonBrightness = o.buttonBrightness;
            rotationAnimation = o.rotationAnimation;
            token = o.token;
            packageName = o.packageName;
            screenOrientation = o.screenOrientation;
            preferredRefreshRate = o.preferredRefreshRate;
            preferredDisplayModeId = o.preferredDisplayModeId;
            systemUiVisibility = o.systemUiVisibility;
            layoutInDisplayCutoutMode = o.layoutInDisplayCutoutMode;
            mTitle = o.mTitle;
            return -1;
        }

        @Override
        public String toString() {
            return "{(" + x + "," + y + ")(" + sizeToString(width) + "x" + sizeToString(height) + ") flags=0x"
                    + Integer.toHexString(flags) + " alpha=" + alpha + "}";
        }
    }
}
