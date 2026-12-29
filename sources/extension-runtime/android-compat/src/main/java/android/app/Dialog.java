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

// Katari's model of the Android Open Source Project's Dialog, limited to what extensions show over the foreground
// activity: it opens in the app's window (app.katari.extension.compat.ExtensionDialogs, which says how it looks) with
// what its views hold: the part of a WebView's page the views around it let through and nothing else of them, or
// without a web view their texts and text fields. What an extension changes of them while it shows is shown too. A
// dialog over a context that has no running activity throws as it is shown, as Android throws BadTokenException, and so
// does one whose views hold nothing the app can show. Its window keeps what extensions set on it, of which only being
// seen through counts: the app hides a dialog of alpha 0. Lifecycle, listeners and their threads are AOSP's: the user
// closing the dialog presses back, which cancels a cancelable one, and listeners run on the thread the dialog was made
// on, which for one made on the host's Dispatchers.Main, the window's thread, is the main looper's.

package android.app;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.DialogInterface;
import android.graphics.Point;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;

import app.katari.extension.compat.AndroidCompatEnvironment;
import app.katari.extension.compat.DialogForm;
import app.katari.extension.compat.DialogPage;
import app.katari.extension.compat.ExtensionDialogContent;
import app.katari.extension.compat.ExtensionDialogState;
import app.katari.extension.compat.ShownDialog;

import java.util.concurrent.atomic.AtomicBoolean;

import kotlin.Unit;

public class Dialog implements DialogInterface {
    private final Context mContext;
    private final Window mWindow;
    private final DecorView mDecor;
    private final Handler mHandler =
            new Handler(Looper.myLooper() != null ? Looper.myLooper() : Looper.getMainLooper());
    private final AtomicBoolean mUpdatePending = new AtomicBoolean();
    private Activity mOwnerActivity;

    private CharSequence mTitle;
    private boolean mCancelable = true;
    private boolean mCanceledOnTouchOutside;

    private OnCancelListener mOnCancelListener;
    private OnDismissListener mOnDismissListener;
    private OnShowListener mOnShowListener;

    private boolean mCreated;
    private boolean mShowing;
    private boolean mCanceled;
    // Set while it shows
    private volatile ShownDialog mShown;
    // Dismissed from another thread, until its own gets to it
    private volatile boolean mDismissing;
    private DialogPage mPage;

    public Dialog(@NonNull Context context) {
        this(context, 0);
    }

    public Dialog(@NonNull Context context, int themeResId) {
        mContext = new ContextThemeWrapper(context, themeResId);
        mWindow = new DialogWindow(mContext);
        mDecor = new DecorView(mContext);
        if (context instanceof Activity) {
            mOwnerActivity = (Activity) context;
        }
    }

    protected Dialog(@NonNull Context context, boolean cancelable, @Nullable OnCancelListener cancelListener) {
        this(context);
        mCancelable = cancelable;
        mOnCancelListener = cancelListener;
    }

    @NonNull
    public final Context getContext() {
        return mContext;
    }

    public final void setOwnerActivity(@NonNull Activity activity) {
        mOwnerActivity = activity;
    }

    @Nullable
    public final Activity getOwnerActivity() {
        return mOwnerActivity;
    }

    @Nullable
    public Window getWindow() {
        return mWindow;
    }

    public boolean isShowing() {
        return mShowing;
    }

    public void setContentView(int layoutResID) {
        throw new UnsupportedOperationException(
                "Desktop has no layout resources to show in a dialog");
    }

