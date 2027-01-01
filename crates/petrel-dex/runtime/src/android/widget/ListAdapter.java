// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

public interface ListAdapter extends Adapter {
    boolean areAllItemsEnabled();
    boolean isEnabled(int position);
}
