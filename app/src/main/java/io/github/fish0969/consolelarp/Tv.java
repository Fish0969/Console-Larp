package io.github.fish0969.consolelarp;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Environment;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/** Asks this TV for the Facts, and counts what is opened. Nothing of it ever leaves the TV. */
final class Tv {

    /** Name and explanation, in the order of Facts.RULES. */
    private static final int[][] TROPHIES = {
            {R.string.trophy_hello, R.string.trophy_hello_about}, {R.string.trophy_explorer, R.string.trophy_explorer_about},
            {R.string.trophy_early, R.string.trophy_early_about}, {R.string.trophy_night, R.string.trophy_night_about},
            {R.string.trophy_habit, R.string.trophy_habit_about}, {R.string.trophy_globe, R.string.trophy_globe_about},
            {R.string.trophy_collector, R.string.trophy_collector_about}, {R.string.trophy_styles, R.string.trophy_styles_about},
            {R.string.trophy_busy, R.string.trophy_busy_about}, {R.string.trophy_friend, R.string.trophy_friend_about},
            {R.string.trophy_unstoppable, R.string.trophy_unstoppable_about}, {R.string.trophy_master, R.string.trophy_master_about}};
    /** The five trophies that every app has, in the order of Facts.STEPS. */
    private static final int[] STEPS = {R.string.step_1, R.string.step_2, R.string.step_3, R.string.step_4, R.string.step_5};

    private static final long DAY = 24 * 60 * 60 * 1000L, NEWS_DAYS = 60;
    private static final int MOST_NEWS = 12;

    /** Slow, so never call it on the main thread. */
    static Facts load(Context context, List<Apps.Column> columns) {
        Facts facts = new Facts();
        File data = Environment.getDataDirectory();
        facts.space = data.getTotalSpace();
        facts.free = data.getUsableSpace();

        ConnectivityManager manager = context.getSystemService(ConnectivityManager.class);
        NetworkCapabilities network = manager.getNetworkCapabilities(manager.getActiveNetwork());
        facts.online = network != null;
        facts.cable = network != null && network.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);

