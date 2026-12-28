package io.github.fish0969.consolelarp;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.provider.Settings;

import java.io.File;

/**
 * The sounds of the menu, from the UI Utility Pack of JC Sounds, see assets/licenses.
 * Own sounds win: move.mp3 and open.mp3 (or .ogg, .wav) in
 * Android/data/io.github.fish0969.consolelarp/files/sounds on the device.
 */
final class Sounds {

    // Loudness from 0 to 1: change these freely
    private static final float MOVE_VOLUME = 0.35f, OPEN_VOLUME = 0.5f;

    private final Context context;
    private final SoundPool pool = new SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build())
            .build();
    private final int move, open;

    Sounds(Context context) {
        this.context = context;
        move = load("move", R.raw.move);
        open = load("open", R.raw.open);
    }

    private int load(String name, int ours) {
        File folder = context.getExternalFilesDir("sounds");
        File[] own = folder == null ? null : folder.listFiles((in, file) -> file.startsWith(name + "."));
        return own == null || own.length == 0 ? pool.load(context, ours, 1) : pool.load(own[0].getPath(), 1);
    }

    void move() {
        play(move, MOVE_VOLUME);
    }

    void open() {
        play(open, OPEN_VOLUME);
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
