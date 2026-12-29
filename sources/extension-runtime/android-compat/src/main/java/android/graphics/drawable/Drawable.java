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

// Katari's model of the Android Open Source Project's Drawable, limited to the drawables extensions make themselves:
// their bounds, state and callback, and what a subclass draws with. Nothing is inflated or read from resources here.

package android.graphics.drawable;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PorterDuff;
import android.graphics.Rect;

import java.lang.ref.WeakReference;
import java.util.Arrays;

public abstract class Drawable {
    private int[] mStateSet = new int[0];
    private int mLevel;
    private int mChangingConfigurations;
    private Rect mBounds = new Rect();
    private WeakReference<Callback> mCallback;
    private boolean mVisible = true;

    public interface Callback {
        void invalidateDrawable(@NonNull Drawable who);

        void scheduleDrawable(@NonNull Drawable who, @NonNull Runnable what, long when);

        void unscheduleDrawable(@NonNull Drawable who, @NonNull Runnable what);
    }

    public static abstract class ConstantState {
        public abstract @NonNull Drawable newDrawable();

        public @NonNull Drawable newDrawable(@Nullable Resources res) {
            return newDrawable();
        }

        public @NonNull Drawable newDrawable(@Nullable Resources res, @Nullable Resources.Theme theme) {
            return newDrawable(res);
        }

        public abstract int getChangingConfigurations();

        public boolean canApplyTheme() {
            return false;
        }
    }

    public abstract void draw(@NonNull Canvas canvas);

    public abstract void setAlpha(int alpha);

    public abstract void setColorFilter(@Nullable ColorFilter colorFilter);

    @Deprecated
    public abstract int getOpacity();

    public void setBounds(int left, int top, int right, int bottom) {
        if (mBounds.left == left && mBounds.top == top && mBounds.right == right && mBounds.bottom == bottom) {
            return;
        }
        if (!mBounds.isEmpty()) {
            invalidateSelf();
        }
        mBounds.set(left, top, right, bottom);
        onBoundsChange(mBounds);
    }

    public void setBounds(@NonNull Rect bounds) {
        setBounds(bounds.left, bounds.top, bounds.right, bounds.bottom);
    }

    public final void copyBounds(@NonNull Rect bounds) {
        bounds.set(mBounds);
    }

    public final @NonNull Rect copyBounds() {
        return new Rect(mBounds);
    }

    public final @NonNull Rect getBounds() {
        return mBounds;
    }

    public @NonNull Rect getDirtyBounds() {
        return getBounds();
    }

    public void setChangingConfigurations(int configs) {
        mChangingConfigurations = configs;
    }

    public int getChangingConfigurations() {
        return mChangingConfigurations;
    }

    public void setFilterBitmap(boolean filter) {
    }

    public boolean isFilterBitmap() {
        return false;
    }

    public final void setCallback(@Nullable Callback cb) {
        mCallback = cb != null ? new WeakReference<>(cb) : null;
    }

    public @Nullable Callback getCallback() {
        return mCallback != null ? mCallback.get() : null;
    }

    public void invalidateSelf() {
        final Callback callback = getCallback();
        if (callback != null) {
            callback.invalidateDrawable(this);
        }
    }

    public void scheduleSelf(@NonNull Runnable what, long when) {
        final Callback callback = getCallback();
        if (callback != null) {
            callback.scheduleDrawable(this, what, when);
        }
    }

    public void unscheduleSelf(@NonNull Runnable what) {
        final Callback callback = getCallback();
        if (callback != null) {
            callback.unscheduleDrawable(this, what);
        }
    }

    public int getAlpha() {
        return 0xFF;
    }

    public void setColorFilter(int color, @NonNull PorterDuff.Mode mode) {
        throw new RuntimeException("Stub!");
    }

    public void setTint(int tintColor) {
        throw new RuntimeException("Stub!");
    }

    public @Nullable ColorFilter getColorFilter() {
        return null;
    }

    public void clearColorFilter() {
        setColorFilter(null);
    }

    public boolean isStateful() {
        return false;
    }

    public boolean setState(@NonNull final int[] stateSet) {
        if (!Arrays.equals(mStateSet, stateSet)) {
            mStateSet = stateSet;
            return onStateChange(stateSet);
        }
        return false;
    }

    public @NonNull int[] getState() {
        return mStateSet;
    }

    public void jumpToCurrentState() {
    }

    public @NonNull Drawable getCurrent() {
        return this;
    }

    public final boolean setLevel(int level) {
        if (mLevel != level) {
            mLevel = level;
            return onLevelChange(level);
        }
        return false;
    }

    public final int getLevel() {
        return mLevel;
    }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = mVisible != visible;
        if (changed) {
            mVisible = visible;
            invalidateSelf();
        }
        return changed;
    }

    public final boolean isVisible() {
        return mVisible;
    }

    protected boolean onStateChange(@NonNull int[] state) {
        return false;
    }

    protected boolean onLevelChange(int level) {
        return false;
    }

    protected void onBoundsChange(@NonNull Rect bounds) {
    }

    public int getIntrinsicWidth() {
        return -1;
    }

    public int getIntrinsicHeight() {
        return -1;
    }

    public int getMinimumWidth() {
        return Math.max(getIntrinsicWidth(), 0);
    }

    public int getMinimumHeight() {
        return Math.max(getIntrinsicHeight(), 0);
    }

    public boolean getPadding(@NonNull Rect padding) {
        padding.set(0, 0, 0, 0);
        return false;
    }

    public @NonNull Drawable mutate() {
        return this;
    }

    public @Nullable ConstantState getConstantState() {
        return null;
    }
}
