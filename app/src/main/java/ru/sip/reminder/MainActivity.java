package ru.sip.reminder;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

public class MainActivity extends Activity {
    private static final String PREFS = "sip_reminders";
    private static final String KEY_ITEMS = "items";
    private static final String CHANNEL_ID = "sip_reminders";
    private static final int REQUEST_NOTIFICATIONS = 701;
    private final int background = Color.rgb(17, 19, 24);
    private final int surface = Color.rgb(29, 32, 39);
    private final int primary = Color.rgb(239, 237, 232);
    private final int muted = Color.rgb(157, 162, 172);
    private LinearLayout list;
    private TextView empty;
    private final ArrayList<Reminder> reminders = new ArrayList<>();

    private static class Reminder {
        String id, title, description;
        long time;
        Reminder(String id, String title, String description, long time) {
            this.id = id; this.title = title; this.description = description; this.time = time;
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(background);
        createNotificationChannel();
        loadReminders();
        for (Reminder reminder : reminders) scheduleReminder(reminder);
        requestNotificationPermission();
        buildScreen();
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(24), dp(22), dp(12));
        root.setBackgroundColor(background);

        TextView title = text("Мои напоминания", 27, primary, true);
        root.addView(title);
        TextView subtitle = text("СиП · Потомыч и Сейчасыч", 13, muted, false);
        LinearLayout.LayoutParams sub = params(-2, -2);
        sub.topMargin = dp(5); sub.bottomMargin = dp(22);
        root.addView(subtitle, sub);

        ScrollView scroll = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        Button add = new Button(this);
        add.setText("＋  Добавить напоминание");
        add.setAllCaps(false);
        add.setTextSize(15);
        root.addView(add, params(-1, dp(54)));
        add.setOnClickListener(v -> showCreateDialog());
        setContentView(root);
        renderList();
    }

