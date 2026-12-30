package io.github.fish0969.consolelarp;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the menus can tell about this TV. Nothing is made up: Tv measures it, or counts it while the menu is used.
 * Plain numbers without Android, so that the tests can read it.
 */
final class Facts {

    static final int BRONZE = 0, SILVER = 1, GOLD = 2, PLATINUM = 3;

    /** The trophies of the whole TV: a name for saving, the grade, and how much of it is needed. Texts are in Tv. */
    static final Object[][] RULES = {
            {"hello", BRONZE, 1}, {"explorer", BRONZE, 5}, {"early", BRONZE, 1}, {"night", BRONZE, 1}, {"habit", BRONZE, 7},
            {"globe", SILVER, 15}, {"collector", SILVER, 25}, {"styles", SILVER, 17}, {"busy", SILVER, 100},
            {"friend", GOLD, 100}, {"unstoppable", GOLD, 1000}, {"master", PLATINUM, 11}};
    /** Every app has these five: how often it has to be opened, and the grade. */
    static final int[] STEPS = {1, 5, 20, 50, 100}, STEP_GRADES = {BRONZE, BRONZE, SILVER, GOLD, PLATINUM};
    /** What a trophy is worth, by its grade. */
    private static final int[] POINTS = {10, 25, 50, 100};
    private static final int LEVEL = 50;

    /** The storage in bytes, 0 when the TV does not say it. */
    long free, space;
    boolean online, cable;
    /** The name that the user wrote in the program on the computer, or null. */
    String player;
    /** The name of the remote control, or null when the TV does not know it, like every infrared one. */
    String remote;
    /** How full its battery is, from 0 to 100, or -1 when the TV does not say it. */
    int battery = -1;
    /** What was installed or updated lately, the newest first. */
    final List<News> news = new ArrayList<>();
    /** By the id of the app. */
    final Map<String, App> apps = new HashMap<>();
    /** Of the whole TV, always all of them and in the same order. */
    final List<Trophy> trophies = new ArrayList<>();
    /** Earned since the menu was seen last. */
    final List<Trophy> fresh = new ArrayList<>();
    /** How often something was opened, on how many days, and how many styles were tried. */
    int opened, days, styles;
    boolean early, night;

    /** How the apps are sorted: the last opened first, by their names, or in the own order of the user. Options has the same order. */
    static final int BY_TIME = 0, BY_NAME = 1, OWN = 2;
    int order;
    /** The ids of all apps in the own order, empty when there never was one. */
    final List<String> own = new ArrayList<>();
    private final Collator alphabet = Collator.getInstance();

    /** Which of two apps comes first. New apps are not in the own order yet, so they are at its end. */
    int compare(String id, String name, String otherId, String otherName) {
        if (order == BY_NAME) return alphabet.compare(name, otherName);
        int here = own.indexOf(id), there = own.indexOf(otherId);
        if (order == OWN && here != there) return here < 0 ? 1 : there < 0 ? -1 : here - there;
        return Long.compare(app(otherId).last, app(id).last);
    }

    /** Puts an app beside another one in the own order, or at the beginning when there is no other one. */
    void put(String id, String beside, boolean after) {
        own.remove(id);
        own.add(beside == null ? 0 : own.indexOf(beside) + (after ? 1 : 0), id);
    }

    static final class News {
        String id;
        /** False when it was only updated. */
        boolean added;
        long when;
    }

    static final class App {
        long size, installed, updated;
        String version = "";
        int opened;
        /** When it was opened last, 0 for never. */
        long last;
        final List<Trophy> trophies = new ArrayList<>();
    }

    static final class Trophy {
        final String name, about;
        final int grade;
        /** From 0 to 1. */
        final float progress;
        /** When it was reached, 0 when it was not. */
        long earned;

        Trophy(String name, String about, int grade, float progress, long earned) {
            this.name = name;
            this.about = about;
            this.grade = grade;
            this.progress = progress;
            this.earned = earned;
        }
    }

    /** What is known about an app, never null. */
    App app(String id) {
        App app = apps.get(id);
        return app == null ? new App() : app;
    }

    /** How far a trophy of the whole TV is, from 0 to 1. */
    float progress(int rule) {
        int have = 0;
        switch ((String) RULES[rule][0]) {
            case "hello": case "busy": case "unstoppable": have = opened; break;
            case "explorer": case "globe": for (App app : apps.values()) if (app.opened > 0) have++; break;
            case "early": have = early ? 1 : 0; break;
            case "night": have = night ? 1 : 0; break;
            case "habit": case "friend": have = days; break;
            case "collector": have = apps.size(); break;
            case "styles": have = styles; break;
            case "master": for (int i = 0; i < RULES.length - 1; i++) if (progress(i) == 1) have++; break;
        }
        return Math.min(1, have / (float) (int) RULES[rule][2]);
    }

    /** All trophies that were reached, also those of the apps, the newest first. */
    List<Trophy> earned() {
        List<Trophy> all = new ArrayList<>(trophies);
        for (App app : apps.values()) all.addAll(app.trophies);
        return earned(all);
    }

    static List<Trophy> earned(List<Trophy> from) {
        List<Trophy> earned = new ArrayList<>(from);
        earned.removeIf(trophy -> trophy.earned == 0);
        earned.sort((a, b) -> Long.compare(b.earned, a.earned));
        return earned;
    }

    /** How many there are of every grade, from bronze to platinum. */
    static int[] count(List<Trophy> earned) {
        int[] count = new int[4];
        for (Trophy trophy : earned) count[trophy.grade]++;
        return count;
    }

    static int points(List<Trophy> earned) {
        int points = 0;
        for (Trophy trophy : earned) points += POINTS[trophy.grade];
        return points;
    }

    /** The level goes up with every 50 points and starts at 1. */
    static int level(int points) {
        return 1 + points / LEVEL;
    }

    /** From 0 to 1, how near the next level is. */
    static float toNextLevel(int points) {
        return points % LEVEL / (float) LEVEL;
    }

    /** Written like on a box: 12.3 GB, or 45 MB. */
    static String size(long bytes) {
        return bytes >= 1_000_000_000L ? String.format(Locale.US, "%.1f GB", bytes / 1e9)
                : Math.max(1, Math.round(bytes / 1e6)) + " MB";
    }
}
