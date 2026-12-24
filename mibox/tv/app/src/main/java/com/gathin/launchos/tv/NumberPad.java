package com.gathin.launchos.tv;

import android.app.Activity;
import android.app.Dialog;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.gathin.launchos.design.Focus;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/**
 * Digits on the screen, for a remote that has none (the Xiaomi one): a phone's pad, the number above it and what it
 * stands for. A remote with digits types straight in. Main thread only.
 */
final class NumberPad {
    private NumberPad() {
    }

    /** says: what to write under the number typed (0 while there is none); done: OK, with the number (0 for none). */
    static void ask(Activity a, String title, int start, IntFunction<String> says, IntConsumer done) {
        Dialog d = GroupOptions.dialog(a, R.layout.dialog_group);
        ((TextView) d.findViewById(R.id.dialog_title)).setText(title);
        TextView sub = d.findViewById(R.id.dialog_sub);
        sub.setMaxLines(1);
        LinearLayout body = d.findViewById(R.id.dialog_body);
        Dial dial = new Dial();
        for (char c : start > 0 ? String.valueOf(start).toCharArray() : new char[0]) dial.add(c - '0');

        TextView number = new TextView(a);
        number.setGravity(Gravity.CENTER);
        number.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 34);
        number.setTypeface(a.getResources().getFont(R.font.launchos_bold));
        body.addView(number, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 52)));
        // The number that was there is replaced by the first digit, not added to.
        boolean[] fresh = {start > 0};
        Runnable paint = () -> {
            number.setText(dial.text().isEmpty() ? "–" : dial.text());
            sub.setText(says.apply(dial.number()));
        };
        IntConsumer digit = x -> {
            if (fresh[0]) dial.clear();
            fresh[0] = false;
            dial.add(x);
            paint.run();
        };
        Runnable erase = () -> {
            fresh[0] = false;
            dial.erase();
            paint.run();
        };
        Runnable ok = () -> {
            d.dismiss();
            done.accept(dial.number());
        };
        View first = null;
        String[][] keys = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"},
                {a.getString(R.string.pad_erase), "0", a.getString(R.string.pad_ok)}};
        for (int r = 0; r < keys.length; r++) {
            LinearLayout line = new LinearLayout(a);
            line.setClipChildren(false);
            for (int c = 0; c < 3; c++) {
                String k = keys[r][c];
                TextView t = new TextView(a);
                t.setText(k);
                t.setGravity(Gravity.CENTER);
                t.setFocusable(true);
                t.setBackgroundResource(R.drawable.lo_focus_button);
                t.setTextColor(a.getColorStateList(R.color.lo_text_on_focus));
                t.setTypeface(a.getResources().getFont(R.font.launchos_semibold));
                t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, k.length() == 1 ? 20 : 15);
                boolean isErase = r == 3 && c == 0, isOk = r == 3 && c == 2;
                t.setOnClickListener(v -> {
                    if (isErase) erase.run();
                    else if (isOk) ok.run();
                    else digit.accept(Integer.parseInt(k));
                });
                Focus.lift(t);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(a, 48), 1);
                lp.topMargin = Ui.dp(a, 8);
                if (c > 0) lp.setMarginStart(Ui.dp(a, 8));
                line.addView(t, lp);
                if (first == null || k.equals("5")) first = t;
            }
            body.addView(line);
        }
        body.setClipChildren(false);
        d.setOnKeyListener((dialog, code, e) -> {
            int x = digit(code);
            if (x < 0) return false;
            if (e.getAction() == KeyEvent.ACTION_DOWN) digit.accept(x);
            return true;
        });
        paint.run();
        d.show();
        first.requestFocus();
    }

    /** The digit of a remote's number key, -1 for any other key. */
    static int digit(int keyCode) {
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) return keyCode - KeyEvent.KEYCODE_0;
        if (keyCode >= KeyEvent.KEYCODE_NUMPAD_0 && keyCode <= KeyEvent.KEYCODE_NUMPAD_9) {
            return keyCode - KeyEvent.KEYCODE_NUMPAD_0;
        }
        return -1;
    }
}
