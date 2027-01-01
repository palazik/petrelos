// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.View;
import petrel.Glyph;
import petrel.Looks;

/** The picture of somebody. A touch shows who it is, if there is an app that can. */
public class QuickContactBadge extends ImageView implements View.OnClickListener {
    protected String[] mExcludeMimes;
    private Uri contact;
    private Drawable over;

    public QuickContactBadge(Context context) { this(context, null); }
    public QuickContactBadge(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public QuickContactBadge(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public QuickContactBadge(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        setOnClickListener(this);
    }

    public void setMode(int size) {}
    public void setPrioritizedMimeType(String prioritizedMimeType) {}
    public void setExcludeMimes(String[] excludeMimes) { mExcludeMimes = excludeMimes; }

    public void setOverlay(Drawable overlay) {
        over = overlay;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!isEnabled() || over == null || contact == null) return;
        over.setBounds(0, 0, getWidth(), getHeight());
        over.draw(canvas);
    }

    public void setImageToDefault() {
        setImageDrawable(new Glyph(Glyph.PERSON, 40, Looks.color(getContext(), android.R.attr.textColorSecondary, 0xff808080)));
    }

    public void assignContactUri(Uri contactUri) {
        contact = contactUri;
        setEnabled(contact != null);
        invalidate();
    }

    public void assignContactFromEmail(String emailAddress, boolean lazyLookup) { assignContactFromEmail(emailAddress, lazyLookup, null); }
    public void assignContactFromEmail(String emailAddress, boolean lazyLookup, Bundle extras) { assignContactUri(Uri.fromParts("mailto", emailAddress, null)); }
    public void assignContactFromPhone(String phoneNumber, boolean lazyLookup) { assignContactFromPhone(phoneNumber, lazyLookup, null); }
    public void assignContactFromPhone(String phoneNumber, boolean lazyLookup, Bundle extras) { assignContactUri(Uri.fromParts("tel", phoneNumber, null)); }

    @Override public void onClick(View v) {
        if (contact == null) return;
        String scheme = contact.getScheme();
        Intent intent = new Intent("tel".equals(scheme) ? Intent.ACTION_DIAL : "mailto".equals(scheme) ? Intent.ACTION_SENDTO : Intent.ACTION_VIEW, contact);
        try {
            getContext().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(getContext(), "No application found to handle this action", Toast.LENGTH_SHORT).show();
        }
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.QuickContactBadge"; }
}
