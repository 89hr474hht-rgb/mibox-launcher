package com.gathin.launchos.tv;

import java.util.List;
import java.util.function.ToIntFunction;

/** A channel number being typed, digit by digit, on the screen's pad or on a remote with digits. Pure. */
final class Dial {
    static final int DIGITS = 4;

    private String typed = "";

    /** A first 0 is left out; a fifth digit starts a new number. */
    void add(int digit) {
        if (typed.length() >= DIGITS) typed = "";
        if (typed.isEmpty() && digit == 0) return;
        typed += digit;
    }

    void erase() {
        if (!typed.isEmpty()) typed = typed.substring(0, typed.length() - 1);
    }

    void clear() {
        typed = "";
    }

    String text() {
        return typed;
    }

    int number() {
        return typed.isEmpty() ? 0 : Integer.parseInt(typed);
    }

    /** Nothing more can be typed: no need to wait for another digit. */
    boolean full() {
        return typed.length() >= DIGITS;
    }

    /** The first channel with this number, null when there is none. */
    static Item find(List<Item> channels, ToIntFunction<Item> numbers, int wanted) {
        if (wanted <= 0) return null;
        for (Item c : channels) if (numbers.applyAsInt(c) == wanted) return c;
        return null;
    }
}
