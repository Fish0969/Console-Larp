package io.github.fish0969.consolelarp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * What all styles share: choosing with the remote control or by touch, and moving softly.
 * A style puts everything into lines, which it can draw as columns or as rows.
 */
abstract class Menu extends View {

    private final Consumer<Apps.Item> open;
    private final Runnable moved;

    /** What can be told about this TV. Comes together with the apps, and is empty before. */
    Facts facts = new Facts();

    List<List<Apps.Item>> lines = Collections.emptyList();
    // What is chosen, and where the drawing is on its way there
    int line;
    int[] place = {};
    float linePosition;
    float[] placePosition = {};

    private boolean running;
    private long lastFrame, minute;
    /** How many seconds ago the last picture was drawn, and whether the menu has stood still since then. */
    float passed;
    private boolean rested;
    private final Runnable again = this::invalidate;
    private String clock = "";
    /** The line that the screen reader named last. */
    int said;

    /** How many milliseconds OK has to be held for the options of an app, and whether it is held now. */
    private static final int HOLD = 400;
    private boolean held;
    /** After how many milliseconds a style that glows is drawn again, and one that stands still. */
    static final int GLOW = 33, STILL = 1000;
    final Options options = new Options(this);

    /** How long the short start of a style takes, and leaving for an app and coming back, in seconds. */
    private static final float LEAVE = 0.28f, RETURN = 0.35f;
    /** False while the wallpaper of the user is behind the menu, then a style must not cover it. */
    boolean alone = true;
    /** 1 when an app has taken the place of the menu, 0 when only the menu is there, in between on the way. */
    float gone;
    private Runnable then;
    private boolean leaving;
    /** From 0 to 1 while the menu starts for the first time. */
    float started;
    private float waited;

    /** What is told in a corner for some seconds, one after the other. */
    private static final float NOTE_TIME = 5, NOTE_MOVE = 0.35f;
    private final List<Note> notes = new ArrayList<>();
    private float noteAge;

    static final class Note {
        /** An icon that was loaded with loadIcon. */
        final int icon;
        final String title, line;

        Note(int icon, String title, String line) {
            this.icon = icon;
            this.title = title;
            this.line = line;
        }
    }

    final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final RectF box = new RectF();
    /** The same for all styles, so that a new style does not have to read them again. About 2 MB when all are there. */
    private static final Map<Integer, Bitmap> icons = new ConcurrentHashMap<>(); // a new style is made while the one before is still drawn
    /** The colours of every picture that is still used, for each shape of a tile. The menus ask for them again whenever somebody comes back. */
    private static final Map<Bitmap, Map<Float, Bitmap>> colours = Collections.synchronizedMap(new WeakHashMap<>());
    private static Bitmap face, roundFace;

    /** @param moved runs when something else is chosen with the remote control */
    Menu(Context context, Consumer<Apps.Item> open, Runnable moved) {
        super(context);
        this.open = open;
        this.moved = moved;
        setFocusable(true);
        setFocusableInTouchMode(true);
        // Letters that are not in this font come from the font of the device
        text.setTypeface(Typeface.createFromAsset(context.getAssets(), "menu.ttf"));
    }

    final void load(List<Apps.Column> columns, Facts facts, String stayOn) {
        this.facts = facts;
        options.close();
        setColumns(columns, stayOn);
        invalidate();
    }

    /** @param stayOn the id of what is chosen at the start, or null */
    abstract void setColumns(List<Apps.Column> columns, String stayOn);

    /** Goes one step to the right or down, or back when it is negative. */
    abstract void go(int x, int y);

    /** Draws everything on a screen that is 1080 high. */
    abstract void drawMenu(Canvas canvas, float width, long now);

