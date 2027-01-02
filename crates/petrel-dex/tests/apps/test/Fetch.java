// SPDX-License-Identifier: GPL-3.0-or-later
package test;
import android.content.*;
import android.net.ConnectivityManager;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;

/** Asks a server for things, in the ways that apps do. */
public class Fetch extends Column {
    private LinearLayout row;

    /** Three in a row, so that there is room for all. */
    void button(String text, View.OnClickListener click) {
        if (row == null || row.getChildCount() == 3) root.addView(row = new LinearLayout(this));
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(click);
        row.addView(b);
    }

    private interface Work { String run() throws Exception; }

    private void work(String name, Work work) {
        button(name, view -> {
            output.setText("…");
            new Thread(() -> {
                String said;
                try {
                    said = work.run();
                } catch (Exception e) {
                    said = e.getClass().getSimpleName();
                }
                String text = said;
                runOnUiThread(() -> output.setText(text));
            }).start();
        });
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] part = new byte[700];
        for (int n; (n = in.read(part)) > 0; ) all.write(part, 0, n);
        in.close();
        return all.toString("UTF-8");
    }

    private static HttpURLConnection open(String path) throws IOException { return (HttpURLConnection) new URL("http://petrel.test" + path).openConnection(); }

    protected void onCreate(Bundle state) {
        super.onCreate(state);
        work("Get", () -> {
            HttpURLConnection c = open("/plain?a=b");
            c.setRequestProperty("X-Own", "yes");
            return c.getResponseCode() + " " + c.getResponseMessage() + " " + c.getContentType() + " " + c.getContentLength() + " " + read(c.getInputStream());
        });
        work("Pieces", () -> read(new URL("http://petrel.test/pieces").openStream()));
        work("Packed", () -> read(open("/packed").getInputStream()));
        work("Turn", () -> {
            HttpURLConnection c = open("/turn");
            return read(c.getInputStream()) + " " + c.getURL();
        });
        work("Stay", () -> {
            HttpURLConnection c = open("/turn");
            c.setInstanceFollowRedirects(false);
            return c.getResponseCode() + " " + c.getHeaderField("location");
        });
        work("Forget", () -> {
            int all = 0;
            for (int i = 0; i < 100; i++) all += open("/turn?" + i).getResponseCode();
            return "All " + all;
        });
        work("Circle", () -> read(open("/circle").getInputStream()));
        work("Post", () -> {
            HttpURLConnection c = open("/echo");
            c.setDoOutput(true);
            try (Writer out = new OutputStreamWriter(c.getOutputStream(), StandardCharsets.UTF_8)) { out.write("näme=Petrel"); }
            return c.getRequestMethod() + " " + read(c.getInputStream());
        });
        work("Stream", () -> {
            HttpURLConnection c = open("/echo");
            c.setDoOutput(true);
            c.setRequestMethod("PUT");
            c.setChunkedStreamingMode(0);
            try (OutputStream out = c.getOutputStream()) {
                out.write("one".getBytes());
                out.write("two".getBytes());
            }
            return read(c.getInputStream());
        });
        work("Missing", () -> {
            HttpURLConnection c = open("/missing");
            try {
                c.getInputStream();
                return "it is there";
            } catch (FileNotFoundException e) {
                return c.getResponseCode() + " " + read(c.getErrorStream());
            }
        });
        work("Cut", () -> read(open("/cut").getInputStream()));
        work("Slow", () -> {
            HttpURLConnection c = open("/slow");
            c.setReadTimeout(500);
            return read(c.getInputStream());
        });
        work("Nobody", () -> read(new URL("http://nobody.test/").openStream()));
        work("Refused", () -> read(new URL("http://refused.test/").openStream()));
        work("Safe", () -> {
            HttpsURLConnection c = (HttpsURLConnection) new URL("https://petrel.test/plain").openConnection();
            return read(c.getInputStream()) + " " + c.getCipherSuite().length() + " " + c.getPeerPrincipal().getName().split(",")[0];
        });
        work("Unsafe", () -> read(new URL("https://unsafe.test/plain").openStream()));
        work("Socket", () -> {
            try (Socket socket = new Socket("petrel.test", 7)) {
                PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
                out.print("GET /plain HTTP/1.0\r\n\r\n");
                out.flush();
                return new BufferedReader(new InputStreamReader(socket.getInputStream())).readLine() + " " + socket.getInetAddress() + " " + socket.getPort();
            }
        });
        work("Login", () -> {
            Authenticator.setDefault(new Authenticator() {
                protected PasswordAuthentication getPasswordAuthentication() { return new PasswordAuthentication("me", (getRequestingPrompt() + getRequestingHost()).toCharArray()); }
            });
            String text = read(open("/locked").getInputStream());
            Authenticator.setDefault(null);
            return text + " " + open("/locked").getResponseCode();
        });
        registerReceiver(new BroadcastReceiver() {
            public void onReceive(Context context, Intent intent) { setTitle(intent.getBooleanExtra("noConnectivity", false) ? "Offline" : "Online"); }
        }, new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));
        button("Main", view -> {
            try {
                output.setText(read(open("/plain").getInputStream()));
            } catch (Exception e) {
                output.setText(e.getClass().getSimpleName());
            }
        });
    }
}
