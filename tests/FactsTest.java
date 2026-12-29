package io.github.fish0969.consolelarp;

import java.util.Arrays;

/** Trophies, points, sizes and the order of the apps, without a device. */
public final class FactsTest {
    public static void main(String[] args) {
        Facts facts = new Facts();
        check(facts.earned().isEmpty() && facts.progress(0) == 0, "nothing at the start");
        for (int i = 0; i < 5; i++) {
            Facts.App app = new Facts.App();
            app.opened = i;
            facts.apps.put("app" + i, app);
        }
        facts.opened = 50;
        facts.days = 7;
        check(facts.progress(0) == 1, "one app is enough for the first trophy");
        check(facts.progress(1) == 0.8f, "four of five different apps");
        check(facts.progress(4) == 1 && facts.progress(8) == 0.5f, "days, and half of 100 times");
        check(facts.progress(Facts.RULES.length - 1) == 2 / 11f, "the last one counts the others");
        check((int) Facts.RULES[Facts.RULES.length - 1][2] == Facts.RULES.length - 1, "the last one needs all others");
        check(facts.app("nobody").opened == 0, "an app that nobody knows");

        facts.trophies.add(new Facts.Trophy("old", "", Facts.GOLD, 1, 10));
        facts.trophies.add(new Facts.Trophy("not yet", "", Facts.PLATINUM, 0.5f, 0));
        facts.app("app1").trophies.add(new Facts.Trophy("new", "", Facts.BRONZE, 1, 20));
        check(facts.earned().size() == 2 && facts.earned().get(0).name.equals("new"), "the newest trophy first");
        int points = Facts.points(facts.earned());
        check(points == 60 && Facts.level(points) == 2 && Facts.toNextLevel(points) == 0.2f, "points and level");
        check(Facts.count(facts.earned())[Facts.GOLD] == 1, "one of gold");
        check(Facts.size(12_340_000_000L).equals("12.3 GB") && Facts.size(45_400_000).equals("45 MB")
                && Facts.size(10).equals("1 MB"), "sizes");

        facts.app("app2").last = 200;
        facts.app("app3").last = 300;
        check(sorted(facts, "app1", "app2", "app3").equals("[app3, app2, app1]"), "the last opened first");
        facts.order = Facts.BY_NAME;
        check(sorted(facts, "app3", "app1", "app2").equals("[app1, app2, app3]"), "by name");
        facts.order = Facts.OWN;
        facts.own.addAll(Arrays.asList("app1", "app2", "app3"));
        facts.put("app1", "app2", true);
        check(facts.own.toString().equals("[app2, app1, app3]"), "one to the right");
        facts.put("app3", "app1", false);
        check(facts.own.toString().equals("[app2, app3, app1]"), "one to the left");
        facts.put("app1", null, false);
        check(sorted(facts, "app0", "app3", "app1", "app2").equals("[app1, app2, app3, app0]"), "first, and new ones at the end");
        System.out.println("Facts: OK");
    }

    private static String sorted(Facts facts, String... ids) {
        Arrays.sort(ids, (a, b) -> facts.compare(a, a, b, b));
        return Arrays.toString(ids);
    }

    private static void check(boolean right, String what) {
        if (!right) throw new AssertionError(what);
    }
}
