/*
 * Copyright (C) 2012 The Android Open Source Project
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

// Katari's model of the Android Open Source Project's Presentation: a dialog drawn on a virtual display, which nobody
// sees, instead of over an activity

package android.app;

import android.content.Context;
import android.graphics.Point;
import android.view.Display;
import android.view.WindowManager;
import app.katari.core.common.web.ExtensionPage;
import app.katari.core.common.web.ExtensionPageScreen;
import app.katari.extension.compat.ExtensionDialogContent;
import app.katari.extension.compat.ExtensionDialogState;
import app.katari.extension.compat.ShownDialog;

public class Presentation extends Dialog {
    private final Display mDisplay;
    // One object, by which the display tells it from other presentations'
    private final Runnable mCancel = this::cancel;

    public Presentation(Context outerContext, Display display) {
        super(outerContext);
        mDisplay = display;
    }

    @Override
    Point windowSize() {
        return new Point(mDisplay.getWidth(), mDisplay.getHeight());
    }

    @Override
    ShownDialog showWindow(ExtensionDialogState state) {
        PresentedPage shown = new PresentedPage();
        shown.update(state);
        if (!mDisplay.addPresentation(mCancel)) {
            shown.dismiss();
            throw new WindowManager.InvalidDisplayException(
                    "Unable to add window -- the specified display can not be found");
        }
        return shown;
    }

    private final class PresentedPage implements ShownDialog {
        // One object, by which a page tells this presentation from the next one that shows it
        private final ExtensionPageScreen mScreen = mDisplay::onPainted;
        private ExtensionPage mPage;

        /** Draws the page anew too where it is still the same, as an extension invalidates its view for. */
        @Override
        public void update(ExtensionDialogState state) {
            ExtensionPage page = state.getHidden() ? null : wholePage(state.getContent());
            if (mPage != null && mPage != page) {
                mPage.stopDrawing(mScreen);
            }
            mPage = page;
            if (page != null) {
                page.draw(mScreen);
            }
        }

        @Override
        public void dismiss() {
            mDisplay.removePresentation(mCancel);
            if (mPage != null) {
                mPage.stopDrawing(mScreen);
            }
        }

        private ExtensionPage wholePage(ExtensionDialogContent content) {
            if (content instanceof ExtensionDialogContent.Page page && page.getArea() == null) {
                return page.getPage();
            }
            throw new UnsupportedOperationException(
                    "Desktop draws only a web view as large as it on a virtual display");
        }
    }
}
