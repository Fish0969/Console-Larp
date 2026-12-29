package io.github.fish0969.consolelarp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import java.io.IOException;

/**
 * Takes the ads off the normal home screen of the TV, also when our menu is not used at all.
 * Android sends everything that the home screen wants from the internet to us, and we throw it away. Then it cannot
 * load any ads. Nothing is read, and nothing leaves the TV. All other apps are online as always.
 */
public final class AdBlocker extends VpnService {

    /** The home screens that load ads from the internet. */
    private static final String[] HOMES = {
            "com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher", "com.google.android.tvrecommendations"};
    /** Everything that goes in here is gone. Null while ads are allowed. */
    private static ParcelFileDescriptor hole;

    /** The program on the computer says "on" here, because it may not start the service itself. */
    public static final class Switch extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            Intent service = new Intent(context, AdBlocker.class);
            if (!intent.getBooleanExtra("on", false)) {
                close();
                context.stopService(service);
            } else if (prepare(context) != null) {
                // Starting it anyway would crash, and after two crashes Android never starts us again
                Log.w("ConsoleLarp", "The computer has to allow it first");
            } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                context.startService(service);
            } else {
                context.startForegroundService(service);
            }
        }
    }

    /** When the TV starts, Android itself calls this, because the computer made us the VPN that is always on. */
    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        showNotification();
        close();
        open();
        if (hole != null) return START_STICKY;
        stopSelf();
        return START_NOT_STICKY;
    }

    private void open() {
        // Without this, establish() does nothing
        if (prepare(this) != null) return;
        Builder builder = new Builder().setSession(getString(R.string.no_ads))
                .addAddress("10.215.173.1", 32).addRoute("0.0.0.0", 0)
                .addAddress("fd00:2:fd00:1::1", 128).addRoute("::", 0);
        int homes = 0;
        for (String home : HOMES) {
            try {
                builder.addAllowedApplication(home);
                homes++;
            } catch (PackageManager.NameNotFoundException e) {
                Log.i("ConsoleLarp", home + " is not on this TV");
            }
        }
        // Without any of them it would be for all apps, and nothing would be online
        if (homes == 0) return;
        try {
            hole = builder.establish();
        } catch (IllegalStateException | SecurityException e) {
            Log.w("ConsoleLarp", "The TV does not let us remove ads", e);
        }
    }

    private static void close() {
        if (hole == null) return;
        try {
            hole.close();
        } catch (IOException e) {
            Log.w("ConsoleLarp", "Closing", e);
        }
        hole = null;
    }

    /** Android wants this from everything that runs for a long time. TVs do not show it. */
    private void showNotification() {
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this);
        } else {
            NotificationChannel channel = new NotificationChannel("ads", getString(R.string.no_ads), NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
            builder = new Notification.Builder(this, "ads");
        }
        startForeground(1, builder.setSmallIcon(R.drawable.line_style).setContentTitle(getString(R.string.no_ads)).build());
    }

    @Override
    public void onRevoke() {
        close();
        super.onRevoke();
    }

    @Override
    public void onDestroy() {
        close();
        super.onDestroy();
    }
}
