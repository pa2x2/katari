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

// Katari's model of the Android Open Source Project's AlertDialog, limited to what extensions use: a title, a message,
// a view and a positive and a negative button, one beside the other in the app's own dialog, all given to its Builder.
// A button tells its listener and dismisses the dialog; an extension that keeps the dialog open replaces the button's
// own click listener, as on Android.

package android.app;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class AlertDialog extends Dialog {
    private CharSequence mMessage;
    private View mView;
    private ButtonSpec mPositive;
    private ButtonSpec mNegative;

    // Null until the dialog is created, as on Android
    private Button mPositiveButton;
    private Button mNegativeButton;

    protected AlertDialog(Context context) {
        this(context, 0);
    }

    protected AlertDialog(Context context, boolean cancelable, OnCancelListener cancelListener) {
        super(context, cancelable, cancelListener);
    }

    protected AlertDialog(Context context, int themeResId) {
        super(context, themeResId);
    }

    public Button getButton(int whichButton) {
        switch (whichButton) {
            case BUTTON_POSITIVE:
                return mPositiveButton;
            case BUTTON_NEGATIVE:
                return mNegativeButton;
            default:
                return null;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout content = new LinearLayout(getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        TextView message = new TextView(getContext());
        message.setText(mMessage);
        content.addView(message);
        if (mView != null) {
            content.addView(mView);
        }
        mPositiveButton = createButton(BUTTON_POSITIVE, mPositive);
        mNegativeButton = createButton(BUTTON_NEGATIVE, mNegative);
        content.addView(mNegativeButton);
        content.addView(mPositiveButton);
        setContentView(content);
    }

    private Button createButton(int which, @Nullable ButtonSpec spec) {
        Button button = new Button(getContext());
        if (spec == null || spec.mText == null || spec.mText.length() == 0) {
            button.setVisibility(View.GONE);
            return button;
        }
        button.setText(spec.mText);
        button.setOnClickListener(v -> {
            if (spec.mListener != null) {
                spec.mListener.onClick(this, which);
            }
            dismiss();
        });
        return button;
    }

    @Nullable
    @Override
    Button confirmButton() {
        return shown(mPositiveButton);
    }

    @Nullable
    @Override
    Button dismissButton() {
        return shown(mNegativeButton);
    }

    private static Button shown(Button button) {
        return button != null && button.getVisibility() == View.VISIBLE ? button : null;
    }

    private static final class ButtonSpec {
        final CharSequence mText;
        final OnClickListener mListener;

        ButtonSpec(CharSequence text, OnClickListener listener) {
            mText = text;
            mListener = listener;
        }
    }

    public static class Builder {
        private final Context mContext;
        private final int mThemeResId;
        private CharSequence mTitle;
        private CharSequence mMessage;
        private View mView;
        private ButtonSpec mPositive;
        private ButtonSpec mNegative;
        private boolean mCancelable = true;
        private OnCancelListener mOnCancelListener;
        private OnDismissListener mOnDismissListener;

        public Builder(Context context) {
            this(context, 0);
        }

        public Builder(Context context, int themeResId) {
            mContext = context;
            mThemeResId = themeResId;
        }

        @NonNull
        public Context getContext() {
            return mContext;
        }

        public Builder setTitle(int titleId) {
            return setTitle(mContext.getText(titleId));
        }

        public Builder setTitle(CharSequence title) {
            mTitle = title;
            return this;
        }

        public Builder setMessage(int messageId) {
            return setMessage(mContext.getText(messageId));
        }

        public Builder setMessage(CharSequence message) {
            mMessage = message;
            return this;
        }

        public Builder setView(View view) {
            mView = view;
            return this;
        }

        public Builder setPositiveButton(int textId, OnClickListener listener) {
            return setPositiveButton(mContext.getText(textId), listener);
        }

        public Builder setPositiveButton(CharSequence text, OnClickListener listener) {
            mPositive = new ButtonSpec(text, listener);
            return this;
        }

        public Builder setNegativeButton(int textId, OnClickListener listener) {
            return setNegativeButton(mContext.getText(textId), listener);
        }

        public Builder setNegativeButton(CharSequence text, OnClickListener listener) {
            mNegative = new ButtonSpec(text, listener);
            return this;
        }

        public Builder setCancelable(boolean cancelable) {
            mCancelable = cancelable;
            return this;
        }

        public Builder setOnCancelListener(OnCancelListener onCancelListener) {
            mOnCancelListener = onCancelListener;
            return this;
        }

        public Builder setOnDismissListener(OnDismissListener onDismissListener) {
            mOnDismissListener = onDismissListener;
            return this;
        }

        public AlertDialog create() {
            AlertDialog dialog = new AlertDialog(mContext, mThemeResId);
            dialog.setTitle(mTitle);
            dialog.mMessage = mMessage;
            dialog.mView = mView;
            dialog.mPositive = mPositive;
            dialog.mNegative = mNegative;
            dialog.setCancelable(mCancelable);
            dialog.setCanceledOnTouchOutside(mCancelable);
            dialog.setOnCancelListener(mOnCancelListener);
            dialog.setOnDismissListener(mOnDismissListener);
            return dialog;
        }

        public AlertDialog show() {
            AlertDialog dialog = create();
            dialog.show();
            return dialog;
        }
    }
}
