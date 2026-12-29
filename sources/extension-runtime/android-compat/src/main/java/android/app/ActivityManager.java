/*
 * Copyright (C) 2007 The Android Open Source Project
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

// Katari's model of the Android Open Source Project's ActivityManager: how much memory the computer has

package android.app;

import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;

public class ActivityManager {
    public static final ActivityManager INSTANCE = new ActivityManager();

    private ActivityManager() {
    }

    public void getMemoryInfo(MemoryInfo outInfo) {
        OperatingSystemMXBean system = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        outInfo.totalMem = system.getTotalMemorySize();
    }

    public static class MemoryInfo {
        /** In bytes. */
        public long totalMem;
    }
}
