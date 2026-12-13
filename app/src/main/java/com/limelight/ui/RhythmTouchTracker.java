package com.limelight.ui;

import java.util.HashMap;
import java.util.Map;

final class RhythmTouchTracker {
    interface Output { void key(int code, boolean down); }
    private static final class Press {
        final String pad;
        final int code;
        Press(String pad,int code){this.pad=pad;this.code=code;}
    }
    private final HashMap<Integer,Press> pointers=new HashMap<>();
    private final HashMap<Integer,Integer> keyCounts=new HashMap<>();
    private final Output output;
    RhythmTouchTracker(Output output){this.output=output;}
    void press(int pointer,String pad,int code){
        if(pointers.containsKey(pointer))return;
        pointers.put(pointer,new Press(pad,code));
        Integer n=keyCounts.get(code);
        keyCounts.put(code,n==null?1:n+1);
        if(n==null)output.key(code,true);
    }
    void release(int pointer){
        Press removed=pointers.remove(pointer);
        if(removed==null)return;
        int n=keyCounts.get(removed.code);
        if(n==1){keyCounts.remove(removed.code);output.key(removed.code,false);}
        else keyCounts.put(removed.code,n-1);
    }
    boolean held(String pad){
        for(Press p:pointers.values())if(p.pad.equals(pad))return true;
        return false;
    }
    void clear(){
        pointers.clear();
        for(Map.Entry<Integer,Integer> key:keyCounts.entrySet())output.key(key.getKey(),false);
        keyCounts.clear();
    }
}
