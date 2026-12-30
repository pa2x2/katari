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

// Katari's model of the Android Open Source Project's PasswordTransformationMethod: it marks a field whose text the app
// hides, and hides text the same way itself, without showing the character typed last for a moment.

package android.text.method;

import android.graphics.Rect;
import android.view.View;

public class PasswordTransformationMethod implements TransformationMethod {
    private static final char DOT = '\u2022';

    private static PasswordTransformationMethod sInstance;

    public static PasswordTransformationMethod getInstance() {
        if (sInstance == null) {
            sInstance = new PasswordTransformationMethod();
        }
        return sInstance;
    }

    @Override
    public CharSequence getTransformation(CharSequence source, View view) {
        return String.valueOf(DOT).repeat(source.length());
    }

    @Override
    public void onFocusChanged(View view, CharSequence sourceText, boolean focused, int direction,
            Rect previouslyFocusedRect) {
    }
}
