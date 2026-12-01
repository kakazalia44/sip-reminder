package ru.sip.reminder;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private final int background = Color.rgb(17, 19, 24);
    private final int surface = Color.rgb(29, 32, 39);
    private final int primary = Color.rgb(239, 237, 232);
    private final int muted = Color.rgb(157, 162, 172);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(background);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(24), dp(22), dp(20));
        root.setBackgroundColor(background);

        TextView title = new TextView(this);
        title.setText("Мои напоминания");
        title.setTextColor(primary);
        title.setTextSize(27);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("СиП · Потомыч и Сейчасыч");
        subtitle.setTextColor(muted);
        subtitle.setTextSize(13);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-2, -2);
        subParams.topMargin = dp(5);
        subParams.bottomMargin = dp(28);
        root.addView(subtitle, subParams);

        LinearLayout empty = new LinearLayout(this);
        empty.setOrientation(LinearLayout.VERTICAL);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(20), dp(28), dp(20), dp(28));
        empty.setBackgroundColor(surface);
        TextView symbol = new TextView(this);
        symbol.setText("⌛");
        symbol.setTextSize(42);
        symbol.setGravity(Gravity.CENTER);
        empty.addView(symbol);
        TextView message = new TextView(this);
        message.setText("Пока ничего не запланировано");
        message.setTextColor(primary);
        message.setTextSize(17);
        message.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        message.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams msgParams = new LinearLayout.LayoutParams(-1, -2);
        msgParams.topMargin = dp(12);
        empty.addView(message, msgParams);
        TextView hint = new TextView(this);
        hint.setText("Добавь первое напоминание —\nПотомыч и Сейчасыч присмотрят за временем.");
        hint.setTextColor(muted);
        hint.setTextSize(13);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(-1, -2);
        hintParams.topMargin = dp(8);
        empty.addView(hint, hintParams);
        LinearLayout.LayoutParams emptyParams = new LinearLayout.LayoutParams(-1, -2);
        root.addView(empty, emptyParams);

        Button add = new Button(this);
        add.setText("＋  Добавить напоминание");
        add.setAllCaps(false);
        add.setTextSize(15);
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(-1, dp(54));
        addParams.topMargin = dp(18);
        root.addView(add, addParams);
        add.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                .setTitle("Первое напоминание")
                .setMessage("Форма создания напоминаний будет добавлена следующим этапом. Сейчас заложена основа приложения и сборки.")
                .setPositiveButton("Понятно", null)
                .show());

        setContentView(root);
    }

    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density); }
}
