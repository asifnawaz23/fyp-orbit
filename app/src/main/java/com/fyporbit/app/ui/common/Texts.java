package com.fyporbit.app.ui.common;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import androidx.annotation.Nullable;

import com.google.android.material.textfield.TextInputLayout;

/** Null-safe text from an EditText. */
public final class Texts {

    private Texts() {
    }

    public static String of(@Nullable Editable editable) {
        return editable == null ? "" : editable.toString();
    }

    /** Removes a field's error as soon as the user edits it again. */
    public static void clearErrorOnEdit(TextInputLayout layout) {
        EditText input = layout.getEditText();
        if (input == null) return;
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (layout.getError() != null) layout.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }
}
