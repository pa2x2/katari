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

package android.graphics;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.content.res.AssetManager;
import android.util.Log;
import com.android.internal.util.Preconditions;
import java.awt.Font;
import java.awt.FontFormatException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Objects;

/** A font of the system's or an extension's, at a weight and slant Java draws, or imitates where the font has none. */
public class Typeface {

    private static final String TAG = "Typeface";

    /** The default NORMAL typeface object */
    public static final Typeface DEFAULT = new Typeface(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
    /** The default BOLD typeface object. */
    public static final Typeface DEFAULT_BOLD = create(DEFAULT, Typeface.BOLD);
    /** The NORMAL style of the default sans serif typeface. */
    public static final Typeface SANS_SERIF = DEFAULT;
    /** The NORMAL style of the default serif typeface. */
    public static final Typeface SERIF = new Typeface(new Font(Font.SERIF, Font.PLAIN, 12));
    /** The NORMAL style of the default monospace typeface. */
    public static final Typeface MONOSPACE = new Typeface(new Font(Font.MONOSPACED, Font.PLAIN, 12));

    public @interface Style {}

    // Style
    public static final int NORMAL = 0;
    public static final int BOLD = 1;
    public static final int ITALIC = 2;
    public static final int BOLD_ITALIC = 3;
    /** @hide */ public static final int STYLE_MASK = 0x03;

    // The lightest weight Android draws bold when the font has no heavier style of its own
    private static final int IMITATED_BOLD_WEIGHT = 600;

    // The font as it was made, which every weight and slant of it starts from
    private final Font mFont;
    private final int mWeight;
    private final boolean mItalic;

    private Typeface(Font font) {
        this(font, Builder.NORMAL_WEIGHT, false);
    }

    private Typeface(Font font, int weight, boolean italic) {
        mFont = font;
        mWeight = weight;
        mItalic = italic;
    }

    /** Returns the typeface's weight value */
    public int getWeight() {
        return mWeight;
    }

    /** Returns the typeface's intrinsic style attributes */
    public @Style int getStyle() {
        return (mWeight >= IMITATED_BOLD_WEIGHT ? BOLD : NORMAL) | (mItalic ? ITALIC : NORMAL);
    }

    /** Returns true if getStyle() has the BOLD bit set. */
    public final boolean isBold() {
        return (getStyle() & BOLD) != 0;
    }

    /** Returns true if getStyle() has the ITALIC bit set. */
    public final boolean isItalic() {
        return (getStyle() & ITALIC) != 0;
    }

    public final @Nullable String getSystemFontFamilyName() {
        return mFont.getFamily();
    }

    public static final class Builder {
        /** @hide */
        public static final int NORMAL_WEIGHT = 400;
        /** @hide */
        public static final int BOLD_WEIGHT = 700;

        private final File mPath;
        private int mWeight = NORMAL_WEIGHT;
        private boolean mItalic;
        private String mFallbackFamilyName;

        public Builder(@NonNull File path) {
            mPath = path;
        }

        public Builder(@NonNull String path) {
            this(new File(path));
        }

        public Builder(@NonNull AssetManager assetManager, @NonNull String path) {
            throw new RuntimeException("Stub!");
        }

        public Builder setWeight(int weight) {
            mWeight = weight;
            return this;
        }

        public Builder setItalic(boolean italic) {
            mItalic = italic;
            return this;
        }

        public Builder setFallback(@Nullable String familyName) {
            mFallbackFamilyName = familyName;
            return this;
        }

        public Typeface build() {
            // From a stream, which Java copies: an extension may delete its file once it has the typeface
            try (InputStream file = new FileInputStream(mPath)) {
                return new Typeface(Font.createFont(Font.TRUETYPE_FONT, file), mWeight, mItalic);
            } catch (FontFormatException | IOException e) {
                Log.v(TAG, "Failed to load the font " + mPath, e);
            }
            return mFallbackFamilyName == null ? null : create(systemFamily(mFallbackFamilyName), mWeight, mItalic);
        }
    }

    public static Typeface create(String familyName, @Style int style) {
        return create(systemFamily(familyName), style);
    }

    public static Typeface create(Typeface family, @Style int style) {
        if ((style & ~STYLE_MASK) != 0) {
            style = NORMAL;
        }
        int weight = (style & BOLD) != 0 ? Builder.BOLD_WEIGHT : Builder.NORMAL_WEIGHT;
        return create(family, weight, (style & ITALIC) != 0);
    }

    public static @NonNull Typeface create(@Nullable Typeface family,
            int weight, boolean italic) {
        Preconditions.checkArgumentInRange(weight, 0, 1000, "weight");
        return new Typeface((family == null ? DEFAULT : family).mFont, weight, italic);
    }

    public static Typeface defaultFromStyle(@Style int style) {
        return create(DEFAULT, style);
    }

    public static Typeface createFromAsset(AssetManager mgr, String path) {
        Preconditions.checkNotNull(path); // for backward compatibility
        Preconditions.checkNotNull(mgr);

        Typeface typeface = new Builder(mgr, path).build();
        if (typeface != null) return typeface;
        // check if the file exists, and throw an exception for backward compatibility
        try (InputStream inputStream = mgr.open(path)) {
        } catch (IOException e) {
            throw new RuntimeException("Font asset not found " + path);
        }

        return Typeface.DEFAULT;
    }

    public static Typeface createFromFile(@Nullable File file) {
        // For the compatibility reasons, leaving possible NPE here.
        // See android.graphics.cts.TypefaceTest#testCreateFromFileByFileReferenceNull

        Typeface typeface = new Builder(file).build();
        if (typeface != null) return typeface;

        // check if the file exists, and throw an exception for backward compatibility
        if (!file.exists()) {
            throw new RuntimeException("Font asset not found " + file.getAbsolutePath());
        }

        return Typeface.DEFAULT;
    }

    public static Typeface createFromFile(@Nullable String path) {
        Preconditions.checkNotNull(path); // for backward compatibility
        return createFromFile(new File(path));
    }

    private static Typeface systemFamily(@Nullable String familyName) {
        if ("serif".equals(familyName)) return SERIF;
        if ("monospace".equals(familyName)) return MONOSPACE;
        return DEFAULT;
    }

    /**
     * The fonts that draw this typeface at size 1, the first that has a character drawing it: its own, then the system's.
     *
     * @hide
     */
    public List<Font> getFonts() {
        Font font = mFont.deriveFont(javaStyle(), 1);
        return mFont == DEFAULT.mFont ? List.of(font) : List.of(font, DEFAULT.mFont.deriveFont(javaStyle(), 1));
    }

    private int javaStyle() {
        return (isBold() ? Font.BOLD : Font.PLAIN) | (isItalic() ? Font.ITALIC : Font.PLAIN);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Typeface typeface = (Typeface) o;

        return typeface.mFont.equals(mFont) && typeface.mWeight == mWeight && typeface.mItalic == mItalic;
    }

    @Override
    public int hashCode() {
        return Objects.hash(mFont, mWeight, mItalic);
    }
}
