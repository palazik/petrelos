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

    /** Shows what is in the file, and writes something into it. */
    protected void onActivityResult(int request, int code, Intent data) {
        if (code != RESULT_OK) {
            output.setText("Nothing for " + request);
            return;
        }
        show(data.getData(), request == 1);
    }

    private void show(Uri uri, boolean reads) {
        if (checkCallingOrSelfUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            output.setText("Not allowed");
            return;
        }
        String name = "?";
        try (android.database.Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor.moveToFirst()) name = cursor.getString(cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME));
        }
        StringBuilder text = new StringBuilder();
        try {
            if (reads) {
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                    for (int c; (c = in.read()) >= 0; ) text.append((char) c);
                }
            }
            try (java.io.Writer out = new java.io.OutputStreamWriter(getContentResolver().openOutputStream(uri, "wt"))) {
                out.write(text + "+ours");
            }
        } catch (java.io.IOException e) {
            text.append(" but ").append(e.getMessage());
        }
        output.setText(name + " " + getContentResolver().getType(uri) + ": " + text);
    }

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
        button("Open", view -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/*"), 1));
        button("Create", view -> startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain").putExtra(Intent.EXTRA_TITLE, "new.txt"), 2));
        button("Ask", view -> {
            Dialog dialog = new AlertDialog.Builder(this).setMessage("Really?").show();
            // Some go away while a frame is made, and not between two of them.
            view.postDelayed(() -> android.view.Choreographer.getInstance().postFrameCallback(time -> dialog.dismiss()), 500);
        });
        Intent intent = getIntent();
        if (Intent.ACTION_VIEW.equals(intent.getAction())) show(intent.getData(), true);
        if (Intent.ACTION_SEND.equals(intent.getAction())) output.setText("Sent " + intent.getType() + " " + intent.getParcelableExtra(Intent.EXTRA_STREAM));
        button("Serve", view -> startService(new Intent(this, Beat.class)));
    }
}
