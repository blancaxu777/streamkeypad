package com.limelight.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class RhythmTouchTrackerTest {
    public static void main(String[] args) {
        List<String> out=new ArrayList<>();
        RhythmTouchTracker tracker=new RhythmTouchTracker((code,down)->out.add(code+(down?"+":"-")));
        tracker.press(1,"left-A",29);
        tracker.press(4,"right-A",29);
        tracker.press(2,"J",38);
        tracker.release(1);
        if(tracker.held("left-A")||!tracker.held("right-A"))throw new AssertionError("pad ownership");
        tracker.release(2);
        tracker.release(4);
        tracker.press(6,"left-A",29);
        tracker.press(7,"right-A",29);
        tracker.clear();
        tracker.release(6);
        tracker.release(7);
        tracker.clear();
        if(!out.equals(Arrays.asList("29+","38+","38-","29-","29+","29-")))throw new AssertionError(out);
        System.out.println("PASS: duplicate binding stays down until last finger lifts; chord and cancellation.");
    }
}
