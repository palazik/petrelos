// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.R.attr;
import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.util.AttributeSet;
import android.util.Xml;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

public class MenuInflater {
    private static final int[] GROUP = {attr.id, attr.menuCategory, attr.orderInCategory, attr.checkableBehavior, attr.visible, attr.enabled};
    private static final int[] ITEM = {attr.id, attr.menuCategory, attr.orderInCategory, attr.title, attr.titleCondensed, attr.icon, attr.alphabeticShortcut, attr.numericShortcut,
        attr.checkable, attr.checked, attr.visible, attr.enabled, attr.onClick, attr.showAsAction, attr.actionLayout, attr.actionViewClass, attr.actionProviderClass, attr.iconTint,
        attr.contentDescription, attr.tooltipText};

    private final Context context;

    public MenuInflater(Context context) { this.context = context; }

    public void inflate(int id, Menu menu) {
        XmlResourceParser parser = context.getResources().getLayout(id);
        try {
            AttributeSet attrs = Xml.asAttributeSet(parser);
            int type = parser.getEventType();
            while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) type = parser.next();
            if (type == XmlPullParser.END_DOCUMENT || !parser.getName().equals("menu")) throw new RuntimeException("Expecting menu, got " + parser.getName());
            fill(parser, attrs, menu);
        } catch (XmlPullParserException | IOException e) {
            throw new InflateException("Error inflating menu XML", e);
        } finally {
            parser.close();
        }
    }

    private void fill(XmlPullParser parser, AttributeSet attrs, Menu menu) throws XmlPullParserException, IOException {
        int groupId = 0, groupCategory = 0, groupOrder = 0, groupCheck = 0;
        boolean groupSeen = true, groupOn = true;
        MenuItem item = null;
        for (int type = parser.next(); type != XmlPullParser.END_DOCUMENT; type = parser.next()) {
            if (type == XmlPullParser.END_TAG) {
                if (parser.getName().equals("menu")) return;
                if (parser.getName().equals("group")) {
                    groupId = groupCategory = groupOrder = groupCheck = 0;
                    groupSeen = groupOn = true;
                }
                continue;
            }
            if (type != XmlPullParser.START_TAG) continue;
            String name = parser.getName();
            if (name.equals("group")) {
                TypedArray a = context.obtainStyledAttributes(attrs, GROUP);
                groupId = a.getResourceId(0, 0);
                groupCategory = a.getInt(1, 0);
                groupOrder = a.getInt(2, 0);
                groupCheck = a.getInt(3, 0);
                groupSeen = a.getBoolean(4, true);
                groupOn = a.getBoolean(5, true);
                a.recycle();
            } else if (name.equals("item")) {
                TypedArray a = context.obtainStyledAttributes(attrs, ITEM);
                int id = a.getResourceId(0, 0), order = a.getInt(1, groupCategory) & 0xffff0000 | a.getInt(2, groupOrder) & 0xffff;
                // What is in the item decides whether it is a menu of its own.
                boolean sub = petrel.BlockParser.petrelHasChild(parser, "menu");
                item = sub ? menu.addSubMenu(groupId, id, order, a.getText(3)).getItem() : menu.add(groupId, id, order, a.getText(3));
                set(item, a, groupCheck, groupSeen, groupOn);
                a.recycle();
                if (groupCheck == 2) menu.setGroupCheckable(groupId, true, true);
            } else if (name.equals("menu") && item != null && item.hasSubMenu()) {
                fill(parser, attrs, item.getSubMenu());
            }
        }
    }

    private void set(MenuItem item, TypedArray a, int check, boolean seen, boolean on) {
        item.setCheckable(a.getBoolean(8, check != 0)).setChecked(a.getBoolean(9, false)).setVisible(a.getBoolean(10, seen)).setEnabled(a.getBoolean(11, on)).setTitleCondensed(a.getText(4));
        if (a.hasValue(5)) item.setIcon(a.getDrawable(5));
        if (a.hasValue(6)) item.setAlphabeticShortcut(a.getString(6).charAt(0));
        if (a.hasValue(7)) item.setNumericShortcut(a.getString(7).charAt(0));
        if (a.hasValue(13)) item.setShowAsAction(a.getInt(13, 0));
        if (a.hasValue(17)) item.setIconTintList(a.getColorStateList(17));
        if (a.hasValue(18)) item.setContentDescription(a.getText(18));
        if (a.hasValue(19)) item.setTooltipText(a.getText(19));
        String method = a.getString(12);
        if (method != null) item.setOnMenuItemClickListener(one -> call(method, one));
        if (a.hasValue(15)) item.setActionView((View) make(a.getString(15)));
        else if (a.hasValue(14)) item.setActionView(a.getResourceId(14, 0));
        if (a.hasValue(16)) item.setActionProvider((ActionProvider) make(a.getString(16)));
    }

    private Object make(String name) {
        try {
            return context.getClassLoader().loadClass(name).getConstructor(Context.class).newInstance(context);
        } catch (ReflectiveOperationException e) {
            petrel.Host.problem("Cannot instantiate class: " + name);
            return null;
        }
    }

    private boolean call(String name, MenuItem item) {
        Context owner = context;
        while (owner instanceof ContextWrapper && !(owner instanceof Activity)) owner = ((ContextWrapper) owner).getBaseContext();
        try {
            java.lang.reflect.Method method = owner.getClass().getMethod(name, MenuItem.class);
            Object done = method.invoke(owner, item);
            return !(done instanceof Boolean) || (Boolean) done;
        } catch (ReflectiveOperationException e) {
            throw new InflateException("Couldn't resolve menu item onClick handler " + name, e);
        }
    }
}
