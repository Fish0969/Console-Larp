package io.github.fish0969.consolelarp;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.format.DateFormat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The first style: the columns form a bar from left to right, and the apps of the chosen
 * column run up and down through it. The trophies and the news have their own lists, one step deeper.
 * The moving background is behind it, see Wave.
 */
final class CrossMenu extends Menu {

    // Looks: change these freely
    private static final float COLUMN_X = 566, COLUMN_GAP = 205;
    private static final float ICON_SIZE = 86, CHOSEN_ICON_SIZE = 128;
    private static final float PICTURE_HEIGHT = 60, CHOSEN_PICTURE_HEIGHT = 120;
    /** How big an icon without a wrench is, compared to the other pictures. */
    private static final float ICON_PART = 0.78f;
    private static final float TEXT_X = 130, TEXT_SIZE = 36.6f, ABOUT_SIZE = 26, VALUE_SIZE = 30;
    /** What stays free at the right edge: for names, for names beside the clock, and for the values in a list. */
    private static final float MARGIN = COLUMN_GAP, CLOCK_MARGIN = 440, VALUE_MARGIN = 150, VALUE_WIDE = 220;
    /** How far everything goes to the left when a list opens, and how far the list comes from the right. */
    private static final float DEEPER = 300, LIST_X = COLUMN_X + 40, LIST_COMES = 160;
    /** Rows of a list disappear softly between these heights, because the clock is above. */
    private static final float LIST_TOP = 150, LIST_SOFT = 60;
    /** The colours of the trophies: bronze, silver, gold and platinum. */
    private static final int[] GRADES = {0xFFD9894C, 0xFFD2DAE2, 0xFFF6C63C, 0xFFB4E2FF};

    /** The start: how long, and from when to when the columns appear, from 0 to 1. The rest follows. */
    private static final float START = 1.5f, FIRST_ICON = 0.3f, LAST_ICON = 0.62f, ONE_ICON = 0.18f, REST = 0.8f;
    /** How many lights the wave of the start and the ring have. */
    private static final int WAVE_LIGHTS = 70, RING_LIGHTS = 14;

    private final Picture[] icons = new Picture[Icons.COLUMNS.length];
    private List<Apps.Column> columns = Collections.emptyList();

    /** The items that open a list. Their lists are the last ones in lines, in the same order. */
    private final List<Folder> folders = new ArrayList<>();
    /** From 0 for the columns to 1 for a list. */
    private float depth;
    /** The list that is on the screen, also while it closes. */
    private int shown;
    private float columnPosition;

    /** The texts of every item: the name, the same beside the clock, the line under it, and the value at the right. */
    private String[][] names = {}, shortNames, under, values;
    private float writtenWidth;
    /** The line and the value of what is only in the lists. */
    private final Map<Apps.Item, String> listUnder = new HashMap<>(), listValues = new HashMap<>();
    /** The grade of a trophy, and those that are not earned yet. */
    private final Map<Apps.Item, Integer> grades = new HashMap<>();
    private final Set<Apps.Item> missing = new HashSet<>();
    private Apps.Item level;
    /** How many trophies there are of every grade. */
    private final String[] count = new String[GRADES.length];

    private String clock = "";
    private float hours, minutes;
    /** While a note is there, the clock is not. */
    private float noted;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Bitmap glow = drawGlow();
    /** Gives the glass of the icons the colour of the background. */
    private final ColorFilter tint;
    private final ColorFilter[] metal = new ColorFilter[GRADES.length];

    private static final class Folder {
        final int column;
        final Apps.Item item;

        Folder(int column, Apps.Item item) {
            this.column = column;
            this.item = item;
        }
    }

    /** @param colour one of those in Sky */
    CrossMenu(Context context, Consumer<Apps.Item> open, Runnable moved, int colour) {
        super(context, open, moved);
        tint = colour == 0 ? null : new ColorMatrixColorFilter(Sky.glass(colour));
        pen.setStrokeCap(Paint.Cap.ROUND);
        text.setStrokeJoin(Paint.Join.ROUND);
        for (int kind = 0; kind < icons.length; kind++) icons[kind] = Icons.column(context, kind);
        loadIcon(R.drawable.line_trophy);
        for (int grade = 0; grade < metal.length; grade++) metal[grade] = metal(GRADES[grade]);
    }

    // ---- What is where ----

