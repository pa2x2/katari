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

// Katari's model of the Android Open Source Project's Window, limited to what extensions do with a dialog's: it keeps the
// attributes set on it. How the dialog looks is the app's, so of those the dialog heeds only being seen through
// (android.app.Dialog), by which extensions hide one they keep open.

package android.view;

import android.annotation.NonNull;
import android.content.Context;
import android.graphics.drawable.Drawable;

public abstract class Window {
    private final Context mContext;
    private final WindowManager.LayoutParams mWindowAttributes = new WindowManager.LayoutParams();

    public Window(Context context) {
        mContext = context;
    }

    public final Context getContext() {
        return mContext;
    }

    public final WindowManager.LayoutParams getAttributes() {
        return mWindowAttributes;
    }

    public void setAttributes(WindowManager.LayoutParams a) {
        mWindowAttributes.copyFrom(a);
        onAttributesChanged(mWindowAttributes);
    }

    protected abstract void onAttributesChanged(WindowManager.LayoutParams attributes);

    public void addFlags(int flags) {
        setFlags(flags, flags);
    }

    public void clearFlags(int flags) {
        setFlags(0, flags);
    }

    public void setFlags(int flags, int mask) {
        mWindowAttributes.flags = (mWindowAttributes.flags & ~mask) | (flags & mask);
        onAttributesChanged(mWindowAttributes);
    }

    public void setLayout(int width, int height) {
        mWindowAttributes.width = width;
        mWindowAttributes.height = height;
        onAttributesChanged(mWindowAttributes);
    }

    public void setGravity(int gravity) {
        mWindowAttributes.gravity = gravity;
        onAttributesChanged(mWindowAttributes);
    }

    public void setType(int type) {
        mWindowAttributes.type = type;
        onAttributesChanged(mWindowAttributes);
    }

    public void setFormat(int format) {
        mWindowAttributes.format = format;
        onAttributesChanged(mWindowAttributes);
    }

    public void setWindowAnimations(int resId) {
        mWindowAttributes.windowAnimations = resId;
        onAttributesChanged(mWindowAttributes);
    }

    public void setSoftInputMode(int mode) {
        mWindowAttributes.softInputMode = mode;
        onAttributesChanged(mWindowAttributes);
    }

    public void setDimAmount(float amount) {
        mWindowAttributes.dimAmount = amount;
        onAttributesChanged(mWindowAttributes);
    }

    public void setBackgroundDrawable(Drawable drawable) {
    }

    public void setBackgroundDrawableResource(int resId) {
    }

    public void setElevation(float elevation) {
    }

    // No feature changes how the app's dialogs look
    public boolean requestFeature(int featureId) {
        return false;
    }

    @NonNull
    @Override
    public String toString() {
        return "Window(" + mWindowAttributes + ")";
    }
}
