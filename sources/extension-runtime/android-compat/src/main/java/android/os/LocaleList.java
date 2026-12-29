/*
 * Copyright (C) 2015 The Android Open Source Project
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

// Katari's model of the Android Open Source Project's LocaleList: the languages, without matching or parcels

package android.os;

import android.annotation.IntRange;
import android.annotation.NonNull;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;

public final class LocaleList {
    private final Locale[] mList;

    public LocaleList(@NonNull Locale... list) {
        for (Locale locale : list) {
            if (locale == null) throw new NullPointerException("list contains null");
        }
        mList = new LinkedHashSet<>(Arrays.asList(list)).toArray(new Locale[0]);
    }

    /** The one language the app runs in, as Java doesn't tell which others the user reads. */
    @NonNull
    public static LocaleList getDefault() {
        return new LocaleList(Locale.getDefault());
    }

    public Locale get(int index) {
        return index >= 0 && index < mList.length ? mList[index] : null;
    }

    public boolean isEmpty() {
        return mList.length == 0;
    }

    @IntRange(from = 0)
    public int size() {
        return mList.length;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof LocaleList && Arrays.equals(mList, ((LocaleList) other).mList);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(mList);
    }

    @Override
    public String toString() {
        return Arrays.toString(mList);
    }
}
