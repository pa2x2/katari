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

// Katari's model of AOSP's Path, over Java's

package android.graphics;

import android.annotation.NonNull;
import java.awt.Shape;
import java.awt.geom.Path2D;

public class Path {
    private final Path2D.Float mPath = new Path2D.Float();

    public enum Direction {
        CW,
        CCW,
    }

    public void reset() {
        mPath.reset();
    }

    public void moveTo(float x, float y) {
        mPath.moveTo(x, y);
    }

    public void lineTo(float x, float y) {
        start();
        mPath.lineTo(x, y);
    }

    public void quadTo(float x1, float y1, float x2, float y2) {
        start();
        mPath.quadTo(x1, y1, x2, y2);
    }

    public void close() {
        if (mPath.getCurrentPoint() != null) {
            mPath.closePath();
        }
    }

    public void addRect(float left, float top, float right, float bottom, @NonNull Direction dir) {
        moveTo(left, top);
        if (dir == Direction.CW) {
            lineTo(right, top);
            lineTo(right, bottom);
            lineTo(left, bottom);
        } else {
            lineTo(left, bottom);
            lineTo(right, bottom);
            lineTo(right, top);
        }
        close();
    }

    // Android draws from the origin when nothing says where a path starts, where Java throws
    private void start() {
        if (mPath.getCurrentPoint() == null) {
            mPath.moveTo(0, 0);
        }
    }

    Shape getShape() {
        return mPath;
    }
}
