package io.github.fish0969.consolelarp;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.provider.Settings;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Finds the apps and the settings pages of the device and sorts them into the columns of the menu. */
final class Apps {

    static final int HOME = 0, SETTINGS = 1, PHOTOS = 2, MUSIC = 3, VIDEO = 4, GAMES = 5, NETWORK = 6, APPS = 7;

    /** The shop for apps. */
    static final String STORE = "com.android.vending";

    static final int[] NAMES = {
            R.string.column_home, R.string.column_settings, R.string.column_photos, R.string.column_music,
            R.string.column_video, R.string.column_games, R.string.column_network, R.string.column_apps};

    /** The settings pages: column, picture, name, description and what Android calls the page. */
    static final Object[][] PAGES = {
            {HOME, R.drawable.page_home, R.string.home_app, R.string.home_app_about, Settings.ACTION_HOME_SETTINGS},
            {HOME, R.drawable.page_account, R.string.accounts, R.string.accounts_about, Settings.ACTION_SYNC_SETTINGS},
            {HOME, R.drawable.page_dream, R.string.dream, R.string.dream_about, Settings.ACTION_DREAM_SETTINGS},

            {SETTINGS, R.drawable.page_tv, R.string.tv, R.string.tv_about, Settings.ACTION_SETTINGS},
            {SETTINGS, R.drawable.page_display, R.string.display, R.string.display_about, Settings.ACTION_DISPLAY_SETTINGS},
            {SETTINGS, R.drawable.page_sound, R.string.sound, R.string.sound_about, Settings.ACTION_SOUND_SETTINGS},
            {SETTINGS, R.drawable.page_date, R.string.date, R.string.date_about, Settings.ACTION_DATE_SETTINGS},
            {SETTINGS, R.drawable.page_language, R.string.language, R.string.language_about, Settings.ACTION_LOCALE_SETTINGS},
            {SETTINGS, R.drawable.page_keyboard, R.string.keyboard, R.string.keyboard_about, Settings.ACTION_INPUT_METHOD_SETTINGS},
            {SETTINGS, R.drawable.page_accessibility, R.string.accessibility, R.string.accessibility_about, Settings.ACTION_ACCESSIBILITY_SETTINGS},
            {SETTINGS, R.drawable.page_captions, R.string.captions, R.string.captions_about, Settings.ACTION_CAPTIONING_SETTINGS},
            {SETTINGS, R.drawable.page_apps, R.string.manage_apps, R.string.manage_apps_about, Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS},
            {SETTINGS, R.drawable.page_storage, R.string.storage, R.string.storage_about, Settings.ACTION_INTERNAL_STORAGE_SETTINGS},
            {SETTINGS, R.drawable.page_location, R.string.location, R.string.location_about, Settings.ACTION_LOCATION_SOURCE_SETTINGS},
            {SETTINGS, R.drawable.page_security, R.string.security, R.string.security_about, Settings.ACTION_SECURITY_SETTINGS},
            {SETTINGS, R.drawable.page_privacy, R.string.privacy, R.string.privacy_about, Settings.ACTION_PRIVACY_SETTINGS},
            {SETTINGS, R.drawable.page_update, R.string.update, R.string.update_about, "android.settings.SYSTEM_UPDATE_SETTINGS"},
            {SETTINGS, R.drawable.page_developer, R.string.developer, R.string.developer_about, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS},
            {SETTINGS, R.drawable.page_about, R.string.about, R.string.about_about, Settings.ACTION_DEVICE_INFO_SETTINGS},

            {NETWORK, R.drawable.page_wifi, R.string.wifi, R.string.wifi_about, Settings.ACTION_WIFI_SETTINGS},
            {NETWORK, R.drawable.page_bluetooth, R.string.bluetooth, R.string.bluetooth_about, Settings.ACTION_BLUETOOTH_SETTINGS},
            {NETWORK, R.drawable.page_cast, R.string.cast, R.string.cast_about, Settings.ACTION_CAST_SETTINGS},
    };

