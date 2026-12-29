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

// Katari's model of AOSP's Matrix, over Java's affine transform: it has no perspective

package android.graphics;

import java.awt.geom.AffineTransform;

public class Matrix {
    private final AffineTransform mTransform = new AffineTransform();

    public boolean postTranslate(float dx, float dy) {
        return post(AffineTransform.getTranslateInstance(dx, dy));
    }

    public boolean postScale(float sx, float sy) {
        return post(AffineTransform.getScaleInstance(sx, sy));
    }

    public boolean postScale(float sx, float sy, float px, float py) {
        AffineTransform scale = AffineTransform.getTranslateInstance(px, py);
        scale.scale(sx, sy);
        scale.translate(-px, -py);
        return post(scale);
    }

    // "Post" on Android is what follows this matrix, which Java calls preconcatenating
    private boolean post(AffineTransform next) {
        mTransform.preConcatenate(next);
        return true;
    }

    AffineTransform getTransform() {
        return new AffineTransform(mTransform);
    }
}
