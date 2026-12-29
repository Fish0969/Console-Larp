package io.github.fish0969.consolelarp;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.input.InputManager;
import android.os.Bundle;
import android.util.Log;
import android.view.InputDevice;
import android.view.View;
import android.widget.FrameLayout;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The home screen itself: loads the apps, shows the menu and starts what is chosen. */
public final class HomeActivity extends Activity implements InputManager.InputDeviceListener {

    /** The styles that showStyle knows, and how many colours each has. The program on the computer has the same list. */
    private static final int[] COLOURS = {Sky.COUNT, 2, 1, 1, 1, 1, 1, 1, 1, 1, 1, 2, 1, 1, 2, 1, 4};
    /** The one with the row of big tiles, a wide ribbon of light flows behind it. */
    private static final int ROW = 7;
    /** The one with the shelves, green or white folds move behind it. */
    private static final int SHELF = 11;
    /** The one with the glass ball, which is a body in space behind the menu. */
    private static final int ORB = 9;
    /** The one with the big square and the blocks below it. Its own background is only there without a wallpaper. */
    private static final int BLOCKS = 16;

    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private Sounds sounds;
    private FrameLayout screen;
    private Wave wave;
    private Backdrop backdrop;
    private Menu menu;
    private List<Apps.Column> columns;
    private Facts facts;
    private int style, colour;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        sounds = new Sounds(this);
        wave = new Wave(this);
        backdrop = new Backdrop(this, loader, (wish, news) -> {
            tellComputer("wallpaper-seen", wish.line + " " + news);
            if (news.equals("failed")) showWave(true);
        });
        screen = new FrameLayout(this);
        screen.addView(wave);
        screen.addView(backdrop);
        setContentView(screen);
        // Only a new start may bring a style. When Android restores us, the same old intent comes again
        if (state != null || !takeStyle(getIntent())) setStyle(getPreferences(MODE_PRIVATE).getInt("style", 0), -1);
        showStyle();
    }

    /** The program on the computer starts us again with a number when a style is chosen there. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        int before = style * 100 + colour;
        if (takeStyle(intent) && style * 100 + colour != before) showStyle();
        else showBehind(); // Maybe there is another wallpaper
    }

    /** @return false when there is no style in it that we know */
    private boolean takeStyle(Intent intent) {
        int number = intent.getIntExtra("style", -1);
        if (number < 0 || number >= COLOURS.length) return false;
        setStyle(number, intent.getIntExtra("colour", -1));
        return true;
    }

    /**
     * Also writes both numbers into a file, there the computer can read what is on the TV.
     *
     * @param wanted the colour, or -1 for the last one this style had
     */
    private void setStyle(int number, int wanted) {
        SharedPreferences saved = getPreferences(MODE_PRIVATE);
        style = number < COLOURS.length ? number : 0;
        if (wanted < 0) wanted = saved.getInt("colour" + style, 0);
        colour = wanted < COLOURS[style] ? wanted : 0;
        saved.edit().putInt("style", style).putInt("colour" + style, colour).apply();
        sounds.setStyle(style);
        Tv.tried(this, style);
        tellComputer("style", style + " " + colour);
    }

    /** Writes a line into a file that the computer can read. */
    private void tellComputer(String name, String line) {
        loader.execute(() -> {
            File folder = getExternalFilesDir(null);
            if (folder == null) return;
            try (FileWriter file = new FileWriter(new File(folder, name))) {
                file.write(line + "\n");
            } catch (IOException e) {
                Log.w("ConsoleLarp", "The computer cannot see the " + name, e);
            }
        });
    }

    /** What is behind the menu: the wallpaper of the user, something from the graphics chip, or nothing. */
    private void showBehind() {
        // Only these four are open enough for a wallpaper, in the others the background is a part of the menu
        boolean open = style == 0 || style == ROW || style == SHELF || style == BLOCKS;
        showWave(!backdrop.show(open ? Backdrop.Wish.read(getExternalFilesDir(null)) : null, style == SHELF && colour == 1));
    }

    /** Only four styles have something from the graphics chip behind them. Hidden, it does no work. */
    private void showWave(boolean show) {
        menu.alone = show;
        menu.invalidate();
        wave.setLook(style == ROW ? Sky.ON_BANDS : style == ORB ? Sky.ON_ORB : style == SHELF ? Sky.ON_FOLDS : Sky.ON_SILK, style == 0 || style == SHELF ? colour : 0);
        wave.setVisibility(show && (style == 0 || style == ROW || style == ORB || style == SHELF) ? View.VISIBLE : View.GONE);
    }

    /** Puts the menu of the chosen style on the screen, with the same thing chosen as before. */
    private void showStyle() {
        String stayOn = null;
        if (menu != null) {
            // An own page of a style, as its library, is somewhere else in the next one: then that starts at its beginning
            stayOn = menu.chosenId();
            if (stayOn != null && stayOn.startsWith("own:")) stayOn = null;
            screen.removeView(menu);
        }
        switch (style) {
            case 1: menu = new TileMenu(this, this::open, sounds::move, colour); break;
            case 2: menu = new PageMenu(this, this::open, sounds::move); break;
            case 3: menu = new ChannelMenu(this, this::open, sounds::move); break;
            case 4: menu = new BladeMenu(this, this::open, sounds::move); break;
            case 5: menu = new BubbleMenu(this, this::open, sounds::move); break;
            case 6: menu = new CubeMenu(this, this::open, sounds::move); break;
            case ROW: menu = new RowMenu(this, this::open, sounds::move); break;
            case 8: menu = new CoverMenu(this, this::open, sounds::move); break;
            case ORB: menu = new OrbMenu(this, this::open, sounds::move); break;
            case 10: menu = new GridMenu(this, this::open, sounds::move); break;
            case SHELF: menu = new ShelfMenu(this, this::open, sounds::move, colour); break;
            case 12: menu = new PosterMenu(this, this::open, sounds::move); break;
            case 13: menu = new GlassMenu(this, this::open, sounds::move); break;
            case 14: menu = new FlatMenu(this, this::open, sounds::move, colour); break;
            case 15: menu = new WaterMenu(this, this::open, sounds::move); break;
            case BLOCKS: menu = new BlockMenu(this, this::open, sounds::move, colour); break;
            default: menu = new CrossMenu(this, this::open, sounds::move, colour);
        }
        showBehind();
        screen.addView(menu);
        menu.requestFocus();
        // Its size already now, because it decides which apps are seen
        menu.layout(0, 0, screen.getWidth(), screen.getHeight());
        if (columns != null) menu.load(columns, facts, stayOn);
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Every time, because an app may have been installed or removed since
        loader.execute(() -> {
            List<Apps.Column> loaded = Apps.load(this);
            Facts measured = Tv.load(this, loaded);
            runOnUiThread(() -> {
                columns = loaded;
                facts = measured;
                menu.load(loaded, measured, menu.chosenId());
                for (Facts.Trophy trophy : measured.fresh) {
                    menu.tell(R.drawable.line_trophy, getString(R.string.trophy_earned), trophy.name);
                }
                if (!measured.fresh.isEmpty()) sounds.trophy();
            });
        });
    }

    @Override
    public void onInputDeviceAdded(int id) {
        InputDevice device = InputDevice.getDevice(id);
        if (Tv.isRemote(device)) menu.tell(R.drawable.line_remote, device.getName(), getString(R.string.connected));
    }

    @Override
    public void onInputDeviceRemoved(int id) {
    }

    @Override
    public void onInputDeviceChanged(int id) {
    }

    @Override
    protected void onResume() {
        super.onResume();
        screen.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        wave.onResume();
        menu.setRunning(true);
        getSystemService(InputManager.class).registerInputDeviceListener(this, null);
    }

    @Override
    protected void onPause() {
        getSystemService(InputManager.class).unregisterInputDeviceListener(this);
        menu.setRunning(false);
        wave.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        loader.shutdown();
        sounds.release();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // There is nothing behind a home screen, so Back only closes us while we are a normal app
        if (menu.goBack()) sounds.back();
        else if (!isHomeScreen()) super.onBackPressed();
    }

    private boolean isHomeScreen() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo current = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return current != null && getPackageName().equals(current.activityInfo.packageName);
    }

    private void open(Apps.Item item) {
        if (item.id.equals(Apps.STYLE)) {
            sounds.open();
            setStyle((style + 1) % COLOURS.length, -1);
            showStyle();
            menu.setRunning(true);
            return;
        }
        sounds.open();
        // The pages of Android often lie over the menu, so it stays there
        if (item.about != null) start(item);
        else menu.leave(() -> start(item));
    }

    private void start(Apps.Item item) {
        try {
            startActivity(item.intent);
            if (item.about != null) return;
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            Tv.opened(this, item.id);
        } catch (ActivityNotFoundException | SecurityException e) {
            menu.stay();
            menu.tell(R.drawable.line_about, item.name, getString(R.string.cannot_open));
        }
    }
}