    /** Many big apps do not tell Android what they are. The first beginning that fits counts. */
    private static final Object[][] KNOWN = {
            {MUSIC, "com.google.android.youtube.tvmusic", "com.google.android.apps.youtube.music", "com.spotify.",
                    "deezer.", "com.aspiro.tidal", "tunein.", "com.soundcloud.", "com.amazon.mp3"},
            {VIDEO, "com.google.android.youtube.", "com.google.android.videos", "com.android.tv", "com.netflix.",
                    "com.amazon.amazonvideo", "com.disney.", "com.hbo.", "com.wbd.", "com.apple.atve", "tv.twitch.",
                    "org.videolan.", "org.xbmc.kodi", "com.plexapp.", "org.jellyfin.", "com.crunchyroll."},
            {GAMES, "com.google.android.play.games", "com.valvesoftware.", "com.nvidia.geforcenow", "com.limelight",
                    "com.retroarch"},
            {PHOTOS, "com.google.android.apps.photos", "com.android.gallery3d"},
            {NETWORK, "com.android.chrome", "org.mozilla.", "com.opera.", "com.brave.", "com.microsoft.emmx",
                    "com.tcl.browser", "com.phlox.tvwebbrowser"},
    };

    static final class Item {
        final String id, name, about;
        final Intent intent;
        final Picture picture;

        /**
         * @param id    the package of an app, or what Android calls a settings page
         * @param about a line under the name of a settings page, null for an app
         */
        Item(String id, String name, String about, Intent intent, Picture picture) {
            this.id = id;
            this.name = name;
            this.about = about;
            this.intent = intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            this.picture = picture;
        }
    }

    static final class Column {
        final int kind;
        final String name;
        final List<Item> items = new ArrayList<>();

        Column(int kind, String name) {
            this.kind = kind;
            this.name = name;
        }
    }

    /** The apps from the last time. An app that is still the same stays the same Item, so the menus can keep what they made of it. */
    private static Map<String, Item> known = new HashMap<>();

