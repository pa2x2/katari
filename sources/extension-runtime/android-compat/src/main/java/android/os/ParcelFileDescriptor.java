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

// Katari's model of the Android Open Source Project's ParcelFileDescriptor: a real descriptor of a file on disk, which
// native code can take. It doesn't cross processes.

package android.os;

import com.sun.jna.LastErrorException;
import com.sun.jna.Library;
import com.sun.jna.Native;
import java.io.Closeable;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

public class ParcelFileDescriptor implements Closeable {
    public static final int MODE_READ_ONLY = 0x10000000;
    public static final int MODE_WRITE_ONLY = 0x20000000;
    public static final int MODE_READ_WRITE = 0x30000000;
    public static final int MODE_CREATE = 0x08000000;
    public static final int MODE_TRUNCATE = 0x04000000;
    public static final int MODE_APPEND = 0x02000000;

    private final int mFd;
    private boolean mClosed;

    private ParcelFileDescriptor(int fd) {
        mFd = fd;
    }

    public static ParcelFileDescriptor open(File file, int mode) throws FileNotFoundException {
        try {
            return new ParcelFileDescriptor(CLibrary.INSTANCE.open(file.getPath(), openFlags(mode), 0770));
        } catch (LastErrorException e) {
            FileNotFoundException failure = new FileNotFoundException(file + ": open failed: " + e.getMessage());
            failure.initCause(e);
            throw failure;
        }
    }

    private static int openFlags(int mode) {
        int flags = CLibrary.O_CLOEXEC;
        if ((mode & MODE_READ_WRITE) == MODE_READ_WRITE) {
            flags |= CLibrary.O_RDWR;
        } else if ((mode & MODE_WRITE_ONLY) != 0) {
            flags |= CLibrary.O_WRONLY;
        } else if ((mode & MODE_READ_ONLY) == 0) {
            throw new IllegalArgumentException("Bad mode: " + mode);
        }
        if ((mode & MODE_CREATE) != 0) flags |= CLibrary.O_CREAT;
        if ((mode & MODE_TRUNCATE) != 0) flags |= CLibrary.O_TRUNC;
        if ((mode & MODE_APPEND) != 0) flags |= CLibrary.O_APPEND;
        return flags;
    }

    public synchronized int getFd() {
        if (mClosed) throw new IllegalStateException("Already closed");
        return mFd;
    }

    @Override
    public synchronized void close() throws IOException {
        if (mClosed) return;
        mClosed = true;
        // As on Android, one that fails is not told of
        CLibrary.INSTANCE.close(mFd);
    }

    /** The numbers are those of Linux on x86 and ARM. */
    private interface CLibrary extends Library {
        CLibrary INSTANCE = Native.load("c", CLibrary.class);

        int O_WRONLY = 01;
        int O_RDWR = 02;
        int O_CREAT = 0100;
        int O_TRUNC = 01000;
        int O_APPEND = 02000;
        int O_CLOEXEC = 02000000;

        int open(String path, int flags, Object... mode) throws LastErrorException;

        int close(int fd);
    }
}
