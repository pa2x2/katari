/*
 * Copyright (C) 2008 The Android Open Source Project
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

// Katari's model of the Android Open Source Project's MediaMetadataRetriever: the size of an MP4 file's video

package android.media;

import android.annotation.Nullable;
import app.katari.extension.compat.media.HttpFile;
import app.katari.extension.compat.media.Mp4VideoSize;
import java.io.IOException;
import java.util.Map;

public class MediaMetadataRetriever {
    public static final int METADATA_KEY_VIDEO_WIDTH = 18;
    public static final int METADATA_KEY_VIDEO_HEIGHT = 19;

    private Mp4VideoSize mVideoSize;

    /** Fails for a file that isn't MP4 too, as Android does for one it can't read. */
    public void setDataSource(String uri, Map<String, String> headers) throws IllegalArgumentException {
        try {
            mVideoSize = Mp4VideoSize.Companion.read(new HttpFile(uri, headers));
        } catch (IOException e) {
            throw new RuntimeException("setDataSource failed: " + e.getMessage(), e);
        }
    }

    @Nullable
    public String extractMetadata(int keyCode) {
        if (keyCode != METADATA_KEY_VIDEO_WIDTH && keyCode != METADATA_KEY_VIDEO_HEIGHT) {
            throw new RuntimeException("Stub!");
        }
        if (mVideoSize == null) return null;
        int size = keyCode == METADATA_KEY_VIDEO_WIDTH ? mVideoSize.getWidth() : mVideoSize.getHeight();
        return String.valueOf(size);
    }

    public void release() {
    }
}
