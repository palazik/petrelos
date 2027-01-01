// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.os.Bundle;
import android.os.IBinder;

public abstract class BroadcastReceiver {
    /** What came of an ordered broadcast so far, for whoever finishes later. */
    public static class PendingResult {
        private int code;
        private String data;
        private Bundle extras;
        private boolean abort;
        private final boolean ordered, sticky;
        private Runnable next;

        /** `next` runs once, when the receiver is done. */
        public PendingResult(int petrelCode, String data, Bundle extras, boolean ordered, boolean sticky, Runnable next) {
            code = petrelCode;
            this.data = data;
            this.extras = extras;
            this.ordered = ordered;
            this.sticky = sticky;
            this.next = next;
        }

        public final void setResultCode(int code) { this.code = code; }
        public final int getResultCode() { return code; }
        public final void setResultData(String data) { this.data = data; }
        public final String getResultData() { return data; }
        public final void setResultExtras(Bundle extras) { this.extras = extras; }

        public final Bundle getResultExtras(boolean make) {
            if (extras == null && make) extras = new Bundle();
            return extras;
        }

        public final void setResult(int code, String data, Bundle extras) {
            this.code = code;
            this.data = data;
            this.extras = extras;
        }

        public final boolean getAbortBroadcast() { return abort; }
        public final void abortBroadcast() { abort = true; }
        public final void clearAbortBroadcast() { abort = false; }

        public final void finish() {
            Runnable next = this.next;
            this.next = null;
            if (next != null) next.run();
        }
    }

    private PendingResult result;
    private boolean debug;

    public abstract void onReceive(Context context, Intent intent);

    /** Calls the receiver, which may take the result away with `goAsync`. */
    public final void petrelReceive(Context context, Intent intent, PendingResult result) {
        this.result = result;
        onReceive(context, intent);
        if (this.result == null) return;
        this.result = null;
        result.finish();
    }

    public final PendingResult goAsync() {
        PendingResult out = result;
        result = null;
        return out;
    }

    public IBinder peekService(Context context, Intent service) { return petrel.Work.peek(service); }

    private PendingResult ordered() {
        if (result == null) throw new IllegalStateException("Call while result is not pending");
        return result;
    }

    public final void setResultCode(int code) { ordered().setResultCode(code); }
    public final int getResultCode() { return result == null ? 0 : result.getResultCode(); }
    public final void setResultData(String data) { ordered().setResultData(data); }
    public final String getResultData() { return result == null ? null : result.getResultData(); }
    public final void setResultExtras(Bundle extras) { ordered().setResultExtras(extras); }
    public final Bundle getResultExtras(boolean make) { return result == null ? null : result.getResultExtras(make); }
    public final void setResult(int code, String data, Bundle extras) { ordered().setResult(code, data, extras); }
    public final boolean getAbortBroadcast() { return result != null && result.getAbortBroadcast(); }
    public final void abortBroadcast() { ordered().abortBroadcast(); }
    public final void clearAbortBroadcast() { if (result != null) result.clearAbortBroadcast(); }
    public final boolean isOrderedBroadcast() { return result != null && result.ordered; }
    public final boolean isInitialStickyBroadcast() { return result != null && result.sticky; }
    public final void setOrderedHint(boolean ordered) {}
    public final void setDebugUnregister(boolean on) { debug = on; }
    public final boolean getDebugUnregister() { return debug; }
    public int getSentFromUid() { return -1; }
    public String getSentFromPackage() { return null; }
}