        for (int id : InputDevice.getDeviceIds()) {
            InputDevice device = InputDevice.getDevice(id);
            // One that tells its battery is better than one that does not
            if (!isRemote(device) || facts.battery >= 0) continue;
            facts.remote = device.getName();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && device.getBatteryState().isPresent()) {
                float full = device.getBatteryState().getCapacity();
                // 0 only means that nobody knows it: an empty one would not be connected
                if (full > 0) facts.battery = Math.round(full * 100);
            }
            if (facts.battery < 0) facts.battery = bluetoothBattery(context, facts.remote);
        }
        facts.player = playerName(context);

        SharedPreferences saved = saved(context);
        PackageManager pm = context.getPackageManager();
        long now = System.currentTimeMillis();
        for (Apps.Column column : columns) {
            for (Apps.Item item : column.items) {
                if (item.about != null) continue;
                Facts.App app = new Facts.App();
                app.opened = saved.getInt("count:" + item.id, 0);
                app.last = saved.getLong("last:" + item.id, 0);
                try {
                    PackageInfo info = pm.getPackageInfo(item.id, 0);
                    app.size = new File(info.applicationInfo.sourceDir).length();
                    app.installed = info.firstInstallTime;
                    app.updated = info.lastUpdateTime;
                    // Some apps add a long build number: "2023.08.46243 (567560229.567560229-000800)"
                    if (info.versionName != null) app.version = info.versionName.trim().split(" ")[0];
                } catch (PackageManager.NameNotFoundException e) {
                    continue; // Removed a moment ago
                }
                facts.apps.put(item.id, app);
                if (now - app.updated > NEWS_DAYS * DAY) continue;
                Facts.News news = new Facts.News();
                news.id = item.id;
                news.added = app.installed == app.updated;
                news.when = app.updated;
                facts.news.add(news);
            }
        }
        facts.news.sort((a, b) -> Long.compare(b.when, a.when));
        while (facts.news.size() > MOST_NEWS) facts.news.remove(MOST_NEWS);

        facts.opened = saved.getInt("opened", 0);
        facts.days = saved.getInt("days", 0);
        facts.early = saved.getBoolean("early", false);
        facts.night = saved.getBoolean("night", false);
        facts.styles = Integer.bitCount(saved.getInt("styles", 0));
        facts.order = saved.getInt("order", Facts.BY_TIME);
        String own = saved.getString("own", "");
        if (!own.isEmpty()) facts.own.addAll(Arrays.asList(own.split("\n")));
        addTrophies(context, facts);

        SharedPreferences.Editor editor = saved.edit();
        for (int i = 0; i < facts.trophies.size(); i++) {
            Facts.Trophy trophy = facts.trophies.get(i);
            String key = "earned:" + Facts.RULES[i][0];
            trophy.earned = saved.getLong(key, 0);
            if (trophy.earned > 0 || trophy.progress < 1) continue;
            trophy.earned = now;
            editor.putLong(key, now);
        }
        for (String id : facts.apps.keySet()) {
            List<Facts.Trophy> trophies = facts.app(id).trophies;
            for (int i = 0; i < trophies.size(); i++) trophies.get(i).earned = saved.getLong("step" + i + ":" + id, 0);
        }
        long told = saved.getLong("told", 0);
        for (Facts.Trophy trophy : facts.earned()) if (trophy.earned > told) facts.fresh.add(0, trophy);
        editor.putLong("told", now).apply();
        return facts;
    }

    /**
     * The battery of a remote control that is connected over Bluetooth, or -1. Before Android 14 only Bluetooth knows it, and
     * there is no public way to ask. From Android 12 on it needs a permission, which the program on the computer gives us.
     */
    private static int bluetoothBattery(Context context, String remote) {
        BluetoothManager bluetooth = context.getSystemService(BluetoothManager.class);
        if (bluetooth == null || bluetooth.getAdapter() == null) return -1;
        try {
            for (BluetoothDevice device : bluetooth.getAdapter().getBondedDevices()) {
                // One remote control is several devices for Android: "Name Keyboard", "Name Mouse"
                if (device.getName() == null || !remote.startsWith(device.getName())) continue;
                int full = (int) BluetoothDevice.class.getMethod("getBatteryLevel").invoke(device);
                if (full > 0) return full;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.i("ConsoleLarp", "The battery of the remote control stays unknown: " + e);
        }
        return -1;
    }

    /** The name and the picture of the user, from the program on the computer. Null when there is none. */
    private static String playerName(Context context) {
        try (BufferedReader file = new BufferedReader(new FileReader(new File(context.getExternalFilesDir(null), "player")))) {
            String name = file.readLine();
            return name == null || name.trim().isEmpty() ? null : name.trim();
        } catch (IOException e) {
            return null; // Nobody wrote one
        }
    }

    static Bitmap playerPicture(Context context) {
        return BitmapFactory.decodeFile(new File(context.getExternalFilesDir(null), "player.png").getPath());
    }

    /** All trophies with their texts, not yet when they were earned. */
    static void addTrophies(Context context, Facts facts) {
        for (int i = 0; i < TROPHIES.length; i++) {
            facts.trophies.add(new Facts.Trophy(context.getString(TROPHIES[i][0]), context.getString(TROPHIES[i][1]),
                    (int) Facts.RULES[i][1], facts.progress(i), 0));
        }
        for (Facts.App app : facts.apps.values()) {
            for (int i = 0; i < STEPS.length; i++) {
                app.trophies.add(new Facts.Trophy(context.getString(STEPS[i]),
                        context.getString(i == 0 ? R.string.step_1_about : R.string.step_about, Facts.STEPS[i]),
                        Facts.STEP_GRADES[i], Math.min(1, app.opened / (float) Facts.STEPS[i]), 0));
            }
        }
    }

    /** Counts that an app was opened. */
    static void opened(Context context, String id) {
        SharedPreferences saved = saved(context);
        long now = System.currentTimeMillis(), today = (now + TimeZone.getDefault().getOffset(now)) / DAY;
        int count = saved.getInt("count:" + id, 0) + 1, hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        SharedPreferences.Editor editor = saved.edit().putInt("count:" + id, count).putLong("last:" + id, now)
                .putInt("opened", saved.getInt("opened", 0) + 1);
        for (int i = 0; i < Facts.STEPS.length; i++) if (count == Facts.STEPS[i]) editor.putLong("step" + i + ":" + id, now);
        if (saved.getLong("day", 0) != today) editor.putLong("day", today).putInt("days", saved.getInt("days", 0) + 1);
        if (hour < 5) editor.putBoolean("night", true);
        else if (hour < 8) editor.putBoolean("early", true);
        editor.apply();
    }

    /** Remembers how the apps are sorted. */
    static void saveOrder(Context context, Facts facts) {
        saved(context).edit().putInt("order", facts.order).putString("own", String.join("\n", facts.own)).apply();
    }

    static void tried(Context context, int style) {
        SharedPreferences saved = saved(context);
        saved.edit().putInt("styles", saved.getInt("styles", 0) | 1 << style).apply();
    }

    /** What the TV is controlled with over Bluetooth or USB: it has arrows, but it is nothing to play with. */
    static boolean isRemote(InputDevice device) {
        // Hidden devices of the TV have arrows too, only isExternal knows the difference
        return device != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && device.isExternal()
                && device.hasKeys(KeyEvent.KEYCODE_DPAD_DOWN)[0]
                && (device.getSources() & InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK;
    }

    private static SharedPreferences saved(Context context) {
        return context.getSharedPreferences("facts", Context.MODE_PRIVATE);
    }

    private Tv() {
    }
}