    /** Slow because of the pictures, so never call it on the main thread. */
    static synchronized List<Column> load(Context context) {
        PackageManager pm = context.getPackageManager();

        // The TV entry comes first, so it wins when an app has both.
        // shortcut: one entry per app, look at the activity names if an app ever needs two
        Map<String, ResolveInfo> found = new LinkedHashMap<>();
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo info : pm.queryIntentActivities(query, 0)) {
                found.putIfAbsent(info.activityInfo.packageName, info);
            }
        }
        // Home screens, ours too, are not apps to start from here. The program on the computer changes them
        for (ResolveInfo info : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) {
            found.remove(info.activityInfo.packageName);
        }
        // The settings have their own column
        ResolveInfo settings = pm.resolveActivity(new Intent(Settings.ACTION_SETTINGS), 0);
        if (settings != null) found.remove(settings.activityInfo.packageName);

        List<Column> columns = new ArrayList<>();
        for (int kind = 0; kind < NAMES.length; kind++) {
            columns.add(new Column(kind, context.getString(NAMES[kind])));
        }

        Map<String, Item> still = new HashMap<>();
        for (ResolveInfo info : found.values()) {
            Intent start = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(new ComponentName(info.activityInfo.packageName, info.activityInfo.name));
            String id = info.activityInfo.packageName;
            // Every console has a store, but none of them has this one
            String name = id.equals(STORE) ? context.getString(R.string.store) : info.loadLabel(pm).toString();
            // Android puts an app into another folder when it is updated, and only then it can have a new picture
            String look = info.activityInfo.name + " " + info.activityInfo.applicationInfo.sourceDir + " " + name;
            Item item = known.get(look);
            if (item == null) item = new Item(id, name, null, start, new Picture(pictureOf(info, pm)));
            still.put(look, item);
            columns.get(kindOf(info.activityInfo.applicationInfo)).items.add(item);
        }
        known = still;

        Collator alphabet = Collator.getInstance();
        for (Column column : columns) {
            column.items.sort((a, b) -> alphabet.compare(a.name, b.name));
        }

        for (Object[] page : PAGES) {
            String id = (String) page[4];
            Intent intent = new Intent(id);
            // No TV has all of them. Some have an empty "stub" that only says so
            ResolveInfo target = pm.resolveActivity(intent, 0);
            if (target == null || target.activityInfo.packageName.contains("stub")) continue;
            columns.get((int) page[0]).items.add(new Item(id, context.getString((int) page[2]),
                    context.getString((int) page[3]), intent, Icons.load(context, (int) page[1])));
        }

        columns.removeIf(column -> column.items.isEmpty());
        return columns;
    }

    /** The apps with an icon and their names, for the Debloat page on the computer: "one.app|One|other.app|Other|". Also those that are switched off. */
    static String names(Context context) {
        PackageManager pm = context.getPackageManager();
        Map<String, String> names = new LinkedHashMap<>();
        // Those that are on come first: an app can have a second name that is switched off
        for (int which : new int[]{0, PackageManager.MATCH_DISABLED_COMPONENTS}) {
            for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
                for (ResolveInfo info : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), which)) {
                    names.putIfAbsent(info.activityInfo.packageName, info.loadLabel(pm).toString().replaceAll("[|\\p{Cntrl}]", " "));
                }
            }
        }
        StringBuilder line = new StringBuilder();
        for (Map.Entry<String, String> app : names.entrySet()) line.append(app.getKey()).append('|').append(app.getValue()).append('|');
        return line.toString();
    }

    /**
     * For styles whose first page shows a bit of everything: the first three apps are also there, videos first
     * because this is a TV. The network has no list: its settings are with the others, and browsers are apps.
     *
     * @return a list for every kind, some can be empty
     */
    static List<List<Item>> byKind(List<Column> columns) {
        List<List<Item>> kinds = new ArrayList<>();
        for (int i = 0; i < NAMES.length; i++) kinds.add(new ArrayList<>());
        for (Column column : columns) kinds.get(column.kind).addAll(column.items);

        List<Item> home = kinds.get(HOME), settings = kinds.get(SETTINGS), network = kinds.get(NETWORK);
        while (home.size() > 2) settings.add(home.remove(2));
        int place = Math.min(2, settings.size());
        for (Item item : network) {
            if (item.about != null) settings.add(place++, item);
            else kinds.get(APPS).add(item);
        }
        network.clear();
        int free = 3;
        for (int kind : new int[]{VIDEO, GAMES, MUSIC, PHOTOS, APPS}) {
            for (Item item : kinds.get(kind)) {
                if (free > 0 && !item.id.equals(STORE)) {
                    home.add(item);
                    free--;
                }
            }
        }
        return kinds;
    }

    private static int kindOf(ApplicationInfo app) {
        for (Object[] group : KNOWN) {
            for (int i = 1; i < group.length; i++) {
                if (app.packageName.startsWith((String) group[i])) return (int) group[0];
            }
        }
        if ((app.flags & ApplicationInfo.FLAG_IS_GAME) != 0) return GAMES;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return APPS;
        switch (app.category) {
            case ApplicationInfo.CATEGORY_GAME: return GAMES;
            case ApplicationInfo.CATEGORY_AUDIO: return MUSIC;
            case ApplicationInfo.CATEGORY_VIDEO: return VIDEO;
            case ApplicationInfo.CATEGORY_IMAGE: return PHOTOS;
            default: return APPS;
        }
    }

    /** TV apps have a wide banner, phone apps only a square icon. */
    private static Bitmap pictureOf(ResolveInfo info, PackageManager pm) {
        Drawable drawable = info.activityInfo.loadBanner(pm);
        int width = 320;
        if (drawable == null) {
            drawable = info.loadIcon(pm);
            width = 180;
        }
        Bitmap bitmap = Bitmap.createBitmap(width, 180, Bitmap.Config.ARGB_8888);
        drawable.setBounds(0, 0, width, 180);
        drawable.draw(new Canvas(bitmap));
        return bitmap;
    }

    private Apps() {
    }
}
