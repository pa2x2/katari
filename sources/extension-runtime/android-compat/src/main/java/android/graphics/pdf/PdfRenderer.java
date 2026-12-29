/*
 * Copyright (C) 2014 The Android Open Source Project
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

// Katari's model of the Android Open Source Project's PdfRenderer, over the app's own PDF reader

package android.graphics.pdf;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.os.ParcelFileDescriptor;
import app.katari.core.pdf.PdfDocument;
import app.katari.core.pdf.PdfOpenException;
import java.awt.image.DataBufferInt;
import java.io.IOException;

public final class PdfRenderer implements AutoCloseable {
    private final ParcelFileDescriptor mInput;
    private final PdfDocument mDocument;
    private boolean mClosed;
    private Page mCurrentPage;

    /** Closes the descriptor along with itself, unless it can't be made. */
    public PdfRenderer(@NonNull ParcelFileDescriptor fileDescriptor) throws IOException {
        mInput = fileDescriptor;
        try {
            mDocument = PdfDocument.Companion.open(fileDescriptor.getFd());
        } catch (PdfOpenException.Protected e) {
            throw new SecurityException("password required or unsupported security scheme", e);
        }
    }

    @Override
    public void close() {
        throwIfClosed();
        throwIfPageOpened();
        mClosed = true;
        mDocument.close();
        try {
            mInput.close();
        } catch (IOException e) {
            // Nothing was written through it
        }
    }

    public int getPageCount() {
        throwIfClosed();
        return mDocument.getPageCount();
    }

    public Page openPage(int index) {
        throwIfClosed();
        throwIfPageOpened();
        if (index < 0 || index >= mDocument.getPageCount()) throw new IllegalArgumentException("Invalid page index");
        float[] size = mDocument.pageSize(index);
        if (size == null) throw new IllegalStateException("cannot load page");
        mCurrentPage = new Page(index, (int) size[0], (int) size[1]);
        return mCurrentPage;
    }

    private void throwIfClosed() {
        if (mClosed) throw new IllegalStateException("Already closed");
    }

    private void throwIfPageOpened() {
        if (mCurrentPage != null) throw new IllegalStateException("Current page not closed");
    }

    public final class Page implements AutoCloseable {
        public static final int RENDER_MODE_FOR_DISPLAY = 1;
        public static final int RENDER_MODE_FOR_PRINT = 2;

        private final int mIndex;
        private final int mWidth;
        private final int mHeight;

        private Page(int index, int width, int height) {
            mIndex = index;
            mWidth = width;
            mHeight = height;
        }

        public int getIndex() {
            return mIndex;
        }

        public int getWidth() {
            return mWidth;
        }

        public int getHeight() {
            return mHeight;
        }

        /** Draws the page over what the bitmap shows, as on Android, but only onto all of it and as for a screen. */
        public void render(@NonNull Bitmap destination, @Nullable Rect destClip, @Nullable Matrix transform,
                           int renderMode) {
            throwIfPageClosed();
            if (destination.getConfig() != Bitmap.Config.ARGB_8888) {
                throw new IllegalArgumentException("Unsupported pixel format");
            }
            if (renderMode != RENDER_MODE_FOR_DISPLAY) {
                throw new UnsupportedOperationException("PdfRenderer.Page.render for anything but a screen");
            }
            if (destClip != null || transform != null) {
                throw new UnsupportedOperationException("PdfRenderer.Page.render to a part of the bitmap");
            }
            // A long page's bitmap is too large to copy for nothing
            int[] pixels = ((DataBufferInt) destination.getImage().getRaster().getDataBuffer()).getData();
            if (!mDocument.drawPage(mIndex, pixels, destination.getWidth(), destination.getHeight(), false)) {
                throw new IllegalStateException("cannot draw page");
            }
        }

        @Override
        public void close() {
            throwIfPageClosed();
            mCurrentPage = null;
        }

        private void throwIfPageClosed() {
            throwIfClosed();
            if (mCurrentPage != this) throw new IllegalStateException("Already closed");
        }
    }
}
