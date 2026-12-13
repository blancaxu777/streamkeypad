package com.limelight.ui;

import java.util.Arrays;

final class RhythmKeys {
    interface Output { void key(int pad, boolean down); }
    private final int[] owners = new int[32];
    private final int[] counts;
    private final Output output;

    RhythmKeys(int pads, Output output) {
        this.output = output;
        this.counts = new int[pads];
        Arrays.fill(owners, -1);
    }

    void press(int pointer, int pad) {
        if (pointer < 0 || pointer >= owners.length || pad < 0 || pad >= counts.length || owners[pointer] != -1)
            return;
        owners[pointer] = pad;
        if (++counts[pad] == 1) output.key(pad, true);
    }

    void release(int pointer) {
        if (pointer < 0 || pointer >= owners.length || owners[pointer] < 0) return;
        int pad = owners[pointer];
        owners[pointer] = -1;
        if (--counts[pad] == 0) output.key(pad, false);
    }

    boolean isHeld(int pad) { return counts[pad] != 0; }

    void clear() {
        Arrays.fill(owners, -1);
        for (int i = 0; i < counts.length; ++i) {
            if (counts[i] != 0) {
                counts[i] = 0;
                output.key(i, false);
            }
        }
    }
}
