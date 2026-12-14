package com.example.grocery.ui;

import android.content.Context;
import android.text.InputType;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class Dialogs {
    private Dialogs() {}

    public interface TextCallback {
        void onText(String text);
    }

    public static int dp(Context c, int dp) {
        return Math.round(dp * c.getResources().getDisplayMetrics().density);
    }

    public static void prompt(Context ctx, String title, String hint, String initial,
                              String positive, TextCallback cb) {
        FrameLayout wrap = new FrameLayout(ctx);
        wrap.setPadding(dp(ctx, 20), dp(ctx, 8), dp(ctx, 20), 0);
        EditText input = new EditText(ctx);
        input.setHint(hint);
        input.setText(initial);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setSelection(input.getText().length());
        wrap.addView(input, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog d = new MaterialAlertDialogBuilder(ctx)
                .setTitle(title)
                .setView(wrap)
                .setPositiveButton(positive, (dialog, which) -> {
                    String t = input.getText().toString().trim();
                    if (!t.isEmpty()) cb.onText(t);
                })
                .setNegativeButton("Cancel", null)
                .create();
        if (d.getWindow() != null) {
            d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        d.show();
        input.requestFocus();
    }

    public static void confirm(Context ctx, String title, String message, String positive, Runnable onYes) {
        new MaterialAlertDialogBuilder(ctx)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(positive, (dialog, which) -> onYes.run())
                .setNegativeButton("Cancel", null)
                .show();
    }
}
