package org.nycu.mc.iwf.xml;

/** XML 文字節點。與 java.lang.Character 同名，使用時要注意 import。 */
public class Character {
    private char[] ch;
    private int start;
    private int length;

    public Character(char[] ch, int start, int length) {
        this.ch = ch;
        this.start = start;
        this.length = length;
    }

    public char[] getCh() {
        return this.ch;
    }

    public int getStart() {
        return this.start;
    }

    public int getLength() {
        return this.length;
    }
}