    /** @param start the line that is chosen when stayOn is not there */
    final void setLines(List<List<Apps.Item>> loaded, int start, String stayOn) {
        lines = loaded;
        place = new int[loaded.size()];
        placePosition = new float[loaded.size()];
        int before = line;
        boolean found = false;
        line = loaded.get(start).isEmpty() ? loaded.size() - 1 : start;
        for (int i = 0; i < loaded.size(); i++) {
            for (int j = 0; j < loaded.get(i).size(); j++) {
                if (!loaded.get(i).get(j).id.equals(stayOn)) continue;
                // An app can be in two lines. It stays in the one where it was, if not the first one wins
                if (found && (line == before || i != before)) continue;
                found = true;
                line = i;
                place[i] = j;
                placePosition[i] = j;
            }
        }
        linePosition = line;
        said = line;
        invalidate();
    }

    final void setRunning(boolean running) {
        this.running = running;
        if (running) leaving = false;
        held = false;
        lastFrame = SystemClock.uptimeMillis();
        minute = 0;
        invalidate();
    }

    final String chosenId() {
        return lines.isEmpty() ? null : chosen().id;
    }

    final Apps.Item chosen() {
        return lines.get(line).get(place[line]);
    }

    // ---- Coming, going and telling ----

    /** Makes place for an app, and then starts it. */
    final void leave(Runnable then) {
        this.then = then;
        leaving = true;
        invalidate();
    }

    /** The app could not be started. */
    final void stay() {
        leaving = false;
        invalidate();
    }

    /** Shows something in a corner for some seconds, like a trophy that was earned. */
    final void tell(int icon, String title, String line) {
        loadIcon(icon);
        if (notes.isEmpty()) noteAge = 0;
        notes.add(new Note(icon, title, line));
        announceForAccessibility(title + ", " + line);
        invalidate();
    }

    /** How many seconds the start of this style takes. It never holds up the buttons. */
    float startTime() {
        return 0.5f;
    }

    /** Lies over the menu while it starts. @param left from 1 at the beginning to 0 */
    void drawStart(Canvas canvas, float width, float left) {
        fill(fade(Color.BLACK, left));
        canvas.drawRect(0, 0, width, 1080, paint);
    }

    /** Lies over the menu while an app opens. @param gone from 0 to 1, where nothing of the menu may be seen */
    void drawGone(Canvas canvas, float width, float gone) {
        fill(fade(Color.BLACK, gone));
        canvas.drawRect(0, 0, width, 1080, paint);
    }

    /** @param seen from 0 to 1 while it comes, and back while it goes */
    void drawNote(Canvas canvas, float width, Note note, float seen) {
        float left = width - 720 * seen, top = 60;
        fill(0xF0202226);
        canvas.drawRoundRect(left, top, left + 660, top + 130, 16, 16, paint);
        drawIcon(canvas, note.icon, left + 70, top + 65, 64, Color.WHITE);
        drawNoteText(canvas, note, left + 130, top + 56, 500, 34, Color.WHITE, 0xFFC0C4CC);
    }

    /** The two lines of a note, from the left. y is the lower edge of the first one. */
    final void drawNoteText(Canvas canvas, Note note, float x, float y, float wide, float size, int first, int second) {
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(size);
        text.setColor(first);
        canvas.drawText(shorten(note.title, wide), x, y, text);
        text.setTextSize(size * 0.85f);
        text.setColor(second);
        canvas.drawText(shorten(note.line, wide), x, y + size * 1.25f, text);
    }

    /** @return whether something of this still moves */
    private boolean comeAndGo(float seconds) {
        // The start waits for the apps, but not for long: a slow TV must not stay black
        waited += seconds;
        if (!lines.isEmpty() || waited > 1) started = Math.min(1, started + seconds / startTime());
        gone = leaving ? Math.min(1, gone + seconds / LEAVE) : Math.max(0, gone - seconds / RETURN);
        if (leaving && gone == 1 && then != null) {
            post(then);
            then = null;
        }
        if (!notes.isEmpty()) {
            noteAge += seconds;
            if (noteAge > NOTE_TIME) {
                notes.remove(0);
                noteAge = 0;
            }
        }
        return started < 1 || gone > 0 && gone < 1 || !notes.isEmpty() && (noteAge < NOTE_MOVE || noteAge > NOTE_TIME - NOTE_MOVE);
    }

