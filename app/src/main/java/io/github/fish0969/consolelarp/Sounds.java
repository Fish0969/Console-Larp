package io.github.fish0969.consolelarp;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.provider.Settings;

import java.io.File;

/**
 * The sounds of the menus. Every style has its own three, where they are from is in assets/licenses.
 * Own sounds win: 0-move.mp3, 0-open.mp3 and 0-back.mp3 (or .ogg, .wav) for the first style, 1-move.mp3 for the second and so on,
 * in Android/data/io.github.fish0969.consolelarp/files/sounds on the device.
 */
final class Sounds {

    /** Move, open and back, in the order of the styles in HomeActivity. */
    private static final int[][] STYLES = {
            {R.raw.cross_move, R.raw.cross_open, R.raw.cross_back}, {R.raw.tile_move, R.raw.tile_open, R.raw.tile_back},
            {R.raw.page_move, R.raw.page_open, R.raw.page_back}, {R.raw.channel_move, R.raw.channel_open, R.raw.channel_back},
            {R.raw.blade_move, R.raw.blade_open, R.raw.blade_back}, {R.raw.bubble_move, R.raw.bubble_open, R.raw.bubble_back},
            {R.raw.cube_move, R.raw.cube_open, R.raw.cube_back}, {R.raw.row_move, R.raw.row_open, R.raw.row_back},
            {R.raw.cover_move, R.raw.cover_open, R.raw.cover_back}, {R.raw.orb_move, R.raw.orb_open, R.raw.orb_back},
            {R.raw.grid_move, R.raw.grid_open, R.raw.grid_back}, {R.raw.shelf_move, R.raw.shelf_open, R.raw.shelf_back},
            {R.raw.poster_move, R.raw.poster_open, R.raw.poster_back}, {R.raw.glass_move, R.raw.glass_open, R.raw.glass_back},
            {R.raw.flat_move, R.raw.flat_open, R.raw.flat_back}, {R.raw.water_move, R.raw.water_open, R.raw.water_back},
            {R.raw.flat_move, R.raw.flat_open, R.raw.flat_back}}; // The same console as 14, so the same sounds
    private static final String[] NAMES = {"move", "open", "back"};
    // Loudness from 0 to 1: change these freely
    private static final float[] VOLUMES = {0.35f, 0.5f, 0.4f};
    private static final float TROPHY_VOLUME = 0.6f;

    private final Context context;
    private final SoundPool pool = new SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build())
            .build();
    private final int[] now = new int[3];
    private final int trophy;

    Sounds(Context context) {
        this.context = context;
        trophy = pool.load(context, R.raw.trophy, 1);
    }

    void setStyle(int style) {
        File folder = context.getExternalFilesDir("sounds");
        for (int i = 0; i < now.length; i++) {
            String name = style + "-" + NAMES[i] + ".";
            File[] own = folder == null ? null : folder.listFiles((in, file) -> file.startsWith(name));
            if (now[i] != 0) pool.unload(now[i]);
            now[i] = own == null || own.length == 0 ? pool.load(context, STYLES[style][i], 1) : pool.load(own[0].getPath(), 1);
        }
    }

    void move() {
        play(now[0], VOLUMES[0]);
    }

    void open() {
        play(now[1], VOLUMES[1]);
    }

    void back() {
        play(now[2], VOLUMES[2]);
    }

    void trophy() {
        play(trophy, TROPHY_VOLUME);
    }

    void release() {
        pool.release();
    }

    private void play(int sound, float volume) {
        // Quiet when the system sounds are switched off in the settings of the TV
        boolean wanted = Settings.System.getInt(
                context.getContentResolver(), Settings.System.SOUND_EFFECTS_ENABLED, 1) != 0;
        if (wanted) pool.play(sound, volume, volume, 1, 0, 1);
    }
}
