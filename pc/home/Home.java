package own.name;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A home screen of your own. The whole screen is painted in Screen.onDraw, so it can look like anything, and
 * Screen.onKeyDown decides what the buttons of the remote control do. Nothing of this has to stay.
 */
public final class Home extends Activity {

    private Screen screen;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        screen = new Screen(this);
        setContentView(screen);
    }

    /** Also runs when somebody comes back from an app, so a new app is there at once. */
    @Override
    protected void onResume() {
        super.onResume();
        // Slow because of the pictures, and the screen must not wait for it
        new Thread(() -> {
            List<App> apps = App.all(this);
            runOnUiThread(() -> screen.show(apps));
        }).start();
    }

    /** There is nothing behind a home screen. */
    @Override
    public void onBackPressed() {
    }

    /** An app that is on the TV. */
    static final class App {
        final String id, name;
        final Bitmap picture;
        final Intent start;

        App(ResolveInfo info, PackageManager tv) {
            id = info.activityInfo.packageName;
            name = info.loadLabel(tv).toString();
            start = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setClassName(id, info.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            // TV apps have a wide picture, the others only a square one
            Drawable wide = info.activityInfo.loadBanner(tv), drawn = wide != null ? wide : info.loadIcon(tv);
            picture = Bitmap.createBitmap(wide != null ? 480 : 270, 270, Bitmap.Config.ARGB_8888);
            drawn.setBounds(0, 0, picture.getWidth(), picture.getHeight());
            drawn.draw(new Canvas(picture));
        }

        static List<App> all(Context context) {
            PackageManager tv = context.getPackageManager();
            List<App> apps = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            seen.add(context.getPackageName());
            for (String kind : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
                for (ResolveInfo info : tv.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(kind), 0)) {
                    if (seen.add(info.activityInfo.packageName)) apps.add(new App(info, tv));
                }
            }
            apps.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
            return apps;
        }
    }

    /** Everything that is seen. All sizes are for a screen of 1920 x 1080, it fits itself to the real one. */
    static final class Screen extends View {
        private static final float WIDE = 384, HIGH = 216, GAP = 36, LEFT = 120, TOP = 640;

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Typeface thin = Typeface.create("sans-serif-light", Typeface.NORMAL);
        /** res/drawable-nodpi/background.png or .jpg, when there is one. */
        private final Bitmap background;
        private final Runnable again = this::invalidate;
        private List<App> apps = new ArrayList<>();
        private int chosen;
        /** Runs softly after "chosen". */
        private float seen;

        Screen(Context context) {
            super(context);
            int picture = getResources().getIdentifier("background", "drawable", context.getPackageName());
            background = picture == 0 ? null : BitmapFactory.decodeResource(getResources(), picture);
            setFocusable(true);
            setFocusableInTouchMode(true);
            requestFocus();
        }

        void show(List<App> found) {
            apps = found;
            chosen = Math.max(0, Math.min(chosen, apps.size() - 1));
            invalidate();
        }

        @Override
        public boolean onKeyDown(int key, KeyEvent event) {
            if (key == KeyEvent.KEYCODE_DPAD_RIGHT && chosen < apps.size() - 1) chosen++;
            else if (key == KeyEvent.KEYCODE_DPAD_LEFT && chosen > 0) chosen--;
            else if ((key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER) && !apps.isEmpty()) getContext().startActivity(apps.get(chosen).start);
            else return super.onKeyDown(key, event);
            invalidate();
            return true;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.scale(getWidth() / 1920f, getHeight() / 1080f);
            seen += (chosen - seen) * 0.2f;

            if (background != null) {
                canvas.drawBitmap(background, null, new RectF(0, 0, 1920, 1080), paint);
            } else {
                paint.setShader(new LinearGradient(0, 0, 0, 1080, 0xFF1B2735, 0xFF090A0F, Shader.TileMode.CLAMP));
                canvas.drawRect(0, 0, 1920, 1080, paint);
                paint.setShader(null);
            }

            Date now = new Date();
            write(canvas, DateFormat.getTimeFormat(getContext()).format(now), LEFT, 220, 120, 0xFFFFFFFF);
            write(canvas, DateFormat.getLongDateFormat(getContext()).format(now), LEFT + 6, 280, 36, 0xB0FFFFFF);

            // The chosen app stays at the left, the others move
            for (int i = 0; i < apps.size(); i++) {
                float near = Math.max(0, 1 - Math.abs(i - seen)), x = LEFT + (i - seen) * (WIDE + GAP), grow = 14 * near;
                RectF place = new RectF(x - grow, TOP - grow * HIGH / WIDE, x + WIDE + grow, TOP + HIGH + grow * HIGH / WIDE);
                if (place.right < 0 || place.left > 1920) continue;
                drawApp(canvas, apps.get(i), place, near);
            }
            if (!apps.isEmpty()) write(canvas, apps.get(chosen).name, LEFT, TOP - 60, 52, 0xFFFFFFFF);

            // Quickly while something moves, and otherwise only for the clock
            removeCallbacks(again);
            if (Math.abs(chosen - seen) > 0.002f) postInvalidateOnAnimation();
            else postDelayed(again, 10_000);
        }

        /** @param near 1 for the chosen app, 0 for the others */
        private void drawApp(Canvas canvas, App app, RectF place, float near) {
            Path shape = new Path();
            shape.addRoundRect(place, 18, 18, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(shape);
            paint.setColor(0xFF26303C);
            canvas.drawRect(place, paint);
            // A square picture lies in the middle of its tile
            float half = place.height() * app.picture.getWidth() / app.picture.getHeight() / 2;
            canvas.drawBitmap(app.picture, null, new RectF(place.centerX() - half, place.top, place.centerX() + half, place.bottom), paint);
            canvas.restore();
            if (near == 0) return;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(6);
            paint.setColor(0xFFFFFF | (int) (near * 255) << 24);
            canvas.drawPath(shape, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
        }

        private void write(Canvas canvas, String text, float x, float y, float size, int colour) {
            paint.setTypeface(thin);
            paint.setTextSize(size);
            paint.setColor(colour);
            canvas.drawText(text, x, y, paint);
            paint.setColor(0xFFFFFFFF);
        }
    }
}
