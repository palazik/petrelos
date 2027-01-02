// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.Random;
import java.util.concurrent.Callable;

/** Bytes as letters, compared with a real JDK. */
public class Codes implements Runnable {
    private final StringBuilder out = new StringBuilder();

    private void say(String name, Callable<Object> what) {
        String text;
        try {
            Object made = what.call();
            text = made instanceof byte[] ? Arrays.toString((byte[]) made) : String.valueOf(made);
        } catch (Exception e) {
            text = e.getClass().getName() + ": " + e.getMessage();
        }
        out.append(name).append(' ').append(text.replace("\r\n", "|")).append('\n');
    }

    public void run() {
        Random random = new Random(7);
        Base64.Encoder[] in = {Base64.getEncoder(), Base64.getUrlEncoder(), Base64.getMimeEncoder(), Base64.getMimeEncoder(10, new byte[] {'~'}), Base64.getUrlEncoder().withoutPadding()};
        Base64.Decoder[] back = {Base64.getDecoder(), Base64.getUrlDecoder(), Base64.getMimeDecoder()};
        for (int i = 0; i < 25; i++) {
            byte[] bytes = new byte[i < 8 ? i : random.nextInt(130)];
            random.nextBytes(bytes);
            Base64.Encoder one = in[i % in.length];
            String text = one.encodeToString(bytes);
            say("to", () -> text);
            say("size", () -> one.encode(bytes, new byte[40]));
            say("stream", () -> {
                ByteArrayOutputStream all = new ByteArrayOutputStream();
                try (java.io.OutputStream to = one.wrap(all)) {
                    to.write(bytes, 0, bytes.length / 2);
                    to.write(bytes, bytes.length / 2, bytes.length - bytes.length / 2);
                }
                return all.toString("ISO-8859-1").equals(text);
            });
            for (Base64.Decoder from : back) say("from", () -> Arrays.equals(from.decode(text), bytes));
        }
        String odd = "AB=C+/-_x9\n =~";
        for (int i = 0; i < 60; i++) {
            StringBuilder text = new StringBuilder();
            for (int n = random.nextInt(10); n > 0; n--) text.append(random.nextInt(4) > 0 ? (char) ('a' + random.nextInt(26)) : odd.charAt(random.nextInt(odd.length())));
            if (random.nextInt(3) == 0) text.append("=");
            if (random.nextInt(4) == 0) text.append("=");
            for (Base64.Decoder from : back) say(text.toString().replace("\n", "|"), () -> from.decode(text.toString()));
        }
        for (String text : new String[] {"aGVsbG8gd29ybGQ=", "aGVsbG8gd29ybGQh", "aGVs\r\nbG8gd2", "QQ==", ""}) {
            say("read", () -> new String(Base64.getMimeDecoder().wrap(new ByteArrayInputStream(text.getBytes(StandardCharsets.US_ASCII))).readAllBytes(), StandardCharsets.UTF_8));
        }
        say("line", () -> Base64.getMimeEncoder(8, new byte[] {'A'}));
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Codes codes = new Codes();
        codes.run();
        System.out.print(codes);
    }
}
