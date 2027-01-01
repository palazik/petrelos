// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.content.Context;
import android.content.Intent;
import android.content.res.XmlResourceParser;
import android.util.AttributeSet;
import android.view.InflateException;
import org.xmlpull.v1.XmlPullParser;

/** Makes preferences out of XML. */
final class PreferenceInflater {
    private final Context context;
    private final PreferenceManager manager;

    PreferenceInflater(Context context, PreferenceManager manager) {
        this.context = context;
        this.manager = manager;
    }

    private Preference make(String name, AttributeSet attrs, String where) {
        String full = name.indexOf('.') < 0 ? "android.preference." + name : name;
        try {
            return (Preference) Class.forName(full, false, context.getClassLoader()).asSubclass(Preference.class).getConstructor(Context.class, AttributeSet.class).newInstance(context, attrs);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new InflateException(where + ": Error inflating class " + full, e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new InflateException(where + ": Error inflating class " + full, e);
        }
    }

    PreferenceScreen inflate(int resource, PreferenceScreen root) {
        try (XmlResourceParser in = context.getResources().getXml(resource)) {
            int type = in.next();
            while (type != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) type = in.next();
            if (type != XmlPullParser.START_TAG) throw new InflateException(in.getPositionDescription() + ": No start tag found!");
            Preference made = make(in.getName(), in, in.getPositionDescription());
            PreferenceGroup top = root;
            // Into a screen that is there already goes only what is inside of the new one.
            if (root == null) {
                top = (PreferenceGroup) made;
                top.onAttachedToHierarchy(manager);
            }
            children(in, top);
            return (PreferenceScreen) top;
        } catch (org.xmlpull.v1.XmlPullParserException | java.io.IOException e) {
            throw new InflateException(e.getMessage(), e);
        }
    }

    private void children(XmlResourceParser in, Preference parent) throws org.xmlpull.v1.XmlPullParserException, java.io.IOException {
        int depth = in.getDepth();
        while (true) {
            int type = in.next();
            if (type == XmlPullParser.END_DOCUMENT || type == XmlPullParser.END_TAG && in.getDepth() <= depth) return;
            if (type != XmlPullParser.START_TAG) continue;
            String name = in.getName();
            if (name.equals("intent")) {
                parent.setIntent(Intent.parseIntent(context.getResources(), in, in));
            } else if (name.equals("extra")) {
                context.getResources().parseBundleExtra("extra", in, parent.getExtras());
                int own = in.getDepth();
                while ((type = in.next()) != XmlPullParser.END_DOCUMENT && (type != XmlPullParser.END_TAG || in.getDepth() > own)) {}
            } else {
                Preference made = make(name, in, in.getPositionDescription());
                if (!(parent instanceof PreferenceGroup)) throw new InflateException(in.getPositionDescription() + ": " + parent.getClass().getName() + " cannot have children");
                // The manager has to be known before the children come.
                ((PreferenceGroup) parent).addItemFromInflater(made);
                children(in, made);
            }
        }
    }
}