    private void renderList() {
        list.removeAllViews();
        if (reminders.isEmpty()) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(18), dp(28), dp(18), dp(28));
            card.setBackground(roundRect(surface, 16));
            TextView symbol = text("⌛", 42, primary, false);
            symbol.setGravity(Gravity.CENTER);
            card.addView(symbol, params(-1, -2));
            TextView message = text("Пока ничего не запланировано", 17, primary, true);
            message.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams mp = params(-1, -2); mp.topMargin = dp(12);
            card.addView(message, mp);
            TextView hint = text("Добавь первое напоминание —\nПотомыч и Сейчасыч присмотрят за временем.", 13, muted, false);
            hint.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams hp = params(-1, -2); hp.topMargin = dp(8);
            card.addView(hint, hp);
            list.addView(card);
            return;
        }
        for (Reminder reminder : reminders) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(14), dp(16), dp(14));
            card.setBackground(roundRect(surface, 14));
            TextView name = text(reminder.title, 17, primary, true);
            card.addView(name);
            if (!reminder.description.isEmpty()) {
                TextView description = text(reminder.description, 13, muted, false);
                description.setMaxLines(2);
                LinearLayout.LayoutParams dp = params(-1, -2); dp.topMargin = dp(5);
                card.addView(description, dp);
            }
            TextView when = text("◷  " + formatDate(reminder.time), 12, muted, false);
            LinearLayout.LayoutParams wp = params(-1, -2); wp.topMargin = dp(9);
            card.addView(when, wp);
            card.setOnClickListener(v -> showDetails(reminder));
            card.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this).setTitle("Удалить напоминание?")
                        .setMessage(reminder.title)
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Удалить", (d, w) -> {
                            cancelReminder(reminder); reminders.remove(reminder); saveReminders(); renderList();
                        }).show();
                return true;
            });
            LinearLayout.LayoutParams cp = params(-1, -2);
            cp.bottomMargin = dp(10);
            list.addView(card, cp);
        }
    }

    private void showCreateDialog() {
        Calendar selected = Calendar.getInstance();
        selected.add(Calendar.HOUR_OF_DAY, 1);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(8), dp(22), 0);
        EditText title = new EditText(this);
        title.setSingleLine(true);
        title.setHint("Например, позвонить врачу");
        title.setTextColor(primary);
        title.setHintTextColor(muted);
        title.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        form.addView(title, params(-1, dp(54)));

        EditText description = new EditText(this);
        description.setHint("Описание (необязательно)");
        description.setTextColor(primary);
        description.setHintTextColor(muted);
        description.setMinLines(2);
        description.setMaxLines(3);
        description.setGravity(Gravity.TOP);
        description.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        form.addView(description, params(-1, dp(76)));

        Button dateButton = new Button(this);
        dateButton.setAllCaps(false);
        updateDateButton(dateButton, selected);
        LinearLayout.LayoutParams dateParams = params(-1, dp(48));
        dateParams.topMargin = dp(8);
        form.addView(dateButton, dateParams);
        dateButton.setOnClickListener(v -> {
            DatePickerDialog datePicker = new DatePickerDialog(this, (view, year, month, day) -> {
                selected.set(Calendar.YEAR, year);
                selected.set(Calendar.MONTH, month);
                selected.set(Calendar.DAY_OF_MONTH, day);
                new TimePickerDialog(this, (timeView, hour, minute) -> {
                    selected.set(Calendar.HOUR_OF_DAY, hour);
                    selected.set(Calendar.MINUTE, minute);
                    selected.set(Calendar.SECOND, 0);
                    updateDateButton(dateButton, selected);
                }, selected.get(Calendar.HOUR_OF_DAY), selected.get(Calendar.MINUTE), true).show();
                updateDateButton(dateButton, selected);
            }, selected.get(Calendar.YEAR), selected.get(Calendar.MONTH), selected.get(Calendar.DAY_OF_MONTH));
            datePicker.show();
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Новое напоминание")
                .setView(form)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = title.getText().toString().trim();
            if (name.isEmpty()) {
                title.setError("Укажи название");
                return;
            }
            if (selected.getTimeInMillis() <= System.currentTimeMillis()) {
                new AlertDialog.Builder(this).setMessage("Выбранное время уже прошло. Выбери будущее время.")
                        .setPositiveButton("Понятно", null).show();
                return;
            }
            Reminder reminder = new Reminder(UUID.randomUUID().toString(), name,
                    description.getText().toString().trim(), selected.getTimeInMillis());
            reminders.add(reminder);
            scheduleReminder(reminder);
            saveReminders();
            askForExactAlarmAccessIfNeeded();
            renderList();
            dialog.dismiss();
        }));
        dialog.show();
    }

    private void updateDateButton(Button button, Calendar calendar) {
        button.setText("◷  " + formatDate(calendar.getTimeInMillis()));
    }

    private void showDetails(Reminder reminder) {
        String message = reminder.description.isEmpty() ? formatDate(reminder.time)
                : reminder.description + "\n\n" + formatDate(reminder.time);
        new AlertDialog.Builder(this).setTitle(reminder.title).setMessage(message)
                .setPositiveButton("Закрыть", null).show();
    }


    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Напоминания СиП",
                    NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Уведомления о запланированных делах");
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
        }
    }

    private void askForExactAlarmAccessIfNeeded() {
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager manager = (AlarmManager) getSystemService(ALARM_SERVICE);
            if (!manager.canScheduleExactAlarms()) {
                new AlertDialog.Builder(this)
                        .setTitle("Точные напоминания")
                        .setMessage("Чтобы СиП мог показывать уведомления почти точно в выбранное время, разреши приложению «Будильники и напоминания» в настройках. Без разрешения Android может доставить уведомление с задержкой.")
                        .setNegativeButton("Позже", null)
                        .setPositiveButton("Открыть настройки", (d, w) -> {
                            Intent intent = new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:" + getPackageName()));
                            startActivity(intent);
                        }).show();
            }
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager manager = (AlarmManager) getSystemService(ALARM_SERVICE);
            if (manager.canScheduleExactAlarms()) {
                for (Reminder reminder : reminders) scheduleReminder(reminder);
            }
        }
    }

    private void scheduleReminder(Reminder reminder) {
        if (reminder.time <= System.currentTimeMillis()) return;
        AlarmManager manager = (AlarmManager) getSystemService(ALARM_SERVICE);
        PendingIntent pending = reminderPendingIntent(reminder, PendingIntent.FLAG_UPDATE_CURRENT);
        if (Build.VERSION.SDK_INT >= 31 && manager.canScheduleExactAlarms()) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.time, pending);
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.time, pending);
        }
    }

    private void cancelReminder(Reminder reminder) {
        AlarmManager manager = (AlarmManager) getSystemService(ALARM_SERVICE);
        PendingIntent pending = reminderPendingIntent(reminder, PendingIntent.FLAG_NO_CREATE);
        if (pending != null) {
            manager.cancel(pending);
            pending.cancel();
        }
    }

    private PendingIntent reminderPendingIntent(Reminder reminder, int extraFlags) {
        Intent intent = new Intent(this, ReminderReceiver.class);
        intent.putExtra("id", reminder.id);
        intent.putExtra("title", reminder.title);
        intent.putExtra("description", reminder.description);
        int flags = extraFlags;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(this, reminder.id.hashCode(), intent, flags);
    }

    private void loadReminders() {
        reminders.clear();
        try {
            JSONArray array = new JSONArray(getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_ITEMS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                reminders.add(new Reminder(item.getString("id"), item.getString("title"),
                        item.optString("description", ""), item.getLong("time")));
            }
        } catch (Exception ignored) { reminders.clear(); }
    }

    private void saveReminders() {
        JSONArray array = new JSONArray();
        try {
            for (Reminder item : reminders) {
                JSONObject object = new JSONObject();
                object.put("id", item.id);
                object.put("title", item.title);
                object.put("description", item.description);
                object.put("time", item.time);
                array.put(object);
            }
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_ITEMS, array.toString()).apply();
        } catch (Exception ignored) { }
    }

    private String formatDate(long time) {
        return new SimpleDateFormat("d MMM, HH:mm", new Locale("ru")).format(new Date(time));
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value); view.setTextSize(size); view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private GradientDrawable roundRect(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color); drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}