    @Override
    void setColumns(List<Apps.Column> loaded, String stayOn) {
        columns = loaded;
        folders.clear();
        listUnder.clear();
        listValues.clear();
        grades.clear();
        missing.clear();
        if (loaded.isEmpty()) {
            lines = Collections.emptyList();
            depth = 0;
            return;
        }

        List<List<Apps.Item>> all = new ArrayList<>(), lists = new ArrayList<>();
        int start = loaded.size() - 1, home = 0, games = -1;
        for (int i = 0; i < loaded.size(); i++) {
            all.add(new ArrayList<>(loaded.get(i).items));
            int kind = loaded.get(i).kind;
            if (kind == Apps.VIDEO) start = i;
            if (kind == Apps.HOME) home = i;
            if (kind == Apps.GAMES) games = i;
        }
        addFolder(all, lists, games < 0 ? home : games, "trophies", R.string.trophies, R.drawable.line_trophy, trophies());
        addFolder(all, lists, home, "news", R.string.whats_new, R.drawable.line_news, news());
        all.addAll(lists);
        setLines(all, start, stayOn);

        // Our own items are above the first real one, as if somebody had just gone past them
        for (int i = 0; i < loaded.size(); i++) {
            if (i == line && chosenId().equals(stayOn)) continue;
            while (place[i] < all.get(i).size() - 1 && isOwn(all.get(i).get(place[i]))) place[i]++;
            placePosition[i] = place[i];
        }
        if (inList()) {
            // Back leads to the item that opened this list
            shown = line;
            place[column()] = all.get(column()).indexOf(folder().item);
            placePosition[column()] = place[column()];
        } else {
            depth = 0;
        }
        columnPosition = column();
        writtenWidth = 0;
    }

    /** An item at the top of a column that opens a list. */
    private void addFolder(List<List<Apps.Item>> all, List<List<Apps.Item>> lists, int column, String id, int name, int icon, List<Apps.Item> list) {
        if (list.isEmpty()) return;
        // The first row says it in short
        Apps.Item first = list.get(0);
        String about = isOwn(first) ? first.name + "   " + listUnder.get(first) : first.name + "   " + listValues.get(first);
        Apps.Item item = own(id, getContext().getString(name), about, Icons.load(getContext(), icon));
        all.get(column).add(0, item);
        lists.add(list);
        folders.add(new Folder(column, item));
    }

    /** Something that is no app and no page, so it must never be opened. */
    private static Apps.Item own(String id, String name, String about, Picture picture) {
        return new Apps.Item("own:" + id, name, about, new Intent(), picture);
    }

    private static boolean isOwn(Apps.Item item) {
        return item.id.startsWith("own:");
    }

