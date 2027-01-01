// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.database.Cursor;
import android.database.DataSetObserver;
import java.text.Collator;

public class AlphabetIndexer extends DataSetObserver implements SectionIndexer {
    protected Cursor mDataCursor;
    protected int mColumnIndex;
    protected CharSequence mAlphabet;
    private final String[] letters;
    /** Where the letters start, or -1 where that is not known yet. */
    private final int[] starts;
    private final Collator collator;

    public AlphabetIndexer(Cursor cursor, int sortedColumnIndex, CharSequence alphabet) {
        mColumnIndex = sortedColumnIndex;
        mAlphabet = alphabet;
        letters = new String[alphabet.length()];
        for (int i = 0; i < letters.length; i++) letters[i] = Character.toString(alphabet.charAt(i));
        starts = new int[letters.length];
        collator = Collator.getInstance();
        collator.setStrength(Collator.PRIMARY);
        mDataCursor = cursor;
        if (cursor != null) cursor.registerDataSetObserver(this);
        forget();
    }

    private void forget() { java.util.Arrays.fill(starts, -1); }

    public Object[] getSections() { return letters; }

    public void setCursor(Cursor cursor) {
        if (mDataCursor != null) mDataCursor.unregisterDataSetObserver(this);
        mDataCursor = cursor;
        if (cursor != null) cursor.registerDataSetObserver(this);
        forget();
    }

    protected int compare(String word, String letter) {
        String first = word.length() == 0 ? " " : word.substring(0, 1);
        return collator.compare(first, letter);
    }

    public int getPositionForSection(int sectionIndex) {
        Cursor cursor = mDataCursor;
        if (cursor == null || letters.length == 0 || sectionIndex <= 0) return 0;
        int section = Math.min(sectionIndex, letters.length - 1);
        if (starts[section] >= 0) return starts[section];
        int before = cursor.getPosition(), low = 0, high = cursor.getCount();
        if (starts[section - 1] > 0) low = starts[section - 1];
        while (low < high) {
            int middle = (low + high) >>> 1;
            cursor.moveToPosition(middle);
            String word = cursor.getString(mColumnIndex);
            if (word == null || compare(word, letters[section]) < 0) low = middle + 1;
            else high = middle;
        }
        cursor.moveToPosition(before);
        return starts[section] = low;
    }

    public int getSectionForPosition(int position) {
        int before = mDataCursor.getPosition();
        mDataCursor.moveToPosition(position);
        String word = mDataCursor.getString(mColumnIndex);
        mDataCursor.moveToPosition(before);
        for (int i = 0; i < letters.length; i++) {
            if (compare(word, letters[i]) == 0) return i;
        }
        return 0;
    }

    @Override public void onChanged() {
        super.onChanged();
        forget();
    }

    @Override public void onInvalidated() {
        super.onInvalidated();
        forget();
    }
}