    public void setContentView(@NonNull View view) {
        setContentView(view, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public void setContentView(@NonNull View view, @Nullable ViewGroup.LayoutParams params) {
        mDecor.removeAllViews();
        mDecor.addView(view, params);
    }

    public void setTitle(@Nullable CharSequence title) {
        mTitle = title;
        updateShown();
    }

    public void setTitle(int titleId) {
        setTitle(mContext.getText(titleId));
    }

    public void setCancelable(boolean flag) {
        mCancelable = flag;
        updateShown();
    }

    public void setCanceledOnTouchOutside(boolean cancel) {
        if (cancel && !mCancelable) {
            mCancelable = true;
        }
        mCanceledOnTouchOutside = cancel;
        updateShown();
    }

    public void setOnCancelListener(@Nullable OnCancelListener listener) {
        mOnCancelListener = listener;
    }

    public void setOnDismissListener(@Nullable OnDismissListener listener) {
        mOnDismissListener = listener;
    }

    public void setOnShowListener(@Nullable OnShowListener listener) {
        mOnShowListener = listener;
    }

    protected void onCreate(Bundle savedInstanceState) {
    }

    protected void onStart() {
    }

    protected void onStop() {
    }

    public void create() {
        if (!mCreated) {
            mCreated = true;
            onCreate(null);
        }
    }

    public void show() {
        // The host's Dispatchers.Main is another thread than the dialog's main looper. On Android they are one, which
        // has dismissed the dialog by now.
        if (mDismissing) {
            dismissDialog();
        }
        if (mShowing) {
            return;
        }
        mCanceled = false;
        create();
        onStart();
        ExtensionDialogState state = readState();
        if (mPage == null && state.getHidden()) {
            throw new UnsupportedOperationException(
                    "Desktop shows only texts, text fields, buttons and web views in a dialog, and this one has none");
        }
        mShown = showWindow(state);
        mShowing = true;
        OnShowListener listener = mOnShowListener;
        if (listener != null) {
            mHandler.post(() -> listener.onShow(this));
        }
    }

    @Override
    public void dismiss() {
        if (Looper.myLooper() == mHandler.getLooper()) {
            dismissDialog();
        } else {
            mDismissing = true;
            mHandler.post(() -> {
                if (mDismissing) {
                    dismissDialog();
                }
            });
        }
    }

    @Override
    public void cancel() {
        OnCancelListener listener = mOnCancelListener;
        if (!mCanceled && listener != null) {
            mCanceled = true;
            mHandler.post(() -> listener.onCancel(this));
        }
        dismiss();
    }

    public void onBackPressed() {
        if (mCancelable) {
            cancel();
        }
    }

    /** Where the dialog's window opens: over its running activity, in the app's own. */
    ShownDialog showWindow(ExtensionDialogState state) {
        if (runningActivity() == null) {
            throw new IllegalStateException(
                    "Unable to add window -- token null is not valid; is your activity running?");
        }
        return AndroidCompatEnvironment.current().getDialogs().show(state);
    }

    /** The size its content is laid out at: the screen's, whatever size the app's dialog has. */
    Point windowSize() {
        DisplayMetrics screen = mContext.getResources().getDisplayMetrics();
        return new Point(screen.widthPixels, screen.heightPixels);
    }

    // What the user does in the window, told on its thread: a dialog dismissed since doesn't hear of it
    private void onWindowEvent(Runnable action) {
        mHandler.post(() -> {
            if (mShowing) {
                action.run();
            }
        });
    }

    private void dismissDialog() {
        mDismissing = false;
        if (!mShowing) {
            return;
        }
        mShowing = false;
        mShown.dismiss();
        mShown = null;
        mPage = null;
        onStop();
        OnDismissListener listener = mOnDismissListener;
        if (listener != null) {
            mHandler.post(() -> listener.onDismiss(this));
        }
    }

    // Once for all that an extension changes in a row
    private void updateShown() {
        // getAndSet both ways, so that the update reads every change made before it, whichever thread made it
        if (mShown == null || mUpdatePending.getAndSet(true)) {
            return;
        }
        mHandler.post(() -> {
            mUpdatePending.getAndSet(false);
            if (mShown == null) {
                return;
            }
            ExtensionDialogState state;
            try {
                state = readState();
            } catch (RuntimeException | LinkageError e) {
                // Left open it would no longer follow its extension, which may wait for an answer
                cancel();
                throw e;
            }
            mShown.update(state);
        });
    }

    // The buttons an AlertDialog shows under its content
    @Nullable
    Button confirmButton() {
        return null;
    }

    @Nullable
    Button dismissButton() {
        return null;
    }

    private ExtensionDialogState readState() {
        mDecor.layoutIfRequested();
        mPage = DialogPage.of(mDecor);
        ExtensionDialogContent content = mPage == null
                ? DialogForm.of(mDecor, confirmButton(), dismissButton(), this::onWindowEvent) : pageContent(mPage);
        String title = mTitle == null || mTitle.toString().isBlank() ? null : mTitle.toString();
        boolean hidden = mWindow.getAttributes().alpha == 0f || !(mPage == null
                ? title != null || !((ExtensionDialogContent.Form) content).isEmpty() : mPage.isVisible());
        return new ExtensionDialogState(title, content, mCancelable, mCanceledOnTouchOutside, hidden, () -> {
            onWindowEvent(this::onBackPressed);
            return Unit.INSTANCE;
        });
    }

    private ExtensionDialogContent pageContent(DialogPage shown) {
        if (confirmButton() != null || dismissButton() != null) {
            throw new UnsupportedOperationException("Desktop shows a web view in a dialog without buttons");
        }
        return new ExtensionDialogContent.Page(shown.getWebView().getHostPage(), shown.getArea(), (width, height) -> {
            onWindowEvent(() -> {
                if (mPage != null && mPage.getWebView() == shown.getWebView() && mPage.getArea() == null) {
                    shown.getWebView().onLaidOutInDialog(width, height);
                }
            });
            return Unit.INSTANCE;
        });
    }

    // The window's content
    private final class DecorView extends FrameLayout {
        DecorView(Context context) {
            super(context);
        }

        void layoutIfRequested() {
            if (!isLayoutRequested()) {
                return;
            }
            Point size = windowSize();
            measure(MeasureSpec.makeMeasureSpec(size.x, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(size.y, MeasureSpec.EXACTLY));
            layout(0, 0, size.x, size.y);
        }

        @Override
        public void requestLayout() {
            super.requestLayout();
            updateShown();
        }

        @Override
        public void onDescendantInvalidated(@NonNull View child, @NonNull View target) {
            updateShown();
        }
    }

    private final class DialogWindow extends Window {
        DialogWindow(Context context) {
            super(context);
        }

        @Override
        protected void onAttributesChanged(WindowManager.LayoutParams attributes) {
            updateShown();
        }
    }

    // The activity whose window the dialog's context belongs to, as Android finds its window token
    @Nullable
    private Activity runningActivity() {
        Context context = mContext;
        while (context instanceof ContextWrapper && !(context instanceof Activity)) {
            context = ((ContextWrapper) context).getBaseContext();
        }
        if (!(context instanceof Activity)) {
            return null;
        }
        Activity activity = (Activity) context;
        return activity.isFinishing() || activity.isDestroyed() ? null : activity;
    }
}
