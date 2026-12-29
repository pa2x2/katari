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

// Katari's model of the Android Open Source Project's Display: a virtual one, which a Presentation shows on

package android.view;

import java.nio.ByteBuffer;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

public final class Display {
    private final int mWidth;
    private final int mHeight;
    private final Set<Runnable> mPresentations = new CopyOnWriteArraySet<>();
    private volatile Surface mSurface;

    /** Katari's: a virtual display {@code width} by {@code height} pixels large, drawn on {@code surface}. */
    public Display(int width, int height, Surface surface) {
        mWidth = width;
        mHeight = height;
        mSurface = surface;
    }

    public int getWidth() {
        return mWidth;
    }

    public int getHeight() {
        return mHeight;
    }

    /** Katari's: what the display shows changed, as {@code ExtensionPageScreen.onPainted} tells it. */
    public void onPainted(ByteBuffer pixels, int width, int height) {
        Surface surface = mSurface;
        if (surface != null) {
            surface.getScreen().onPainted(pixels, width, height);
        }
    }

    /** Katari's: runs {@code cancel} once the display is released; false where it is already. */
    public boolean addPresentation(Runnable cancel) {
        mPresentations.add(cancel);
        return mSurface != null;
    }

    /** Katari's: a presentation {@link #addPresentation added} before is gone. */
    public void removePresentation(Runnable cancel) {
        mPresentations.remove(cancel);
    }

    /** Katari's: nothing is drawn on its surface any more, and its presentations are cancelled. */
    public void release() {
        mSurface = null;
        mPresentations.forEach(Runnable::run);
    }
}
