// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

public interface CharacterIterator extends Cloneable {
    char DONE = '\uffff';

    char first();
    char last();
    char current();
    char next();
    char previous();
    char setIndex(int place);
    int getBeginIndex();
    int getEndIndex();
    int getIndex();
    Object clone();
}