    /** When something was, in short words. */
    final String ago(long when) {
        if (when == 0) return getContext().getString(R.string.never);
        TimeZone zone = TimeZone.getDefault();
        long now = System.currentTimeMillis(), day = 24 * 60 * 60 * 1000L;
        long days = (now + zone.getOffset(now)) / day - (when + zone.getOffset(when)) / day;
        return days <= 0 ? getContext().getString(R.string.today) : days == 1 ? getContext().getString(R.string.yesterday)
                : getContext().getString(R.string.days_ago, days);
    }

    // ---- Remote control and touch ----

    /** Whether somebody has done something since the menu was opened. Until then it stays at its first place. */
    boolean touched;

    /** Back to where this style starts, as if it had just been opened. Load it again after this. */
    final void goHome() {
        touched = false;
        for (int i = 0; i < 9 && goBack(); i++);
        lines = Collections.emptyList(); // some styles keep the places of all lines
        line = 0;
    }

    @Override
    public boolean onKeyDown(int key, KeyEvent event) {
        if (leaving && key != KeyEvent.KEYCODE_BACK) return true;
        started = 1; // Nobody has to wait for the start
        touched = true;
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_LEFT: step(-1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: step(1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_UP: step(0, -1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: step(0, 1); return true;
            case KeyEvent.KEYCODE_MENU:
                if (event.getRepeatCount() == 0 && !options.back() && canArrange()) options.show();
                return true;
            default:
                if (!isOk(key)) return super.onKeyDown(key, event);
                // A held button repeats, but the app should start only once
                if (event.getRepeatCount() == 0) {
                    // Only where holding does something it has to wait until the button is let go
                    held = !options.isOpen() && canArrange();
                    if (!held) pressOk();
                } else if (held && event.getEventTime() - event.getDownTime() >= HOLD) {
                    held = false;
                    options.show();
                }
                return true;
        }
    }

    @Override
    public boolean onKeyUp(int key, KeyEvent event) {
        if (!isOk(key)) return super.onKeyUp(key, event);
        if (held) pressOk();
        held = false;
        return true;
    }

    private static boolean isOk(int key) {
        return key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER
                || key == KeyEvent.KEYCODE_BUTTON_A;
    }

    private void step(int x, int y) {
        held = false;
        if (!options.go(x, y)) go(x, y);
        invalidate();
    }

    private void pressOk() {
        if (!options.press()) press();
        invalidate();
    }

    /** Back closes the options first. False when there is nothing to go back to. */
    final boolean goBack() {
        held = false;
        invalidate();
        return options.back() || back();
    }

    // ---- The order of the apps ----

    /** Whether holding OK opens the options here. Only a style that draws them says yes, and only for an app. */
    boolean canArrange() {
        return false;
    }

    /** Whether the chosen app is in a row where left and right can move it. */
    boolean canCarry() {
        return false;
    }

    /** Moves the chosen app one place to the left or to the right in its row. */
    final void carry(int step) {
        List<Apps.Item> row = lines.get(line);
        int to = place[line] + step;
        if (to < 0 || to >= row.size() || !isApp(row.get(to))) return;
        Apps.Item item = chosen(), other = row.get(to);
        ownOrder();
        facts.put(item.id, other.id, step > 0);
        Tv.saveOrder(getContext(), facts);
        arranged(item.id);
        options.carried = step;
        changed();
    }

    /** Does what was chosen in the options. */
    final void arrange(int what) {
        String id = chosen().id;
        if (what == Options.MOVE) {
            options.carrying = true;
            ownOrder();
        } else if (what == Options.FIRST) {
            ownOrder();
            facts.put(id, null, false);
        } else {
            if (what == Options.OWN) ownOrder();
            facts.order = what - Options.LAST_OPENED;
        }
        Tv.saveOrder(getContext(), facts);
        arranged(id);
        changed();
    }

    /** The own order begins as the one that is seen now. An older one is kept, and new apps come to its end. */
    private void ownOrder() {
        for (Apps.Item app : sortedApps()) if (!facts.own.contains(app.id)) facts.own.add(app.id);
        facts.order = Facts.OWN;
    }

    /** All apps in the order that is seen now. */
    List<Apps.Item> sortedApps() {
        return Collections.emptyList();
    }

    /** The order is another one now. @param stayOn the app that has to stay chosen */
    void arranged(String stayOn) {
    }

    /** Settings pages and the things of a style itself are no apps. */
    static boolean isApp(Apps.Item item) {
        return item.about == null && !item.id.startsWith("own:");
    }

    final void move(int lineStep, int placeStep) {
        if (lines.isEmpty()) return;
        int newLine = line + lineStep;
        while (newLine >= 0 && newLine < lines.size() && lines.get(newLine).isEmpty()) newLine += lineStep;
        if (newLine < 0 || newLine >= lines.size()) newLine = line;
        int last = lines.get(newLine).size() - 1;
        int newPlace = Math.max(0, Math.min(last, place[newLine] + placeStep));
        if (newLine == line && newPlace == place[line]) return;
        line = newLine;
        place[line] = newPlace;
        changed();
    }

    /** Has to run when something else is chosen. */
    final void changed() {
        changed(spoken());
    }

    final void changed(String words) {
        if (touched) moved.run(); // no sound when the menu goes home by itself
        announceForAccessibility(words); // Everything is only drawn, so the screen reader has to be told
        invalidate();
    }

    /** What the screen reader says. The name of the line only when it is another one than before. */
    String spoken() {
        String name = line == said ? null : lineName();
        said = line;
        return name == null ? chosen().name : name + ", " + chosen().name;
    }

    /** The name that is shown for the chosen line, or null if this style shows none. */
    String lineName() {
        return null;
    }

    /** The OK button. In a style with two steps it can open a list first. */
    void press() {
        if (!lines.isEmpty()) open(chosen());
    }

    /** Opens an app or a settings page that is not the chosen one, like the page behind a card. */
    final void open(Apps.Item item) {
        open.accept(item);
    }

    /** The Back button. False when the menu has nothing to go back to. */
    boolean back() {
        return false;
    }

    private float touchX, touchY;
    private boolean swiped;

    /** For phones: swipe to move, tap to open what is chosen. */
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX() - touchX, y = event.getY() - touchY;
        float step = getHeight() / 8f;
        touched = true;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchX = event.getX();
                touchY = event.getY();
                swiped = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (Math.max(Math.abs(x), Math.abs(y)) < step) break;
                if (Math.abs(x) > Math.abs(y)) step(x < 0 ? 1 : -1, 0);
                else step(0, y < 0 ? 1 : -1);
                touchX = event.getX();
                touchY = event.getY();
                swiped = true;
                break;
            case MotionEvent.ACTION_UP:
                if (swiped) break;
                if (event.getEventTime() - event.getDownTime() >= HOLD && !options.isOpen() && canArrange()) options.show();
                else performClick();
                break;
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        started = 1;
        if (!leaving) pressOk();
        return true;
    }

    // ---- Drawing ----

    @Override
    protected final void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        passed = (now - lastFrame) / 1000f;
        // After a rest the movement has only just begun
        float seconds = Math.min(rested ? 0.017f : 0.1f, passed);
        lastFrame = now;
        boolean moving = animate(seconds) | comeAndGo(seconds) | options.animate(seconds);

        float scale = getHeight() / 1080f;
        canvas.scale(scale, scale);
        float width = width();
        drawMenu(canvas, width, now);
        if (!notes.isEmpty()) {
            float seen = Math.min(1, Math.min(noteAge, NOTE_TIME - noteAge) / NOTE_MOVE);
            drawNote(canvas, width, notes.get(0), 1 - (1 - seen) * (1 - seen));
        }
        if (started < 1) drawStart(canvas, width, 1 - started);
        if (gone > 0) drawGone(canvas, width, gone);

        removeCallbacks(again);
        if (!running) return;
        // What only glows does not need every frame, which saves work for weak TVs
        long rest = moving ? 0 : notes.isEmpty() ? rest(now) : GLOW;
        rested = rest > GLOW;
        if (moving) postInvalidateOnAnimation();
        else postDelayed(again, rest);
    }

