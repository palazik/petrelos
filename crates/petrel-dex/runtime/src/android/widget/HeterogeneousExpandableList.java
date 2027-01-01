// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

public interface HeterogeneousExpandableList {
    int getGroupType(int groupPosition);
    int getChildType(int groupPosition, int childPosition);
    int getGroupTypeCount();
    int getChildTypeCount();
}
