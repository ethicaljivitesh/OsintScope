package com.osintscope.app;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PersistableBundle;
import android.widget.Toast;

import java.util.Locale;

final class Ui {
    private Ui() {
    }

    /** Opens only http(s) links. */
    static void open(Context c, String url) {
        if (url == null) return;
        String l = url.toLowerCase(Locale.ROOT);
        if (!l.startsWith("https://") && !l.startsWith("http://")) return;
        try {
            c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(c, "No app can open this link", Toast.LENGTH_SHORT).show();
        }
    }

    static void copy(Context c, String label, String text) {
        ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) return;
        ClipData clip = ClipData.newPlainText(label, text);
        if (Build.VERSION.SDK_INT >= 33) {
            PersistableBundle pb = new PersistableBundle();
            pb.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
            clip.getDescription().setExtras(pb);
        }
        cm.setPrimaryClip(clip);
        Toast.makeText(c, R.string.copied, Toast.LENGTH_SHORT).show();
    }
}
