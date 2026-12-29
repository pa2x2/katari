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

// Katari's model of the Android Open Source Project's ColorDrawable, limited to a colour that fills its bounds.

package android.graphics.drawable;

import android.annotation.Nullable;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;

public class ColorDrawable extends Drawable {
    private int mBaseColor;
    private int mUseColor;
    private ColorFilter mColorFilter;

    public ColorDrawable() {
    }

    public ColorDrawable(int color) {
        setColor(color);
    }

    public int getColor() {
        return mUseColor;
    }

    public void setColor(int color) {
        if (mBaseColor != color || mUseColor != color) {
            mBaseColor = mUseColor = color;
            invalidateSelf();
        }
    }

    @Override
    public void draw(Canvas canvas) {
        Paint paint = new Paint();
        paint.setColor(mUseColor);
        paint.setColorFilter(mColorFilter);
        canvas.drawRect(getBounds(), paint);
    }

    @Override
    public int getAlpha() {
        return mUseColor >>> 24;
    }

    // As AOSP's: the colour's own alpha times the one set here
    @Override
    public void setAlpha(int alpha) {
        alpha += alpha >> 7;
        final int baseAlpha = mBaseColor >>> 24;
        final int useColor = (mBaseColor << 8 >>> 8) | ((baseAlpha * alpha >> 8) << 24);
        if (mUseColor != useColor) {
            mUseColor = useColor;
            invalidateSelf();
        }
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        mColorFilter = colorFilter;
        invalidateSelf();
    }

    @Override
    public ColorFilter getColorFilter() {
        return mColorFilter;
    }

    @Override
    @Deprecated
    public int getOpacity() {
        switch (mUseColor >>> 24) {
            case 255:
                return PixelFormat.OPAQUE;
            case 0:
                return PixelFormat.TRANSPARENT;
            default:
                return PixelFormat.TRANSLUCENT;
        }
    }
}