    /** The level, the trophies of this system, and then the apps that have some, the last used one first. */
    private List<Apps.Item> trophies() {
        List<Apps.Item> list = new ArrayList<>();
        if (facts.trophies.isEmpty()) return list;
        List<Facts.Trophy> earned = facts.earned();
        int points = Facts.points(earned);
        int[] many = Facts.count(earned);
        for (int i = 0; i < count.length; i++) count[i] = String.valueOf(many[i]);
        level = own("level", getContext().getString(R.string.level, Facts.level(points)), "", Icons.load(getContext(), R.drawable.line_crown));
        listUnder.put(level, points == 0 ? getContext().getString(R.string.trophies_none) : getContext().getString(R.string.points, points));
        list.add(level);

        Picture cup = Icons.load(getContext(), R.drawable.line_trophy);
        for (Facts.Trophy trophy : facts.trophies) {
            Apps.Item item = own("trophy:" + list.size(), trophy.name, trophy.about, cup);
            listUnder.put(item, trophy.about);
            listValues.put(item, trophy.earned > 0 ? ago(trophy.earned) : (int) (100 * trophy.progress) + "%");
            grades.put(item, trophy.grade);
            if (trophy.earned == 0) missing.add(item);
            list.add(item);
        }

        List<Apps.Item> apps = new ArrayList<>();
        for (Apps.Column column : columns) {
            for (Apps.Item app : column.items) {
                if (app.about == null && !Facts.earned(facts.app(app.id).trophies).isEmpty()) apps.add(app);
            }
        }
        apps.sort((a, b) -> Long.compare(facts.app(b.id).last, facts.app(a.id).last));
        for (Apps.Item app : apps) {
            Apps.Item item = own("app:" + app.id, app.name, "", app.picture);
            List<Facts.Trophy> all = facts.app(app.id).trophies;
            String next = all.get(all.size() - 1).name;
            for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).earned == 0) next = all.get(i).about;
            listUnder.put(item, next);
            listValues.put(item, getContext().getString(R.string.place_of, Facts.earned(all).size(), all.size()));
            list.add(item);
        }
        return list;
    }

    /** The apps that were installed or updated lately. */
    private List<Apps.Item> news() {
        List<Apps.Item> list = new ArrayList<>();
        Map<String, Apps.Item> apps = new HashMap<>();
        for (Apps.Column column : columns) {
            for (Apps.Item item : column.items) if (item.about == null) apps.put(item.id, item);
        }
        for (Facts.News news : facts.news) {
            Apps.Item app = apps.remove(news.id);
            if (app == null) continue;
            String version = facts.app(app.id).version;
            listUnder.put(app, getContext().getString(news.added ? R.string.installed : R.string.updated)
                    + (version.isEmpty() ? "" : "   " + getContext().getString(R.string.version) + " " + version));
            listValues.put(app, ago(news.when));
            list.add(app);
        }
        return list;
    }

    /** Makes all texts once, so nothing has to be measured while it moves. */
    private void write(float width) {
        writtenWidth = width;
        names = new String[lines.size()][];
        shortNames = new String[lines.size()][];
        under = new String[lines.size()][];
        values = new String[lines.size()][];
        for (int i = 0; i < lines.size(); i++) {
            List<Apps.Item> items = lines.get(i);
            boolean list = i >= columns.size();
            float wide = list ? width - LIST_X - TEXT_X - VALUE_MARGIN - VALUE_WIDE : width - COLUMN_X - TEXT_X - MARGIN;
            names[i] = new String[items.size()];
            shortNames[i] = new String[items.size()];
            under[i] = new String[items.size()];
            values[i] = new String[items.size()];
            for (int j = 0; j < items.size(); j++) {
                Apps.Item item = items.get(j);
                text.setTextSize(TEXT_SIZE);
                names[i][j] = shorten(item.name, wide);
                shortNames[i][j] = list ? names[i][j] : shorten(item.name, width - COLUMN_X - TEXT_X - CLOCK_MARGIN);
                text.setTextSize(ABOUT_SIZE);
                String about = list ? listUnder.get(item) : aboutOf(item);
                under[i][j] = about == null ? null : shorten(about, wide);
                values[i][j] = list ? listValues.get(item) : null;
            }
        }
    }

    /** The line under a name: something real about it, or what a page is for. */
    private String aboutOf(Apps.Item item) {
        if (item.about == null) {
            Facts.App app = facts.app(item.id);
            String size = app.size == 0 ? null : Facts.size(app.size);
            if (app.last == 0) return size;
            String last = getContext().getString(R.string.last_opened) + ": " + ago(app.last);
            return size == null ? last : last + "   " + size;
        }
        switch (item.id) {
            case Settings.ACTION_WIFI_SETTINGS:
                return getContext().getString(!facts.online ? R.string.offline : facts.cable ? R.string.cable : R.string.wifi_short);
            case Settings.ACTION_INTERNAL_STORAGE_SETTINGS:
                return facts.space == 0 ? item.about
                        : getContext().getString(R.string.free_space, Facts.size(facts.free), Facts.size(facts.space));
            default: return item.about;
        }
    }

    // ---- Remote control ----

    /** The list that is open is one of the last lines. */
    private boolean inList() {
        return line >= columns.size();
    }

    /** What opened the list that is on the screen, or was there last. */
    private Folder folder() {
        return folders.get(shown - columns.size());
    }

    /** The column that is chosen, or where the open list belongs to. */
    private int column() {
        return inList() ? folder().column : line;
    }

    @Override
    String lineName() {
        return inList() ? folder().item.name : columns.get(line).name;
    }

    @Override
    void go(int x, int y) {
        if (lines.isEmpty()) return;
        if (inList()) {
            if (x < 0) back();
            else move(0, y);
        } else if (x <= 0 || line < columns.size() - 1) {
            move(x, y); // the lists are behind the last column
        }
    }

    @Override
    void press() {
        if (lines.isEmpty()) return;
        for (int i = 0; i < folders.size(); i++) {
            if (folders.get(i).item != chosen()) continue;
            line = shown = columns.size() + i;
            place[line] = 0;
            placePosition[line] = 0;
            changed();
            return;
        }
        if (!isOwn(chosen())) super.press();
    }

    @Override
    boolean back() {
        if (lines.isEmpty() || !inList()) return false;
        line = column();
        changed();
        return true;
    }

    // ---- Drawing ----

    @Override
    boolean animate(float seconds) {
        boolean moving = super.animate(seconds);
        if (lines.isEmpty()) return moving;
        columnPosition = Motion.approach(columnPosition, column(), seconds);
        depth = Motion.approach(depth, inList() ? 1 : 0, seconds);
        return moving || columnPosition != column() || depth != (inList() ? 1 : 0);
    }

    @Override
    void drawMenu(Canvas canvas, float width, long now) {
        if (width != writtenWidth && !lines.isEmpty()) write(width);
        float breath = 0.5f + 0.5f * (float) Math.sin(now / 600.0), rest = part(started, REST, 1);
        for (int i = 0; i < columns.size(); i++) drawColumn(canvas, width, i, breath, rest);
        if (depth > 0) drawList(canvas, width, breath);
        if (noted < 1) drawClock(canvas, width, rest * (1 - noted));
        noted = 0;
    }

    /** From 0 to 1 while a value goes from one number to another. */
    private static float part(float value, float from, float to) {
        return Math.max(0, Math.min(1, (value - from) / (to - from)));
    }

    private void drawColumn(Canvas canvas, float width, int index, float breath, float rest) {
        Apps.Column current = columns.get(index);
        float x = COLUMN_X + (index - columnPosition) * COLUMN_GAP - DEEPER * depth;
        float close = close(index, columnPosition);
        if (x < -COLUMN_GAP || x > width + COLUMN_GAP) return;
        float visible = part(close, 0.5f, 1) * rest; // so two columns are never seen at the same time

        if (visible > 0) {
            Apps.Item opened = depth > 0 ? folder().item : null;
            for (int i = 0; i < lines.get(index).size(); i++) {
                float distance = i - placePosition[index];
                float y = Motion.rowY(distance);
                if (y < -60 || y > 1140) continue;
                // Only the picture of what was opened stays while its list is there
                float alpha = visible * (1 - part(depth, 0, 0.45f));
                drawItem(canvas, index, i, x, y, Math.max(0, 1 - Math.abs(distance)), lines.get(index).get(i) == opened ? visible * mix(1, 0.7f, depth) : alpha, alpha, breath);
            }
        }

        // At the start they appear one after the other, and come a bit closer
        float from = mix(FIRST_ICON, LAST_ICON, index / (float) columns.size()), here = part(started, from, from + ONE_ICON);
        float alpha = here * mix(0.68f, 1, close) * (1 - depth * (1 - close));
        if (alpha > 0) {
            icons[current.kind].draw(canvas, x, Motion.BAR_Y, mix(ICON_SIZE, CHOSEN_ICON_SIZE, close) * mix(1.5f, 1, here),
                    alpha, 0.9f * here * (1 - here) * 4, tint);
        }
        if (visible > 0) {
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(ABOUT_SIZE);
            drawText(canvas, current.name, x, Motion.BAR_Y + 84, visible, 0);
        }
    }

    /** The open list, without a bar that it would have to jump over. */
    private void drawList(Canvas canvas, float width, float breath) {
        float x = LIST_X + LIST_COMES * (1 - depth);
        for (int i = 0; i < lines.get(shown).size(); i++) {
            float distance = i - placePosition[shown], y = listY(distance);
            // It waits until the letters of the column are gone
            float alpha = part(depth, 0.5f, 1) * part(y, LIST_TOP, LIST_TOP + LIST_SOFT);
            if (alpha == 0 || y > 1140) continue;
            float chosen = Math.max(0, 1 - Math.abs(distance));
            drawItem(canvas, shown, i, x, y, chosen, alpha, alpha, breath);
            float right = width - VALUE_MARGIN + x - LIST_X;
            if (lines.get(shown).get(i) == level) drawCount(canvas, right, y, alpha * mix(0.48f, 1, chosen));
            if (values[shown][i] == null) continue;
            text.setTextAlign(Paint.Align.RIGHT);
            text.setTextSize(VALUE_SIZE);
            drawText(canvas, values[shown][i], right, y + VALUE_SIZE * 0.35f, alpha * mix(0.48f, 1, chosen), 0);
        }
    }

    /** Below it is the same as in a column, and above it is the mirror of that. */
    private static float listY(float distance) {
        return distance >= 0 ? Motion.rowY(distance) : 2 * Motion.SELECTED_Y - Motion.rowY(-distance);
    }

    /** How many trophies of every grade there are, platinum first. */
    private void drawCount(Canvas canvas, float right, float y, float alpha) {
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(VALUE_SIZE);
        float step = Math.min(122, (right - LIST_X - TEXT_X - 200) / count.length);
        for (int grade = 0; grade < count.length; grade++) {
            float x = right - 34 - grade * step;
            drawIcon(canvas, R.drawable.line_trophy, x - 26, y, 38, fade(GRADES[grade], (float) Math.sqrt(alpha)));
            drawText(canvas, count[grade], x, y + VALUE_SIZE * 0.35f, alpha, 0);
        }
    }

    /**
     * @param visible for the picture, and
     * @param texts   for the letters, both from 0 to 1
     */
    private void drawItem(Canvas canvas, int list, int index, float x, float y, float chosen, float visible, float texts, float breath) {
        Apps.Item item = lines.get(list).get(index);
        // Our glass icons do not shine like the pictures of the apps
        Integer grade = grades.get(item);
        boolean app = item.about == null || item.id.startsWith("own:app:");
        float size = mix(PICTURE_HEIGHT, CHOSEN_PICTURE_HEIGHT, chosen) * (isOwn(item) && !app ? ICON_PART : 1);
        float alpha = visible * mix(0.9f, 1, chosen) * (missing.contains(item) ? 0.45f : 1);
        if (alpha > 0) {
            item.picture.draw(canvas, x, y, size, alpha, app || grade != null ? chosen * mix(0.45f, 0.8f, breath) : 0,
                    grade != null ? metal[grade] : app ? null : tint);
        }
        if (texts == 0) return;

        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(TEXT_SIZE);
        // Makes room for the line under it
        boolean two = under[list][index] != null;
        drawText(canvas, y < Motion.BAR_Y ? shortNames[list][index] : names[list][index], x + TEXT_X, y + TEXT_SIZE * 0.35f - (two ? 8 * chosen : 0),
                texts * mix(0.48f, 1, chosen), chosen * mix(0.6f, 1, breath));
        if (!two || chosen == 0) return;
        text.setTextSize(ABOUT_SIZE);
        drawText(canvas, under[list][index], x + TEXT_X, y + 40, texts * chosen * chosen, 0);
    }

    /** White text with a soft shadow, and with light around it when glow is more than 0. */
    private void drawText(Canvas canvas, String what, float x, float y, float alpha, float glow) {
        if (alpha <= 0) return;
        text.setStyle(Paint.Style.STROKE);
        // Wide edges under thin ones look soft
        text.setColor(fade(0x100828, 0.17f * alpha));
        for (int wide = 7; wide > 0; wide -= 3) {
            text.setStrokeWidth(wide);
            canvas.drawText(what, x, y + 2, text);
        }
        text.setColor(white(0.06f * alpha * glow));
        for (int wide = 16; wide > 0 && glow > 0; wide -= 3) {
            text.setStrokeWidth(wide);
            canvas.drawText(what, x, y, text);
        }
        text.setStyle(Paint.Style.FILL);
        text.setColor(white(alpha));
        canvas.drawText(what, x, y, text);
    }

    /** A thin glass bar that comes in from the right edge, with the date, the time and a small clock. */
    private void drawClock(Canvas canvas, float width, float alpha) {
        if (isNewMinute()) tellTime();
        text.setTextAlign(Paint.Align.RIGHT);
        text.setTextSize(32);
        drawGlass(canvas, width - 200 - text.measureText(clock), 75, width + 20, 131, alpha);
        drawText(canvas, clock, width - 150, 113.5f, alpha, 0);

        float x = width - 112, y = 103;
        pen.setColor(white(alpha));
        canvas.drawCircle(x, y, 15, pen);
        drawHand(canvas, x, y, 10, minutes);
        drawHand(canvas, x, y, 6.5f, hours);
    }

    private void drawGlass(Canvas canvas, float left, float top, float right, float bottom, float alpha) {
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(white(0.07f * alpha));
        canvas.drawRoundRect(left, top, right, bottom, 9, 9, pen);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(2.5f);
        pen.setColor(white(0.45f * alpha));
        canvas.drawRoundRect(left, top, right, bottom, 9, 9, pen);
    }

    /** Day and month in the order of this country, like 29/12, and the time. */
    private void tellTime() {
        Date date = new Date();
        String day = DateFormat.getBestDateTimePattern(Locale.getDefault(), "Md").replaceAll("[^dM]+", "/").replaceAll("^/|/$", "");
        clock = DateFormat.format(day, date) + "  " + DateFormat.getTimeFormat(getContext()).format(date);
        Calendar time = Calendar.getInstance();
        minutes = time.get(Calendar.MINUTE) / 60f;
        hours = (time.get(Calendar.HOUR) + minutes) / 12;
    }

    private void drawHand(Canvas canvas, float x, float y, float length, float turn) {
        double angle = turn * 2 * Math.PI;
        canvas.drawLine(x, y, x + length * (float) Math.sin(angle), y - length * (float) Math.cos(angle), pen);
    }

    // ---- Coming, going and telling ----

    @Override
    float startTime() {
        return START;
    }

    /** The background comes out of the dark, and a wave of light runs over it from left to right. */
    @Override
    void drawStart(Canvas canvas, float width, float left) {
        fill(fade(Color.BLACK, part(left, 0.45f, 1)));
        canvas.drawRect(0, 0, width, 1080, paint);
        float time = 1 - left, head = -0.3f + 1.9f * time;
        for (int i = 0; i < WAVE_LIGHTS; i++) {
            float across = i / (WAVE_LIGHTS - 1f), behind = head - across;
            // Bright at its head, and a long tail that gets weaker
            float bright = behind < 0 ? part(behind, -0.12f, 0) : 1 - part(behind, 0, 0.6f);
            if (bright == 0) continue;
            float y = 610 + 70 * (float) Math.sin(across * 5 + 0.6 + time) - 60 * across;
            float wide = width / WAVE_LIGHTS * 5, high = 16 + 120 * bright * (float) Math.pow(Math.sin(across * 3 + 0.2), 2);
            fill(fade(Color.WHITE, 0.3f * bright));
            drawInto(canvas, glow, across * width - wide, y - high, across * width + wide, y + high);
            fill(fade(Color.WHITE, 0.5f * bright));
            drawInto(canvas, glow, across * width - wide, y - 6, across * width + wide, y + 6);
        }
    }

    /** It gets dark while a ring of light turns in the middle. */
    @Override
    void drawGone(Canvas canvas, float width, float gone) {
        fill(fade(Color.BLACK, 1 - (1 - gone) * (1 - gone)));
        canvas.drawRect(0, 0, width, 1080, paint);
        float bright = (float) Math.sin(Math.PI * gone);
        double turn = SystemClock.uptimeMillis() / 110.0;
        for (int i = 0; i < RING_LIGHTS; i++) {
            double angle = turn + i * 2 * Math.PI / RING_LIGHTS;
            float x = width / 2 + 74 * (float) Math.cos(angle), y = 540 + 74 * (float) Math.sin(angle), size = 14 + 26f * i / RING_LIGHTS;
            fill(fade(Color.WHITE, bright * (i + 1) / RING_LIGHTS));
            drawInto(canvas, glow, x - size, y - size, x + size, y + size);
        }
    }

    /** A glass bar like the one of the clock, in the same place. */
    @Override
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        noted = seen;
        float left = width - 640 * seen;
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(0xF0202838);
        canvas.drawRoundRect(left, 48, width + 20, 170, 9, 9, pen);
        drawGlass(canvas, left, 48, width + 20, 170, 1);
        fill(fade(Color.WHITE, 0.25f));
        drawInto(canvas, glow, left - 6, 30, left + 152, 188);
        drawIcon(canvas, note.icon, left + 73, 109, 66, note.icon == R.drawable.line_trophy ? GRADES[Facts.GOLD] : Color.WHITE);
        drawNoteText(canvas, note, left + 134, 100, 460, 36, Color.WHITE, 0xFFC8D4E2);
    }

    private static Bitmap drawGlow() {
        Bitmap bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        cover(new Canvas(bitmap), 64, 64, new RadialGradient(32, 32, 32, new int[]{Color.WHITE, 0x90FFFFFF, 0x30FFFFFF, 0x0CFFFFFF, 0xFFFFFF},
                null, Shader.TileMode.CLAMP), null);
        return bitmap;
    }

    /** Makes our blue glass look like metal: only how bright it is counts. */
    private static ColorFilter metal(int colour) {
        float[] matrix = new float[20];
        for (int i = 0; i < 3; i++) {
            float strong = 1.55f * (colour >> 16 - 8 * i & 0xFF) / 255;
            matrix[i * 5] = 0.3f * strong;
            matrix[i * 5 + 1] = 0.6f * strong;
            matrix[i * 5 + 2] = 0.1f * strong;
        }
        matrix[18] = 1.2f; // and less transparent
        return new ColorMatrixColorFilter(matrix);
    }

    private static int white(float alpha) {
        return Color.argb((int) (255 * Math.max(0, Math.min(1, alpha))), 255, 255, 255);
    }
}
