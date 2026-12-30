/*
 * Copyright (C) 2013 The Android Open Source Project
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

// Katari's model of the Android Open Source Project's ImageReader: it reads what a virtual display shows

package android.media;

import android.annotation.Nullable;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.view.Surface;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Only the last image drawn is kept until it is taken, as only {@link #acquireLatestImage()} takes one. Its pixels are
 * in one of a few buffers used again and again: one for each image held at once, one for the image not taken yet and
 * one for the next, which is drawn meanwhile.
 */
public class ImageReader implements AutoCloseable {
    private static final int BYTES_PER_PIXEL = 4;

    private final int mWidth;
    private final int mHeight;
    private final int mMaxImages;
    private final Surface mSurface;

    // All guarded by this
    private final ArrayDeque<ByteBuffer> mFree = new ArrayDeque<>();
    private final Set<SurfaceImage> mAcquired = new HashSet<>();
    @Nullable
    private ByteBuffer mLatest;
    private boolean mClosed;
    @Nullable
    private OnImageAvailableListener mListener;
    @Nullable
    private Handler mListenerHandler;
    // Whether the listener is yet to be called, which takes the image that is the latest then
    private boolean mListenerPosted;

    // Only on the thread that paints
    private final int[] mRow;

    public static ImageReader newInstance(int width, int height, int format, int maxImages) {
        if (format != PixelFormat.RGBA_8888) {
            throw new UnsupportedOperationException("Desktop reads images in RGBA_8888 only, not format " + format);
        }
        return new ImageReader(width, height, maxImages);
    }

    private ImageReader(int width, int height, int maxImages) {
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException("The image dimensions must be positive");
        }
        if (maxImages < 1) {
            throw new IllegalArgumentException("Maximum outstanding image count must be at least 1");
        }
        mWidth = width;
        mHeight = height;
        mMaxImages = maxImages;
        mRow = new int[width];
        mSurface = new Surface(this::onPainted, width, height);
    }

    public Surface getSurface() {
        return mSurface;
    }

    /** Without a handler, the listener is called on the calling thread's looper. */
    public synchronized void setOnImageAvailableListener(
            @Nullable OnImageAvailableListener listener, @Nullable Handler handler) {
        mListener = listener;
        mListenerHandler = listener == null || handler != null ? handler : new Handler();
        mListenerPosted = false;
    }

    @Nullable
    public synchronized Image acquireLatestImage() {
        if (mAcquired.size() >= mMaxImages) {
            throw new IllegalStateException("maxImages (" + mMaxImages
                    + ") has already been acquired, call #close before acquiring more.");
        }
        if (mLatest == null) {
            return null;
        }
        SurfaceImage image = new SurfaceImage(mLatest);
        mLatest = null;
        mAcquired.add(image);
        return image;
    }

    @Override
    public synchronized void close() {
        mClosed = true;
        mListener = null;
        mListenerHandler = null;
        mLatest = null;
        mFree.clear();
        Set.copyOf(mAcquired).forEach(SurfaceImage::close);
    }

    // On Chromium's thread
    private void onPainted(ByteBuffer pixels, int width, int height) {
        // A page that hasn't taken on the display's size yet
        if (width != mWidth || height != mHeight) {
            return;
        }
        ByteBuffer buffer;
        synchronized (this) {
            if (mClosed) {
                return;
            }
            buffer = mFree.poll();
        }
        if (buffer == null) {
            buffer = ByteBuffer.allocateDirect(width * height * BYTES_PER_PIXEL).order(ByteOrder.nativeOrder());
        }
        copyAsRgba(pixels, buffer);
        synchronized (this) {
            if (mClosed) {
                return;
            }
            ByteBuffer replaced = mLatest;
            mLatest = buffer;
            if (replaced != null) {
                mFree.add(replaced);
            }
            if (mListener != null && !mListenerPosted) {
                OnImageAvailableListener listener = mListener;
                mListenerPosted = mListenerHandler.post(() -> onImageAvailable(listener));
            }
        }
    }

    private void onImageAvailable(OnImageAvailableListener listener) {
        synchronized (this) {
            // Another was set meanwhile
            if (listener != mListener) {
                return;
            }
            mListenerPosted = false;
        }
        listener.onImageAvailable(this);
    }

    private void copyAsRgba(ByteBuffer bgra, ByteBuffer rgba) {
        IntBuffer from = bgra.duplicate().rewind().order(ByteOrder.BIG_ENDIAN).asIntBuffer();
        IntBuffer to = rgba.duplicate().order(ByteOrder.BIG_ENDIAN).asIntBuffer();
        for (int y = 0; y < mHeight; y++) {
            from.get(mRow);
            for (int x = 0; x < mWidth; x++) {
                int pixel = mRow[x];
                int alpha = pixel & 0xff;
                if (alpha != 0xff) {
                    // Chromium leaves a page without a background see-through, which Android's web view shows on white
                    pixel += (0xff - alpha) * 0x01010101;
                }
                mRow[x] = pixel & 0x00ff00ff | pixel >>> 16 & 0xff00 | (pixel & 0xff00) << 16;
            }
            to.put(mRow);
        }
    }

    public interface OnImageAvailableListener {
        void onImageAvailable(ImageReader reader);
    }

    private final class SurfaceImage extends Image {
        private final ByteBuffer mPixels;
        // The extension's own, as it moves the position and limit of what it reads
        private final ByteBuffer mPlane;
        private boolean mImageClosed;

        SurfaceImage(ByteBuffer pixels) {
            mPixels = pixels;
            mPlane = pixels.duplicate().order(ByteOrder.nativeOrder());
        }

        @Override
        public int getWidth() {
            checkOpen();
            return mWidth;
        }

        @Override
        public int getHeight() {
            checkOpen();
            return mHeight;
        }

        @Override
        public Plane[] getPlanes() {
            checkOpen();
            return new Plane[] {new SurfacePlane()};
        }

        @Override
        public void close() {
            synchronized (ImageReader.this) {
                if (mImageClosed) {
                    return;
                }
                mImageClosed = true;
                mAcquired.remove(this);
                if (!mClosed) {
                    mFree.add(mPixels);
                }
            }
        }

        private void checkOpen() {
            synchronized (ImageReader.this) {
                if (mImageClosed) {
                    throw new IllegalStateException("Image is already closed");
                }
            }
        }

        private final class SurfacePlane extends Plane {
            @Override
            public ByteBuffer getBuffer() {
                checkOpen();
                return mPlane;
            }

            @Override
            public int getRowStride() {
                return mWidth * BYTES_PER_PIXEL;
            }

            @Override
            public int getPixelStride() {
                return BYTES_PER_PIXEL;
            }
        }
    }
}
