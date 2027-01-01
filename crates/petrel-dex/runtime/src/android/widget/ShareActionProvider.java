// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.view.ActionProvider;
import android.view.Menu;
import android.view.SubMenu;
import android.view.View;
import java.util.List;
import petrel.Glyph;
import petrel.Looks;

public class ShareActionProvider extends ActionProvider {
    public interface OnShareTargetSelectedListener {
        boolean onShareTargetSelected(ShareActionProvider source, Intent intent);
    }

    public static final String DEFAULT_SHARE_HISTORY_FILE_NAME = "share_history.xml";

    private final Context context;
    private Intent intent;
    private OnShareTargetSelectedListener listener;

    public ShareActionProvider(Context context) {
        super(context);
        this.context = context;
    }

    public void setOnShareTargetSelectedListener(OnShareTargetSelectedListener listener) { this.listener = listener; }

    @Override public View onCreateActionView() {
        ImageView out = new ImageView(context);
        out.setScaleType(ImageView.ScaleType.CENTER);
        out.setImageDrawable(new Glyph(Glyph.SHARE, 24, Looks.color(context, android.R.attr.textColorPrimary, 0xff1d2024)));
        out.setBackground(Looks.picture(context, "pressed"));
        out.setContentDescription("Share with");
        out.setMinimumWidth(Looks.dp(48));
        out.setMinimumHeight(Looks.dp(48));
        out.setOnClickListener(view -> {
            if (intent == null) return;
            PopupMenu menu = new PopupMenu(context, view);
            fill(menu.getMenu());
            if (menu.getMenu().size() > 0) menu.show();
            else context.startActivity(Intent.createChooser(intent, null));
        });
        return out;
    }

    @Override public boolean hasSubMenu() { return true; }

    @Override public void onPrepareSubMenu(SubMenu subMenu) {
        subMenu.clear();
        fill(subMenu);
    }

    private void fill(Menu menu) {
        if (intent == null) return;
        PackageManager packages = context.getPackageManager();
        List<ResolveInfo> all = packages.queryIntentActivities(intent, 0);
        for (int i = 0; i < all.size(); i++) {
            ResolveInfo one = all.get(i);
            menu.add(0, i, i, one.loadLabel(packages)).setIcon(one.loadIcon(packages)).setOnMenuItemClickListener(item -> {
                Intent target = new Intent(intent).setClassName(one.activityInfo.packageName, one.activityInfo.name);
                if (listener == null || !listener.onShareTargetSelected(this, new Intent(target))) context.startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT));
                return true;
            });
        }
    }

    /** No history is kept. */
    public void setShareHistoryFileName(String shareHistoryFile) {}
    public void setShareIntent(Intent shareIntent) { intent = shareIntent; }
}
