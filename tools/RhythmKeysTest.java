package com.limelight.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class RhythmKeysTest {
    public static void main(String[] args) {
        List<String> events = new ArrayList<>();
        RhythmKeys keys = new RhythmKeys(6, (pad, down) -> events.add(pad + (down ? "+" : "-")));
        keys.press(11, 0);
        keys.press(4, 3);
        keys.release(4);
        if (!keys.isHeld(0) || keys.isHeld(3)) throw new AssertionError("Chord/hold state");
        keys.press(9, 0);
        keys.release(11);
        if (!keys.isHeld(0)) throw new AssertionError("Same-pad reference counting");
        keys.press(1, 5);
        keys.clear();
        keys.release(9);
        keys.clear();
        keys.press(31, 1);
        keys.press(31, 2);
        keys.release(31);
        keys.press(32, 5);
        if (!events.equals(Arrays.asList("0+", "3+", "3-", "5+", "0-", "5-", "1+", "1-")))
            throw new AssertionError(events);
        System.out.println("PASS: chord, independent hold, shared pad, cancel, duplicate pointer.");
    }
}
