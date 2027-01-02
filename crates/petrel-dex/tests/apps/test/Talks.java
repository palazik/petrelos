// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;

/** Wants things from the phone around it. */
public class Talks extends Column {
    /** Counts on while nobody sees the app. */
    public static class Beat extends Service {
        private int count;
        private final Handler handler = new Handler();

        public IBinder onBind(Intent intent) { return null; }

        public int onStartCommand(Intent intent, int flags, int id) {
            startForeground(7, note(this, "Beat", "0").build());
            handler.postDelayed(this::beat, 1000);
            return START_STICKY;
        }

        private void beat() {
            count++;
            getSystemService(NotificationManager.class).notify(7, note(this, "Beat", "" + count).build());
            if (count == 3) stopSelf();
            else handler.postDelayed(this::beat, 1000);
        }
    }

    static Notification.Builder note(Context context, String title, String text) {
        return new Notification.Builder(context).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(text);
    }

    protected void onNewIntent(Intent intent) { output.setText("From " + intent.getStringExtra("from")); }

    protected void onCreate(Bundle state) {
        super.onCreate(state);
        NotificationManager notices = getSystemService(NotificationManager.class);
        ClipboardManager clip = getSystemService(ClipboardManager.class);
        button("Notify", view -> {
            Intent back = new Intent(this, Talks.class).putExtra("from", "a notice").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            notices.notify(1, note(this, "Hello", "It is me").setAutoCancel(true).setContentIntent(PendingIntent.getActivity(this, 0, back, 0)).build());
        });
        button("Cancel", view -> notices.cancelAll());
        button("Copy", view -> clip.setPrimaryClip(ClipData.newPlainText("label", "from the app")));
        button("Paste", view -> output.setText("Clip " + clip.hasPrimaryClip() + " " + clip.getText()));
        button("Link", view -> {
            Intent link = new Intent(Intent.ACTION_VIEW, Uri.parse("https://petrel.test/page?a=b"));
            output.setText("Link " + (link.resolveActivity(getPackageManager()) != null));
            startActivity(link);
        });
        button("Share", view -> startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "shared"), "To")));
        button("Serve", view -> startService(new Intent(this, Beat.class)));
    }
}
