package io.github.fish0969.consolelarp;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The home screen itself: loads the apps, shows the menu and starts what is chosen. */
public final class HomeActivity extends Activity {

    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private Sounds sounds;
    private Wave wave;
    private CrossMenu menu;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        sounds = new Sounds(this);
        wave = new Wave(this);
        menu = new CrossMenu(this, this::open, sounds::move);
        FrameLayout screen = new FrameLayout(this);
        screen.addView(wave);
        screen.addView(menu);
        setContentView(screen);
        menu.requestFocus();
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Every time, because an app may have been installed or removed since
        loader.execute(() -> {
            List<Apps.Column> columns = Apps.load(this);
            runOnUiThread(() -> menu.setColumns(columns));
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        menu.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        wave.onResume();
        menu.setRunning(true);
    }

    @Override
    protected void onPause() {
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
        // There is nothing behind a home screen, so Back only works while we are a normal app
        if (!isHomeScreen()) super.onBackPressed();
    }

    private boolean isHomeScreen() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo current = getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
        return current != null && getPackageName().equals(current.activityInfo.packageName);
    }

    private void open(Apps.Item item) {
        try {
            startActivity(item.intent);
            sounds.open();
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.cannot_open, Toast.LENGTH_SHORT).show();
        }
    }
}
