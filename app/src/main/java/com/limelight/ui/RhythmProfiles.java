package com.limelight.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.KeyEvent;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.UUID;

final class RhythmProfiles {
    static final class Pad {
        String id;
        int code;
        int size;
        float x;
        float y;
        Pad(String id, int code, int size, float x, float y) {
            this.id=id; this.code=code; this.size=size; this.x=x; this.y=y;
        }
        Pad(int code) { this(UUID.randomUUID().toString(),code,1,-1,-1); }
        boolean placed() { return x>=0 && y>=0; }
        Pad copy() { return new Pad(id,code,size,x,y); }
        JSONObject json() throws JSONException {
            return new JSONObject().put("id",id).put("code",code).put("size",size).put("x",x).put("y",y);
        }
    }
    static final class Profile {
        final String id;
        String name;
        boolean visible=true;
        final ArrayList<Pad> pads=new ArrayList<>();
        Profile(String name) { this(UUID.randomUUID().toString(),name); }
        Profile(String id,String name) { this.id=id; this.name=name; }
        Profile copy() {
            Profile p=new Profile(id,name);p.visible=visible;
            for(Pad k:pads)p.pads.add(k.copy());
            return p;
        }
        JSONObject json() throws JSONException {
            JSONArray a=new JSONArray();for(Pad k:pads)a.put(k.json());
            return new JSONObject().put("id",id).put("name",name).put("visible",visible).put("pads",a);
        }
        boolean matches(Profile p) {
            try {return p!=null&&json().toString().equals(p.json().toString());}
            catch(JSONException e){return false;}
        }
    }

    final ArrayList<Profile> values=new ArrayList<>();
    private final SharedPreferences prefs;
    String activeId;
    RhythmProfiles(Context context) {
        prefs=context.getSharedPreferences("rhythm-overlay",Context.MODE_PRIVATE);
        try {
            JSONObject root=new JSONObject(prefs.getString("profiles-v2","{}"));
            activeId=root.optString("active","");
            JSONArray profiles=root.optJSONArray("profiles");
            if(profiles!=null)for(int i=0;i<profiles.length();i++){
                JSONObject p=profiles.getJSONObject(i);
                Profile v=new Profile(p.getString("id"),p.getString("name"));
                v.visible=p.optBoolean("visible",true);
                JSONArray pads=p.getJSONArray("pads");
                for(int j=0;j<pads.length();j++){
                    JSONObject k=pads.getJSONObject(j);
                    v.pads.add(new Pad(k.getString("id"),k.getInt("code"),Math.min(2,Math.max(0,k.getInt("size"))),
                        (float)k.getDouble("x"),(float)k.getDouble("y")));
                }
                values.add(v);
            }
        } catch(JSONException e){values.clear();}
        if(values.isEmpty()){
            Profile p=new Profile("default-six","默认六键");
            int[] keys={KeyEvent.KEYCODE_A,KeyEvent.KEYCODE_S,KeyEvent.KEYCODE_D,KeyEvent.KEYCODE_J,KeyEvent.KEYCODE_K,KeyEvent.KEYCODE_L};
            for(int i=0;i<keys.length;i++){
                p.pads.add(new Pad("legacy-"+i,prefs.getInt("key"+i,keys[i]),1,
                        prefs.getFloat("x"+i,.16f+.136f*i),prefs.getFloat("y"+i,.82f)));
            }
            values.add(p);
        }
        if(find(activeId)==null)activeId=values.get(0).id;
        persist();
    }
    Profile find(String id) {
        for(Profile p:values)if(p.id.equals(id))return p;
        return null;
    }
    Profile active() {return find(activeId);}
    void save(Profile p) {
        int i=values.indexOf(find(p.id));
        if(i>=0)values.set(i,p.copy());
        persist();
    }
    void persist() {
        try {
            JSONArray result=new JSONArray();
            for(Profile p:values)result.put(p.json());
            prefs.edit().putString("profiles-v2",new JSONObject().put("active",activeId)
                    .put("profiles",result).toString()).apply();
        } catch(JSONException e){throw new IllegalStateException("Invalid rhythm layout",e);}
    }
}
