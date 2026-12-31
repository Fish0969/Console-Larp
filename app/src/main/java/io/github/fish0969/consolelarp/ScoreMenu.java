package io.github.fish0969.consolelarp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * What the three menus with achievements share: the points of the user, the list of everything that can be earned,
 * the news that take turns, and the round message near the bottom.
 */
abstract class ScoreMenu extends Menu {

    // Looks: change these freely. The round message, and how many news take turns
    private static final float PILL_Y = 925, PILL_HIGH = 116, PILL_TITLE = 36, PILL_LINE = 31;
    private static final int PILL = 0xF22A2D30, PILL_EDGE = 0xFF74797C, PILL_RING = 0xFF9BDB3F;
    private static final int MOST_NEWS = 5;
    /** The plate with what can be done with an app, see drawSheet. */
    private static final float OPTIONS_WIDE = 560, OPTION_HIGH = 74, ORDER_HIGH = 70;
    // In seconds: how long each of the news is seen, how long the change takes, and how long the list of the achievements needs to come
    private static final float NEWS_TIME = 5, NEWS_MOVE = 0.45f, OPEN_MOVE = 0.45f;

    /** The card of the user, which opens the list of the achievements. */
    static final String ACHIEVEMENTS = "own:achievements";

    /** One achievement with its words. The id of its item also starts with "own:". */
    static final class Goal {
        final Apps.Item item;
        final String points, state;
        final float progress;
        final boolean earned;

        Goal(Apps.Item item, String points, String state, float progress, boolean earned) {
            this.item = item;
            this.points = points;
            this.state = state;
            this.progress = progress;
            this.earned = earned;
        }
    }

    final Typeface normal;
    /** A soft round light, in any colour. */
    final Bitmap glow = drawGlow();

    final List<Goal> goals = new ArrayList<>();
    private final List<Apps.Item> goalItems = new ArrayList<>();
    /** The points and the level of the user, how many achievements there are, and how near the next level is. */
    String score = "", level = "", earned = "";
    float toNextLevel;
    Apps.Item card;

    /** What was installed or updated lately, the newest first, and a line about each. */
    final List<Apps.Item> news = new ArrayList<>();
    final List<String> newsLines = new ArrayList<>();
    /** Which of them is shown, which one was it before, and how far the change is, from 0 to 1. */
    int spot, spotBefore;
    float spotTurn = 1;
    private float spotAge;
    /** Where the one that is shown is in the first line, or -1. */
    private int spotPlace;

    private List<List<Apps.Item>> menu = Collections.emptyList();
    private int start;
    /** True while the list of the achievements is open, and how far it has come, from 0 to 1. */
    boolean inside;
    float opened;

    /** The app that opens now, with its colours. */
    private Bitmap launched, launchedColours;

    private Note told;
    private String toldTitle, toldLine;
    private float toldWide;

