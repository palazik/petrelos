// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

public interface SectionIndexer {
    Object[] getSections();
    int getPositionForSection(int sectionIndex);
    int getSectionForPosition(int position);
}
