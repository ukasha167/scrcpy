package com.genymobile.scrcpy.util;

import com.genymobile.scrcpy.FakeContext;
import com.genymobile.scrcpy.device.Device;
import com.genymobile.scrcpy.model.DeviceApp;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Writes the launcher icon of every launchable app as {@code <dir>/<package>.png}, so a desk mode client can draw its own
 * launcher while the phone is locked (Android hides the desktop launcher's icons behind the keyguard).
 */
public final class AppIcons {

    public static final int SIZE = 96;

    private AppIcons() {
        // not instantiable
    }

    public static void write(String dir) {
        File folder = new File(dir);
        if (!folder.isDirectory() && !folder.mkdirs()) {
            Ln.w("Cannot create app icon folder " + dir);
            return;
        }
        PackageManager pm = FakeContext.get().getPackageManager();
        int written = 0;
        for (DeviceApp app : Device.listApps()) {
            try {
                Intent launch = Device.getLaunchIntent(pm, app.getPackageName());
                Drawable icon = launch != null ? pm.getActivityIcon(launch) : pm.getApplicationIcon(app.getPackageName());
                writePng(icon, new File(folder, app.getPackageName() + ".png"));
                ++written;
            } catch (PackageManager.NameNotFoundException | IOException | RuntimeException e) {
                Ln.w("No icon for " + app.getPackageName() + ": " + e.getMessage());
            }
        }
        Ln.i("App icons: " + written + " written to " + dir);
    }

    private static void writePng(Drawable icon, File file) throws IOException {
        Bitmap bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        icon.setBounds(0, 0, SIZE, SIZE);
        icon.draw(canvas);
        try (OutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        } finally {
            bitmap.recycle();
        }
    }
}