    ScoreMenu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context, open, moved);
        normal = Typeface.createFromAsset(context.getAssets(), "selawik.ttf");
        loadIcon(R.drawable.line_user);
        loadIcon(R.drawable.line_trophy);
    }

    // ---- Words ----

    /** Has to run first when the apps are loaded. */
    final void prepare(List<Apps.Item> apps) {
        List<Facts.Trophy> all = facts.earned();
        int points = Facts.points(all);
        score = String.valueOf(points);
        level = getContext().getString(R.string.level, Facts.level(points));
        toNextLevel = Facts.toNextLevel(points);
        goals.clear();
        goalItems.clear();
        for (Facts.Trophy trophy : facts.trophies) {
            // Only here they are not called trophies
            String about = trophy.grade == Facts.PLATINUM ? getContext().getString(R.string.achievements_all) : trophy.about;
            Apps.Item item = new Apps.Item("own:achievement" + goals.size(), trophy.name, about, new Intent(), null);
            boolean done = trophy.earned > 0;
            goals.add(new Goal(item, String.valueOf(worth(trophy)),
                    done ? say(R.string.unlocked, ago(trophy.earned)) : say(R.string.progress, (int) (100 * trophy.progress) + "%"),
                    done ? 1 : trophy.progress, done));
            goalItems.add(item);
        }
        earned = getContext().getString(R.string.place_of, Facts.earned(facts.trophies).size(), goals.size());
        card = new Apps.Item(ACHIEVEMENTS, getContext().getString(R.string.achievements), "", new Intent(), null);

        String shown = news.isEmpty() ? "" : news.get(spot).id;
        news.clear();
        newsLines.clear();
        spot = 0;
        for (Facts.News one : facts.news) {
            for (Apps.Item item : apps) {
                if (!item.id.equals(one.id) || news.size() == MOST_NEWS) continue;
                if (one.id.equals(shown)) spot = news.size();
                news.add(item);
                newsLines.add(say(one.added ? R.string.installed : R.string.updated, ago(one.when)));
            }
        }
        spotTurn = 1;
    }

    private static int worth(Facts.Trophy trophy) {
        return Facts.points(Collections.singletonList(trophy));
    }

    /** Like "Last opened: Yesterday". */
    final String say(int what, String how) {
        return getContext().getString(R.string.fact, getContext().getString(what), how);
    }

    /** What the line under a name says. Some settings pages tell how it is now, the others what they are for. */
    final String factOf(Apps.Item item) {
        if (item.about == null) {
            long last = facts.app(item.id).last;
            return say(R.string.last_opened, ago(last));
        }
        switch (item.id) {
            case ACHIEVEMENTS:
                return earned;
            case Settings.ACTION_INTERNAL_STORAGE_SETTINGS:
                return facts.space == 0 ? item.about
                        : getContext().getString(R.string.free_space, Facts.size(facts.free), Facts.size(facts.space));
            case Settings.ACTION_WIFI_SETTINGS:
                return getContext().getString(!facts.online ? R.string.offline : facts.cable ? R.string.cable : R.string.connected);
            case Settings.ACTION_BLUETOOTH_SETTINGS:
                if (facts.remote == null) return item.about;
                return facts.battery < 0 ? facts.remote : getContext().getString(R.string.remote_battery, facts.remote, facts.battery);
            default:
                return item.about;
        }
    }

    /** The apps that were opened last come first, then the others, videos first because this is a TV. Without the store. */
    static List<Apps.Item> recent(List<Apps.Column> columns, Facts facts) {
        List<Apps.Item> apps = new ArrayList<>();
        int videos = 0;
        for (Apps.Column column : columns) {
            for (Apps.Item item : column.items) {
                if (item.about != null || item.id.equals(Apps.STORE)) continue;
                apps.add(column.kind == Apps.VIDEO ? videos++ : apps.size(), item);
            }
        }
        apps.sort((a, b) -> Long.compare(facts.app(b.id).last, facts.app(a.id).last));
        return apps;
    }

    // ---- The menu and the list of the achievements ----

    /**
     * @param start     the line that is chosen when stayOn is not there
     * @param spotPlace where the news take turns in the first line, or -1
     */
    final void setMenu(List<List<Apps.Item>> menu, int start, int spotPlace, String stayOn) {
        this.menu = menu;
        this.start = start;
        this.spotPlace = spotPlace;
        show(stayOn);
    }

    /** Puts the menu on the screen, or the achievements. */
    void show(String stayOn) {
        if (menu.isEmpty()) lines = menu;
        else if (inside) setLines(Collections.singletonList(goalItems), 0, stayOn);
        else setLines(menu, start, stayOn);
    }

    @Override
    void press() {
        if (lines.isEmpty()) return;
        if (!chosen().id.startsWith("own:")) {
            super.press();
        } else if (!inside) {
            inside = true;
            show(null);
            changed();
        }
    }

    @Override
    boolean back() {
        if (!inside) return false;
        inside = false;
        show(ACHIEVEMENTS);
        return true;
    }

    @Override
    boolean animate(float seconds) {
        opened = Math.max(0, Math.min(1, opened + (inside ? seconds : -seconds) / OPEN_MOVE));
        spotTurn = Math.min(1, spotTurn + seconds / NEWS_MOVE);
        // Not while they are chosen, because OK has to open what is seen
        boolean still = inside || lines.isEmpty() || spotPlace < 0 || news.size() < 2 || line == 0 && place[0] == spotPlace;
        spotAge = still ? 0 : spotAge + passed;
        if (spotAge > NEWS_TIME) {
            spotAge = spotTurn = 0;
            spotBefore = spot;
            spot = (spot + 1) % news.size();
            menu.get(0).set(spotPlace, news.get(spot));
        }
        return super.animate(seconds) | opened != (inside ? 1 : 0) | spotTurn != 1;
    }

    /** Nothing glows in these styles, but the news change. */
    @Override
    long rest(long now) {
        return Math.max(GLOW, Math.min(STILL, (long) (1000 * (NEWS_TIME - spotAge)) + 1));
    }

    // ---- Drawing ----

    /** From 0 to 1, slowly at both ends. Also takes numbers below and above. */
    static float ease(float part) {
        part = Math.max(0, Math.min(1, part));
        return part * part * (3 - 2 * part);
    }

    /** x and y are the middle. */
    final void drawLight(Canvas canvas, float x, float y, float wide, float high, int colour) {
        fill(colour);
        drawInto(canvas, glow, x - wide / 2, y - high / 2, x + wide / 2, y + high / 2);
    }

    /** From the left, around x, or up to x. @return how wide it is */
    final float write(Canvas canvas, String words, float x, float y, float size, Typeface face, int colour, Paint.Align align) {
        text.setTypeface(face);
        text.setTextSize(size);
        text.setTextAlign(align);
        text.setColor(colour);
        canvas.drawText(words, x, y, text);
        return text.measureText(words);
    }

    /** From the left, and never wider than this. */
    final void write(Canvas canvas, String words, float x, float y, float size, Typeface face, int colour, float wide) {
        text.setTypeface(face);
        text.setTextSize(size);
        write(canvas, shorten(words, wide), x, y, size, face, colour, Paint.Align.LEFT);
    }

    /** An arrow on both sides of an app that is moved. */
    final void drawArrows(Canvas canvas, float left, float right, float y, int colour) {
        for (int side = -1; side <= 1; side += 2) {
            float x = side < 0 ? left - 5 : right + 5;
            fill(colour);
            canvas.drawCircle(x, y, 23, paint);
            stroke(Color.WHITE, 4.5f);
            canvas.drawLine(x - side * 4, y - 9, x + side * 5, y, paint);
            canvas.drawLine(x + side * 5, y, x - side * 4, y + 9, paint);
        }
    }

    /** What can be done with an app: a plate in the middle, with a line around the chosen one. */
    final void drawSheet(Canvas canvas, float width, float corner, int plate, int words, int quiet, int mark) {
        int layer = options.seen < 1 ? canvas.saveLayerAlpha(0, 0, width, 1080, (int) (255 * options.seen)) : canvas.save();
        fill(0xB0000000);
        canvas.drawRect(0, 0, width, 1080, paint);
        float high = 146 + options.down(options.rows.size(), OPTION_HIGH, ORDER_HIGH);
        float left = (width - OPTIONS_WIDE) / 2, right = left + OPTIONS_WIDE, top = (1080 - high) / 2 + 30 * (1 - options.seen);
        fill(plate);
        canvas.drawRoundRect(left, top, right, top + high, corner, corner, paint);
        write(canvas, options.app.name, left + 40, top + 72, 36, normal, words, OPTIONS_WIDE - 80f);
        top += 118;
        for (int i = 0; i < options.rows.size(); i++) {
            float y = top + options.down(i, OPTION_HIGH, ORDER_HIGH);
            write(canvas, options.name(i), left + 44, y + 47, 29, normal, words, Paint.Align.LEFT);
            if (options.rows.get(i) == Options.LAST_OPENED) write(canvas, getContext().getString(R.string.order), left + 40, y - 20, 24, normal, quiet, Paint.Align.LEFT);
            if (!options.isMarked(i)) continue;
            fill(mark);
            canvas.drawCircle(right - 60, y + 36, 8, paint);
        }
        float y = top + options.down(options.position, OPTION_HIGH, ORDER_HIGH);
        stroke(mark, 4.5f);
        canvas.drawRoundRect(left + 24, y + 5, right - 24, y + OPTION_HIGH - 5, corner, corner, paint);
        canvas.restoreToCount(layer);
    }

    /** Opens an app or a settings page, and remembers how an app looks for drawLaunch. */
    final void launch(Apps.Item item) {
        launched = item.about == null ? item.picture.bitmap : null;
        if (launched != null) launchedColours = coloursOf(launched);
        open(item);
    }

    /** The colours of the app fill the screen, with its picture in the middle. */
    final void drawLaunch(Canvas canvas, float width, float gone) {
        float way = ease(gone);
        if (launched != null) {
            fill(fade(Color.WHITE, way));
            drawInto(canvas, launchedColours, 0, 0, width, 1080);
        }
        fill(fade(Color.BLACK, launched == null ? way : 0.35f * way));
        canvas.drawRect(0, 0, width, 1080, paint);
        if (launched == null) return;
        float half = (isBanner(launched) ? 320 : 150) * (0.9f + 0.1f * way), high = half * launched.getHeight() / launched.getWidth();
        fill(fade(Color.WHITE, way));
        drawInto(canvas, launched, width / 2 - half, 540 - high, width / 2 + half, 540 + high);
    }

    /** First its round part comes, then it opens to both sides. */
    @Override
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        if (note != told) write(note, width - 200);
        float round = PILL_HIGH / 2 * ease(seen * 2.2f), open = ease((seen - 0.4f) / 0.5f);
        float half = (toldWide - PILL_HIGH) / 2 * open, x = width / 2 - half, ring = round * 0.76f;
        if (round < 1) return;
        fill(0x50000000);
        canvas.drawRoundRect(x - round - 5, PILL_Y - round + 1, width / 2 + half + round + 5, PILL_Y + round + 9, round, round, paint);
        fill(PILL);
        canvas.drawRoundRect(x - round, PILL_Y - round, width / 2 + half + round, PILL_Y + round, round, round, paint);
        stroke(PILL_EDGE, 3);
        canvas.drawRoundRect(x - round, PILL_Y - round, width / 2 + half + round, PILL_Y + round, round, round, paint);

        stroke(0x38FFFFFF, 6);
        canvas.drawCircle(x, PILL_Y, ring, paint);
        stroke(PILL_RING, 6);
        box.set(x - ring, PILL_Y - ring, x + ring, PILL_Y + ring);
        float turned = SystemClock.uptimeMillis() % 1200 * 0.3f;
        canvas.drawArc(box, turned, 95, false, paint);
        canvas.drawArc(box, turned + 180, 95, false, paint);
        drawIcon(canvas, note.icon, x, PILL_Y, round * 0.95f, Color.WHITE);

        float words = ease((seen - 0.8f) / 0.2f);
        text.setTypeface(normal);
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(PILL_TITLE);
        text.setColor(fade(Color.WHITE, words));
        canvas.drawText(toldTitle, x + round + 18, PILL_Y - 8, text);
        text.setTextSize(PILL_LINE);
        text.setColor(fade(0xFFC9CED0, words));
        canvas.drawText(toldLine, x + round + 18, PILL_Y + 33, text);
    }

    private void write(Note note, float most) {
        told = note;
        boolean goal = note.icon == R.drawable.line_trophy;
        toldTitle = goal ? getContext().getString(R.string.achievement_unlocked) : note.title;
        toldLine = note.line;
        for (Facts.Trophy trophy : facts.earned()) {
            if (!goal || !trophy.name.equals(note.line)) continue;
            toldLine = getContext().getString(R.string.points, worth(trophy)) + " - " + note.line;
            break;
        }
        float words = most - PILL_HIGH - 70;
        text.setTypeface(normal);
        text.setTextSize(PILL_TITLE);
        toldTitle = shorten(toldTitle, words);
        float wide = text.measureText(toldTitle);
        text.setTextSize(PILL_LINE);
        toldLine = shorten(toldLine, words);
        toldWide = Math.max(wide, text.measureText(toldLine)) + PILL_HIGH + 70;
    }

    /** A soft round light, only its shape. */
    static Bitmap drawGlow() {
        int[] colours = new int[9];
        for (int i = 0; i < colours.length; i++) colours[i] = fade(Color.BLACK, 1 - ease(i / 8f));
        Bitmap bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 256, 256, new RadialGradient(128, 128, 128, colours, null, Shader.TileMode.CLAMP), null);
        return bitmap.extractAlpha();
    }
}
