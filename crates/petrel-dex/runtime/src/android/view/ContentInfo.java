// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.ClipData;
import android.net.Uri;
import android.os.Bundle;

public final class ContentInfo {
    public static final int SOURCE_APP = 0, SOURCE_CLIPBOARD = 1, SOURCE_INPUT_METHOD = 2, SOURCE_DRAG_AND_DROP = 3,
        SOURCE_AUTOFILL = 4, SOURCE_PROCESS_TEXT = 5, FLAG_CONVERT_TO_PLAIN_TEXT = 1;
    private final ClipData clip;
    private final int source, flags;
    private final Uri link;
    private final Bundle extras;

    private ContentInfo(Builder from) {
        clip = from.clip;
        source = from.source;
        flags = from.flags;
        link = from.link;
        extras = from.extras;
    }

    public ClipData getClip() { return clip; }
    public int getSource() { return source; }
    public int getFlags() { return flags; }
    public Uri getLinkUri() { return link; }
    public Bundle getExtras() { return extras; }

    public static final class Builder {
        private ClipData clip;
        private int source, flags;
        private Uri link;
        private Bundle extras;

        public Builder(ClipData clip, int source) { this.clip = clip; this.source = source; }
        public Builder(ContentInfo other) { this(other.clip, other.source); flags = other.flags; link = other.link; extras = other.extras; }
        public Builder setClip(ClipData clip) { this.clip = clip; return this; }
        public Builder setSource(int source) { this.source = source; return this; }
        public Builder setFlags(int flags) { this.flags = flags; return this; }
        public Builder setLinkUri(Uri link) { this.link = link; return this; }
        public Builder setExtras(Bundle extras) { this.extras = extras; return this; }
        public ContentInfo build() { return new ContentInfo(this); }
    }
}
