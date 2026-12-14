package com.example.grocery.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import com.example.grocery.R;

/** The little "react to a message" style bar that pops up above a receipt on long-press. */
public final class ReactionBar {
    private ReactionBar() {}

    public interface Callback {
        void onPick(String emoji);   // "" = clear the mark
    }

    private static final String[] EMOJIS = {"✅"};

    public static void show(View anchor, String current, Callback cb) {
        Context ctx = anchor.getContext();
        View content = LayoutInflater.from(ctx).inflate(R.layout.popup_reactions, null);
        LinearLayout row = content.findViewById(R.id.emoji_row);

        PopupWindow popup = new PopupWindow(content,
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, true);
        popup.setOutsideTouchable(true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setElevation(Dialogs.dp(ctx, 8));

        for (String e : EMOJIS) {
            TextView tv = new TextView(ctx);
            tv.setText(e);
            tv.setTextSize(26);
            tv.setGravity(Gravity.CENTER);
            int pad = Dialogs.dp(ctx, 8);
            tv.setPadding(pad, pad / 2, pad, pad / 2);
            if (e.equals(current)) tv.setBackgroundResource(R.drawable.bg_emoji_selected);
            tv.setOnClickListener(v -> {
                cb.onPick(e);
                popup.dismiss();
            });
            row.addView(tv);
        }
        if (current != null && !current.isEmpty()) {
            TextView clear = new TextView(ctx);
            clear.setText("✖");
            clear.setTextSize(18);
            clear.setTextColor(ctx.getColor(R.color.app_text_secondary));
            clear.setGravity(Gravity.CENTER);
            int pad = Dialogs.dp(ctx, 10);
            clear.setPadding(pad, pad / 2, pad, pad / 2);
            clear.setOnClickListener(v -> {
                cb.onPick("");
                popup.dismiss();
            });
            row.addView(clear);
        }

        content.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int w = content.getMeasuredWidth();
        int h = content.getMeasuredHeight();
        int xoff = (anchor.getWidth() - w) / 2;
        int yoff = -(anchor.getHeight() + h / 2);   // floats over the top edge of the receipt
        popup.showAsDropDown(anchor, xoff, yoff);

        content.setPivotX(w / 2f);
        content.setPivotY(h);
        content.setScaleX(0.7f);
        content.setScaleY(0.7f);
        content.setAlpha(0f);
        content.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(140).start();
    }
}