    /**
     * For how many milliseconds the picture stays as it is when nothing moves. In a style that glows it never does.
     * The others are drawn once a second, that is enough for their clock.
     */
    long rest(long now) {
        return GLOW;
    }

    /** How wide the screen is when it is 1080 high. */
    final float width() {
        return getWidth() * 1080f / getHeight();
    }

    /** Moves everything a bit closer to what is chosen. Says whether something still moves. */
    boolean animate(float seconds) {
        linePosition = Motion.approach(linePosition, line, seconds);
        boolean moving = linePosition != line;
        for (int i = 0; i < place.length; i++) {
            placePosition[i] = Motion.approach(placePosition[i], place[i], seconds);
            moving |= placePosition[i] != place[i];
        }
        return moving;
    }

    /** True once a minute, when the clock has to change, and after coming back. */
    final boolean isNewMinute() {
        long now = System.currentTimeMillis() / 60000;
        if (now == minute) return false;
        minute = now;
        return true;
    }

    /** The time, written the way this TV does it. */
    final String clock() {
        if (isNewMinute()) clock = DateFormat.getTimeFormat(getContext()).format(new Date());
        return clock;
    }

    /** How something in the settings is now, or null when only its page knows it. */
    final String valueOf(String page) {
        switch (page) {
            case Settings.ACTION_DATE_SETTINGS:
                return DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "yMd"), new Date()) + "  " + clock();
            case Settings.ACTION_LOCALE_SETTINGS: return Locale.getDefault().getDisplayLanguage(Locale.ENGLISH);
            case Settings.ACTION_DISPLAY_SETTINGS: return shapeOf(getWidth(), getHeight());
            case Settings.ACTION_WIFI_SETTINGS:
                return getContext().getString(!facts.online ? R.string.offline : facts.cable ? R.string.cable : R.string.wifi_short);
            case Settings.ACTION_INTERNAL_STORAGE_SETTINGS:
                return facts.space == 0 ? null : getContext().getString(R.string.free, Facts.size(facts.free));
            case Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS:
                int many = facts.apps.size();
                return many == 1 ? getContext().getString(R.string.item_one) : getContext().getString(R.string.items, many);
            case Settings.ACTION_DEVICE_INFO_SETTINGS:
                return Build.VERSION.RELEASE == null ? null : getContext().getString(R.string.version) + " " + Build.VERSION.RELEASE;
            default: return null;
        }
    }

    /** The shape of the screen, like 16:9 or 4:3. */
    private static String shapeOf(int width, int height) {
        int wide = Math.round(9f * width / Math.max(1, height));
        return wide % 3 == 0 ? wide / 3 + ":3" : wide + ":9";
    }

    /** While an app is moved to another place in its row: how many places the others still are away from theirs. */
    final float shift(int row, int index) {
        if (row != line || options.carried == 0 || index == place[row]) return 0;
        // The one that it changed places with goes under it to the other side
        return options.carried * (index == place[row] - (options.carried < 0 ? -1 : 1) ? 2 : 1);
    }

    /** 1 for what is chosen, 0 for its neighbours, in between while moving. */
    static float close(int index, float position) {
        return Math.max(0, 1 - Math.abs(index - position));
    }

    static float mix(float from, float to, float amount) {
        return from + (to - from) * amount;
    }

    /** Only the shape, the colour comes when it is drawn. */
    final void loadIcon(int icon) {
        if (icons.containsKey(icon)) return;
        Bitmap picture = BitmapFactory.decodeResource(getResources(), icon);
        // The wide ones are settings pages, here without their small wrench
        if (picture.getWidth() > picture.getHeight()) picture = Bitmap.createBitmap(picture, 119, 52, 180, 180);
        Bitmap shape = picture.extractAlpha();
        shape.setHasMipMap(true);
        icons.put(icon, shape);
    }

    /** The settings pages and the store as flat icons, by the id from Apps. */
    final Map<String, Integer> loadPageIcons() {
        Map<String, Integer> pages = new HashMap<>();
        for (Object[] page : Apps.PAGES) pages.put((String) page[4], (Integer) page[1]);
        pages.put(Apps.STORE, R.drawable.line_store);
        for (int icon : pages.values()) loadIcon(icon);
        return pages;
    }

    /** The name of the column where an app is from, for a line under its name. */
    static String kindOf(List<Apps.Column> columns, Apps.Item item) {
        for (Apps.Column column : columns) {
            if (column.items.contains(item)) return column.name;
        }
        return "";
    }

    /** Cuts a name to the width, with the font and the size that text has now. */
    final String shorten(String name, float wide) {
        return TextUtils.ellipsize(name, text, wide, TextUtils.TruncateAt.END).toString();
    }

    /** Cuts a sentence into lines, with the font and the size that text has now. The last one can end with dots. */
    final String[] wrap(String words, float wide, int most) {
        List<String> lines = new ArrayList<>();
        while (lines.size() < most - 1 && text.measureText(words) > wide) {
            int end = words.lastIndexOf(' ');
            while (end > 0 && text.measureText(words.substring(0, end)) > wide) end = words.lastIndexOf(' ', end - 1);
            if (end <= 0) break;
            lines.add(words.substring(0, end));
            words = words.substring(end + 1);
        }
        lines.add(shorten(words, wide));
        return lines.toArray(new String[0]);
    }

    final void drawInto(Canvas canvas, Bitmap picture,float left, float top, float right, float bottom) {
        box.set(left, top, right, bottom);
        canvas.drawBitmap(picture, null, box, paint);
    }

    /**
     * Fills a tile: a wide picture reaches from edge to edge, an icon is alone in the middle.
     *
     * @param back   its softColours for the shape of this tile
     * @param size   how big an icon is, compared to the height of the tile
     * @param middle how far down the middle of an icon is, from 0 to 1
     */
    final void drawPicture(Canvas canvas, Bitmap picture, Bitmap back, float left, float top, float right, float bottom,
                           float size, float middle) {
        float wide = right - left, high = bottom - top;
        boolean banner = isBanner(picture);
        float pictureWide = banner ? wide : high * size;
        float pictureHigh = pictureWide * picture.getHeight() / picture.getWidth();
        float x = (left + right) / 2, y = top + high * (banner ? 0.5f : middle) - pictureHigh / 2;
        fill(Color.WHITE);
        // A bit smaller, or else a light line is seen around it while it moves
        canvas.drawRect(left + 1, top + 1, right - 1, bottom - 1, paint);
        if (!banner) drawInto(canvas, back, left, top, right, bottom);
        drawInto(canvas, picture, x - pictureWide / 2, y, x + pictureWide / 2, y + pictureHigh);
        if (banner) drawInto(canvas, back, left, top, right, bottom);
    }

    /** What is on the buttons of a remote control: OK, or the arrow of Back. x and y are the middle. */
    final void drawKey(Canvas canvas, boolean back, float x, float y, float size, int colour) {
        if (back) {
            float half = size * 0.52f, head = size * 0.4f;
            stroke(colour, size * 0.15f);
            canvas.drawLine(x - half, y, x + half, y, paint);
            canvas.drawLine(x - half, y, x - half + head, y - head, paint);
            canvas.drawLine(x - half, y, x - half + head, y + head, paint);
            return;
        }
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(size);
        text.setColor(colour);
        canvas.drawText(getContext().getString(R.string.ok), x, y + size * 0.36f, text);
    }

    /** The picture of the user that the program on the computer sent, or null. Every style has a blank one for that case. */
    static void setFace(Bitmap picture) {
        face = roundFace = picture;
        if (picture == null) return;
        float half = picture.getWidth() / 2f;
        roundFace = Bitmap.createBitmap(picture.getWidth(), picture.getWidth(), Bitmap.Config.ARGB_8888);
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);
        cut.setShader(new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        new Canvas(roundFace).drawCircle(half, half, half, cut);
    }

    /** The own name of the user, or "Player 1". */
    final String player() {
        return facts.player == null ? getContext().getString(R.string.player) : facts.player;
    }

    /** The own picture of the user, x and y are the middle. @return false when there is none */
    final boolean drawFace(Canvas canvas, float x, float y, float size, boolean round, float seen) {
        if (face == null) return false;
        fill(fade(Color.WHITE, seen));
        drawInto(canvas, round ? roundFace : face, x - size / 2, y - size / 2, x + size / 2, y + size / 2);
        return true;
    }

    /** x and y are the middle. */
    final void drawIcon(Canvas canvas, int icon, float x, float y, float size, int colour) {
        fill(colour);
        box.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2);
        canvas.drawBitmap(icons.get(icon), null, box, paint);
    }

    /**
     * The upper and the lower edge of a picture, so small that only soft colours are left.
     * They fill the tile above and below a wide picture, and all around an icon.
     */
    static Bitmap coloursOf(Bitmap picture) {
        return colours.computeIfAbsent(picture, one -> new ConcurrentHashMap<>()).computeIfAbsent(0f, shape -> drawColours(picture));
    }

    private static Bitmap drawColours(Bitmap picture) {
        int width = picture.getWidth(), height = picture.getHeight(), strip = height / 12;
        // The corners of icons are often empty, so look further inside
        int inside = width > height ? 0 : height / 6;
        Bitmap small = Bitmap.createBitmap(192, 64, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(small);
        canvas.drawColor(Color.WHITE);
        RectF half = new RectF();
        for (int i = 0; i < 2; i++) {
            half.set(0, i * 32, 192, i * 32 + 32);
            int top = i == 0 ? inside : height - inside - strip;
            canvas.drawBitmap(Bitmap.createBitmap(picture, inside, top, width - 2 * inside, strip), null, half, null);
        }
        for (int i = 0; i < 5; i++) {
            small = Bitmap.createScaledBitmap(small, small.getWidth() / 2, small.getHeight() / 2, true);
        }
        return small;
    }

    static boolean isBanner(Bitmap picture) {
        return picture.getWidth() * 3 >= picture.getHeight() * 4;
    }

    /**
     * A wide picture is not as high as its tile. The colours of its edges fill the rest, and lie a bit over the picture,
     * so that nobody sees where it ends.
     *
     * @param shape how many times wider than high the tile is
     */
    static Bitmap softColours(Bitmap picture, float shape) {
        Bitmap small = coloursOf(picture);
        return isBanner(picture) ? colours.get(picture).computeIfAbsent(shape, one -> drawSoft(picture, small, shape)) : small;
    }

    private static Bitmap drawSoft(Bitmap picture, Bitmap colours, float shape) {
        Bitmap bitmap = Bitmap.createBitmap(32, 64, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        RectF half = new RectF();
        for (int i = 0; i < 2; i++) {
            Bitmap edge = Bitmap.createBitmap(colours, 0, i * (colours.getHeight() - 1), colours.getWidth(), 1);
            half.set(0, i * 32, 32, i * 32 + 32);
            canvas.drawBitmap(Bitmap.createScaledBitmap(edge, 32, 1, true), null, half, null);
        }
        float high = shape * picture.getHeight() / picture.getWidth(), end = (1 - high) / 2 + 0.02f, soft = end + high * 0.12f;
        cover(canvas, 32, 64, new LinearGradient(0, 0, 0, 64, new int[]{Color.BLACK, Color.BLACK, 0, 0, Color.BLACK, Color.BLACK},
                new float[]{0, end, soft, 1 - soft, 1 - end, 1}, Shader.TileMode.CLAMP), PorterDuff.Mode.DST_IN);
        return bitmap;
    }

    static void cover(Canvas canvas, int width, int height, Shader colours, PorterDuff.Mode mode) {
        Paint paint = new Paint();
        paint.setShader(colours);
        if (mode != null) paint.setXfermode(new PorterDuffXfermode(mode));
        canvas.drawRect(0, 0, width, height, paint);
    }

    final void fill(int colour) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colour);
    }

    final void stroke(int colour, float thick) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(thick);
        paint.setColor(colour);
    }

    static int fade(int colour, float alpha) {
        return colour & 0xFFFFFF | (int) (255 * alpha) << 24;
    }

    static int blend(int from, int to, float amount) {
        return Color.rgb((int) mix(Color.red(from), Color.red(to), amount), (int) mix(Color.green(from), Color.green(to), amount),
                (int) mix(Color.blue(from), Color.blue(to), amount));
    }
}
