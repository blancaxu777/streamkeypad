package com.limelight.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.drawable.ColorDrawable;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;
import com.limelight.R;

public final class RhythmOverlay extends FrameLayout {
    public interface Output { void key(int androidKey, boolean down); }
    public interface DragVisibility { void hideOtherOverlays(boolean hidden); }
    private static final int TEXT=0xffe9f1f5, DIM=0xffa5b2bf, EDGE=0xff364456, PANEL=0xe8121b25;
    private static final int BLUE=0xffb6d9fa, DARK_TEXT=0xff142f4c, BUTTON=0xff253446, RED=0xffffafa6;
    private static final int LIST=0, DETAIL=1, KEYBOARD=2;
    private static final int ICON_GEAR=0, ICON_BACK=1, ICON_CLOSE=2, ICON_PENCIL=3, ICON_DELETE=4, ICON_NEXT=5;
    private static final int HEADER_DP=40, ICON_DP=21;
    private final View video;
    private final DragVisibility dragVisibility;
    private final RhythmProfiles store;
    private final SharedPreferences languagePrefs;
    private Resources languageResources;
    private boolean chinese;
    private PopupWindow languagePopup;
    private final RhythmTouchTracker touches;
    private final PadCanvas padCanvas;
    private final Icon gear;
    private final LinearLayout panel;
    private final LinearLayout placementBar;
    private final ArrayList<Handle> handles=new ArrayList<>();
    private final int touchSlop;
    private final Rect hit=new Rect();
    private final int[] location=new int[2];
    private ScrollView scroll;
    private boolean open, managing, bindNew, placing, placementMoved;
    private int page=LIST, picked=KeyEvent.KEYCODE_UNKNOWN, detailScroll;
    private RhythmProfiles.Profile draft;
    private RhythmProfiles.Pad binding;
    private RhythmProfiles.Pad pending;
    private int finger=-1;
    private boolean pendingFromList, dragging, ownsEditStream;
    private float downX,downY,dragX,dragY,offsetX,offsetY;
    private final Runnable longPress=()->{ if(pending!=null&&finger!=-1&&!pendingFromList) startDrag(downX,downY); };

    private static final class Handle {
        final View view;
        final RhythmProfiles.Pad pad;
        Handle(View view,RhythmProfiles.Pad pad){this.view=view;this.pad=pad;}
    }

    public RhythmOverlay(Context context, View video, Output output, DragVisibility dragVisibility) {
        super(context);
        this.video=video;
        this.dragVisibility=dragVisibility;
        store=new RhythmProfiles(context);
        languagePrefs=context.getSharedPreferences("rhythm-interface",Context.MODE_PRIVATE);
        useLanguage("zh-CN".equals(languagePrefs.getString("language","en")));
        touches=new RhythmTouchTracker(output::key);
        touchSlop=ViewConfiguration.get(context).getScaledTouchSlop();
        setClipChildren(false); setClipToPadding(false);
        padCanvas=new PadCanvas(context);
        addView(padCanvas,new FrameLayout.LayoutParams(-1,-1));
        gear=new Icon(ICON_GEAR);
        gear.setBackground(background(0xdd101d2b,EDGE,10));
        gear.setOnClickListener(v->showPanel());
        FrameLayout.LayoutParams gp=new FrameLayout.LayoutParams(dp(39),dp(39),Gravity.TOP|Gravity.RIGHT);
        gp.topMargin=dp(12);gp.rightMargin=dp(12);
        addView(gear,gp);
        panel=new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(background(PANEL,EDGE,16));
        panel.setClipToOutline(true);
        panel.setClickable(true);
        panel.setElevation(dp(8));
        panel.setVisibility(GONE);
        addView(panel,new FrameLayout.LayoutParams(dp(340),-1,Gravity.RIGHT|Gravity.TOP));
        placementBar=row();placementBar.setPadding(dp(9),dp(5),dp(7),dp(5));
        placementBar.setBackground(background(0xe9152332,0x45adcdf0,11));
        placementBar.setElevation(dp(8));placementBar.setClickable(true);
        updateLanguageLabels();
        FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(-2,-2,Gravity.RIGHT|Gravity.TOP);
        pp.topMargin=dp(12);pp.rightMargin=dp(12);
        addView(placementBar,pp);placementBar.setVisibility(GONE);
    }

    private void useLanguage(boolean chinese) {
        this.chinese=chinese;
        Configuration config=new Configuration();
        config.setLocale(chinese?Locale.SIMPLIFIED_CHINESE:Locale.ENGLISH);
        languageResources=getContext().createConfigurationContext(config).getResources();
    }

    private String tr(int id,Object... args) {
        return args.length==0?languageResources.getString(id):languageResources.getString(id,args);
    }

    private String profileLabel(RhythmProfiles.Profile profile) {
        return "default-six".equals(profile.id)&&"默认六键".equals(profile.name)
                ?tr(R.string.rhythm_default_profile):profile.name;
    }

    private void updateLanguageLabels() {
        gear.setContentDescription(tr(R.string.rhythm_open));
        placementBar.removeAllViews();
        LinearLayout caption=new LinearLayout(getContext());caption.setOrientation(LinearLayout.VERTICAL);
        TextView label=title(tr(R.string.rhythm_place),11,TEXT);label.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        caption.addView(label,new LinearLayout.LayoutParams(-2,dp(15)));
        caption.addView(title(tr(R.string.rhythm_place_hint),9,DIM),new LinearLayout.LayoutParams(-2,dp(13)));
        placementBar.addView(caption);space(placementBar,10);
        placementBar.addView(button(tr(R.string.rhythm_place_done),true,this::finishPlacement),new LinearLayout.LayoutParams(-2,dp(28)));
    }

    private void dismissLanguageMenu() {
        if(languagePopup!=null)languagePopup.dismiss();
    }

    private void showLanguageMenu(View anchor) {
        dismissLanguageMenu();
        LinearLayout content=new LinearLayout(getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(7),dp(5),dp(7),dp(7));
        content.setBackground(background(0xff162332,0xff51687e,9));
        TextView label=title(tr(R.string.rhythm_language),10,DIM);
        label.setPadding(dp(5),0,0,0);
        content.addView(label,new LinearLayout.LayoutParams(-1,dp(20)));
        PopupWindow popup=new PopupWindow(content,dp(145),-2,true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setElevation(dp(8));
        popup.setOutsideTouchable(true);
        popup.setOnDismissListener(()->{if(languagePopup==popup)languagePopup=null;});
        for(boolean choice:new boolean[]{true,false}){
            String caption=choice?"简体中文":"English";
            boolean selected=choice==chinese;
            TextView entry=button(selected?caption+"    ✓":caption,selected,()->{
                popup.dismiss();
                if(choice==chinese)return;
                languagePrefs.edit().putString("language",choice?"zh-CN":"en").apply();
                useLanguage(choice);
                updateLanguageLabels();
                rebuild();
            });
            entry.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            entry.setSelected(selected);
            entry.setContentDescription(caption);
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(32));
            params.topMargin=dp(3);
            content.addView(entry,params);
        }
        languagePopup=popup;
        popup.showAsDropDown(anchor,0,dp(3),Gravity.RIGHT);
    }

    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable background(int fill,int stroke,float radius){
        GradientDrawable d=new GradientDrawable();
        d.setColor(fill);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(Math.max(1,dp(1)),stroke);
        return d;
    }
    private TextView title(String label,float size,int color){
        TextView v=new TextView(getContext());v.setText(label);v.setTextColor(color);v.setTextSize(size);
        v.setGravity(Gravity.CENTER_VERTICAL);v.setIncludeFontPadding(false);v.setSingleLine(true);
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return v;
    }
    private TextView button(String label,boolean primary,Runnable action){
        TextView v=title(label,11,primary?DARK_TEXT:TEXT);
        v.setPadding(dp(8),0,dp(8),0);v.setGravity(Gravity.CENTER);
        v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setMinHeight(dp(28));
        v.setBackground(background(primary?BLUE:BUTTON,primary?0:EDGE,7));
        v.setOnClickListener(w->action.run());
        return v;
    }
    private LinearLayout row(){
        LinearLayout l=new LinearLayout(getContext());l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    private LinearLayout.LayoutParams weight(){
        return new LinearLayout.LayoutParams(0,-1,1f);
    }
    private void space(LinearLayout l,int width){
        l.addView(new View(getContext()),new LinearLayout.LayoutParams(dp(width),1));
    }
    private void gap(LinearLayout l,int height){
        l.addView(new View(getContext()),new LinearLayout.LayoutParams(1,dp(height)));
    }
    private void line(LinearLayout l){
        View v=new View(getContext());v.setBackgroundColor(EDGE);
        l.addView(v,new LinearLayout.LayoutParams(-1,Math.max(1,dp(1))));
    }
    private void attachIcon(LinearLayout l,int type,String label,Runnable action){
        Icon icon=new Icon(type);icon.setContentDescription(label);
        if(action!=null)icon.setOnClickListener(v->action.run());
        else icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        l.addView(icon,new LinearLayout.LayoutParams(dp(29),-1));
    }
    private RhythmProfiles.Profile displayed(){return open&&draft!=null?draft:store.active();}
    private void toast(String message){Toast.makeText(getContext(),message,Toast.LENGTH_SHORT).show();}
    private boolean dirty(){return draft!=null&&!draft.matches(store.find(draft.id));}
    private void rememberScroll(){if(page==DETAIL&&scroll!=null)detailScroll=scroll.getScrollY();}

    private void showPanel(){
        releaseAll();open=true;placing=false;page=LIST;managing=false;draft=null;
        gear.setVisibility(INVISIBLE);rebuild();
    }
    private void closePanel(){
        dismissLanguageMenu();
        releaseAll();open=false;managing=false;draft=null;
        if(placing){placing=false;dragVisibility.hideOtherOverlays(false);}
        placementBar.setVisibility(GONE);panel.setVisibility(GONE);
        gear.setVisibility(VISIBLE);padCanvas.invalidate();
    }

    public void onStreamStopped(){closePanel();setVisibility(GONE);}

    private void startPlacement(){
        boolean any=false;
        for(RhythmProfiles.Pad p:draft.pads)if(p.placed()){any=true;break;}
        if(!any){toast(tr(R.string.rhythm_place_empty));return;}
        rememberScroll();releaseAll();placing=true;
        panel.setVisibility(INVISIBLE);gear.setVisibility(INVISIBLE);placementBar.setVisibility(VISIBLE);
        dragVisibility.hideOtherOverlays(true);padCanvas.invalidate();
    }
    private void finishPlacement(){
        if(!placing||dragging)return;
        placing=false;placementBar.setVisibility(GONE);dragVisibility.hideOtherOverlays(false);
        rebuild();
    }
    private void enter(RhythmProfiles.Profile p){
        releaseAll();draft=p.copy();page=DETAIL;detailScroll=0;managing=false;rebuild();
    }
    private void backToList(){
        releaseAll();draft=null;page=LIST;detailScroll=0;rebuild();
    }
    public boolean handleBack(){
        if(!open)return false;
        if(languagePopup!=null){dismissLanguageMenu();return true;}
        if(dragging||pending!=null){cancelEditTouch();return true;}
        if(placing){finishPlacement();return true;}
        if(page==KEYBOARD){page=DETAIL;binding=null;rebuild();return true;}
        if(page==DETAIL){
            if(!dirty()){backToList();return true;}
            new AlertDialog.Builder(getContext()).setTitle(tr(R.string.rhythm_save_question))
                    .setNeutralButton(tr(R.string.rhythm_keep_editing),null)
                    .setNegativeButton(tr(R.string.rhythm_discard),(d,w)->backToList())
                    .setPositiveButton(tr(R.string.rhythm_save),(d,w)->{store.save(draft);backToList();})
                    .show();
            return true;
        }
        closePanel();return true;
    }
    private void save(){
        if(dirty()){store.save(draft);toast(tr(R.string.rhythm_saved));}
        rememberScroll();rebuild();
    }
    private void restore(){
        if(draft!=null){rememberScroll();releaseAll();draft=store.find(draft.id).copy();rebuild();}
    }
    private void nameDialog(boolean creating){
        EditText input=new EditText(getContext());input.setSingleLine();input.setTextColor(TEXT);
        input.setHintTextColor(DIM);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)});
        input.setHint(creating?tr(R.string.rhythm_enter_new_name):tr(R.string.rhythm_enter_name));
        if(!creating){input.setText(profileLabel(draft));input.selectAll();}
        FrameLayout holder=new FrameLayout(getContext());
        holder.setPadding(dp(18),dp(6),dp(18),0);holder.addView(input,new FrameLayout.LayoutParams(-1,-2));
        AlertDialog d=new AlertDialog.Builder(getContext()).setTitle(creating?tr(R.string.rhythm_new_profile):tr(R.string.rhythm_rename))
                .setView(holder).setNegativeButton(tr(R.string.rhythm_cancel),null).setPositiveButton(tr(R.string.rhythm_confirm),null).create();
        d.setOnShowListener(z->{
            input.requestFocus();
            if(d.getWindow()!=null)d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                String name=input.getText().toString().trim();
                if(name.isEmpty()){input.setError(tr(R.string.rhythm_enter_name));return;}
                if(creating){store.values.add(new RhythmProfiles.Profile(name));store.persist();}
                else{rememberScroll();if(!name.equals(profileLabel(draft)))draft.name=name;}
                d.dismiss();rebuild();
            });
        });
        d.show();
    }
    private void removeProfile(RhythmProfiles.Profile p){
        if(store.values.size()==1){toast(tr(R.string.rhythm_keep_one));return;}
        String msg=tr(R.string.rhythm_delete_confirm,profileLabel(p));
        if(p.id.equals(store.activeId))msg+=" "+tr(R.string.rhythm_delete_active);
        new AlertDialog.Builder(getContext()).setTitle(tr(R.string.rhythm_delete_profile)).setMessage(msg)
                .setNegativeButton(tr(R.string.rhythm_cancel),null).setPositiveButton(tr(R.string.rhythm_delete),(d,w)->{
                    releaseAll();store.values.remove(p);
                    if(p.id.equals(store.activeId))store.activeId=store.values.get(0).id;
                    store.persist();rebuild();
                }).show();
    }

    private void sizePanel(){
        int available=Math.max(0,getWidth()-dp(24));
        if(available==0)return;
        int want=page==KEYBOARD?Math.max(dp(490),Math.round(getWidth()*.57f)):
                Math.max(dp(310),Math.round(getWidth()*.36f));
        int width=Math.min(available,Math.min(dp(page==KEYBOARD?640:440),want));
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)panel.getLayoutParams();
        if(lp.width!=width||lp.topMargin!=dp(12)){
            lp.width=width;lp.topMargin=dp(12);lp.bottomMargin=dp(12);lp.rightMargin=dp(12);
            panel.setLayoutParams(lp);
        }
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        super.onSizeChanged(w,h,ow,oh);releaseAll();sizePanel();
    }
    private void rebuild(){
        if(!open||dragging||placing)return;
        panel.removeAllViews();handles.clear();panel.setVisibility(VISIBLE);sizePanel();
        LinearLayout header=row();header.setPadding(dp(8),0,dp(9),0);
        if(page==LIST)attachIcon(header,ICON_GEAR,"",null);
        else attachIcon(header,ICON_BACK,page==DETAIL?tr(R.string.rhythm_back_list):tr(R.string.rhythm_back_detail),this::handleBack);
        TextView heading=title(page==LIST?tr(R.string.rhythm_profiles):page==DETAIL?profileLabel(draft):bindNew?tr(R.string.rhythm_add_key):tr(R.string.rhythm_rebind),14,TEXT);
        heading.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        if(page==DETAIL){
            heading.setMaxWidth(dp(130));
            header.addView(heading,new LinearLayout.LayoutParams(-2,-1));
            attachIcon(header,ICON_PENCIL,tr(R.string.rhythm_rename),()->nameDialog(false));
            header.addView(new View(getContext()),weight());
        }else header.addView(heading,weight());
        if(page==LIST){
            TextView language=button(chinese?"简中":"EN",false,()->{});
            language.setContentDescription(tr(R.string.rhythm_language));
            language.setTextColor(BLUE);
            language.setOnClickListener(this::showLanguageMenu);
            header.addView(language,new LinearLayout.LayoutParams(-2,dp(28)));
            space(header,4);
            attachIcon(header,ICON_CLOSE,tr(R.string.rhythm_close),this::closePanel);
        }
        else if(page==DETAIL&&dirty()){
            header.addView(button(tr(R.string.rhythm_restore),false,this::restore),new LinearLayout.LayoutParams(-2,dp(28)));
            space(header,5);header.addView(button(tr(R.string.rhythm_save),true,this::save),new LinearLayout.LayoutParams(-2,dp(28)));
        }
        panel.addView(header,new LinearLayout.LayoutParams(-1,dp(HEADER_DP)));line(panel);

        scroll=new ScrollView(getContext());scroll.setFillViewport(false);
        if(android.os.Build.VERSION.SDK_INT>=29){
            GradientDrawable thumb=background(0xff4e5965,0,5);thumb.setSize(dp(4),dp(16));
            scroll.setVerticalScrollbarThumbDrawable(thumb);
        }
        scroll.setScrollbarFadingEnabled(false);
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        LinearLayout body=new LinearLayout(getContext());body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(11),dp(9),dp(11),dp(10));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        if(page==LIST)buildList(body);
        else if(page==DETAIL){buildDetail(body);ScrollView current=scroll;current.post(()->current.scrollTo(0,detailScroll));}
        else buildKeyboard(body);
        padCanvas.invalidate();
    }

    private void buildList(LinearLayout body){
        LinearLayout actions=row();actions.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        if(!managing){actions.addView(button(tr(R.string.rhythm_new),false,()->nameDialog(true)));space(actions,10);}
        actions.addView(button(managing?tr(R.string.rhythm_done):tr(R.string.rhythm_manage),false,()->{managing=!managing;rebuild();}));
        body.addView(actions,new LinearLayout.LayoutParams(-1,dp(32)));gap(body,8);
        for(RhythmProfiles.Profile p:store.values){
            LinearLayout item=row();boolean active=p.id.equals(store.activeId);
            item.setBackground(background(active?0xdd20394d:0xcc25303d,active?0xff58758f:EDGE,13));
            LinearLayout schemeBody=row();
            TextView name=title(profileLabel(p),13,TEXT);name.setPadding(dp(12),0,0,0);
            schemeBody.addView(name,weight());
            attachIcon(schemeBody,ICON_NEXT,"",null);
            schemeBody.setContentDescription(profileLabel(p));
            name.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            schemeBody.setOnClickListener(v->enter(p));
            item.addView(schemeBody,weight());

            View divider=new View(getContext());
            divider.setBackgroundColor(0x50798b9d);
            item.addView(divider,new LinearLayout.LayoutParams(Math.max(1,dp(1)),-1));
            if(managing)attachIcon(item,ICON_DELETE,tr(R.string.rhythm_delete_named,profileLabel(p)),()->removeProfile(p));
            else{
                View radio=new RhythmControls.Radio(getContext(),active,tr(R.string.rhythm_enable_named,profileLabel(p)),()->{
                    if(!p.id.equals(store.activeId)){releaseAll();store.activeId=p.id;store.persist();rebuild();}
                });
                item.addView(radio,new LinearLayout.LayoutParams(dp(47),-1));
            }
            body.addView(item,new LinearLayout.LayoutParams(-1,dp(47)));gap(body,6);
        }
    }
    private void openKey(RhythmProfiles.Pad p){
        rememberScroll();releaseAll();bindNew=p==null;binding=p;picked=p==null?KeyEvent.KEYCODE_UNKNOWN:p.code;
        page=KEYBOARD;rebuild();
    }
    private void buildDetail(LinearLayout body){
        LinearLayout visibility=row();TextView label=title(tr(R.string.rhythm_show),12,TEXT);
        visibility.addView(label,weight());
        View toggle=new RhythmControls.Toggle(getContext(),draft.visible,tr(R.string.rhythm_show),()->{
            rememberScroll();draft.visible=!draft.visible;rebuild();
        });
        visibility.addView(toggle,new LinearLayout.LayoutParams(dp(46),dp(32)));
        body.addView(visibility,new LinearLayout.LayoutParams(-1,dp(35)));line(body);gap(body,5);
        LinearLayout top=row();top.addView(title(tr(R.string.rhythm_layout),13,TEXT),weight());
        top.addView(button(tr(R.string.rhythm_place),false,this::startPlacement),new LinearLayout.LayoutParams(-2,dp(28)));
        space(top,6);
        top.addView(button(tr(R.string.rhythm_add_key),true,()->openKey(null)),new LinearLayout.LayoutParams(-2,dp(28)));
        body.addView(top,new LinearLayout.LayoutParams(-1,dp(34)));
        if(overlaps()){TextView warn=title(tr(R.string.rhythm_overlap),11,0xffffd596);body.addView(warn,new LinearLayout.LayoutParams(-1,dp(23)));}
        if(draft.pads.isEmpty()){body.addView(title(tr(R.string.rhythm_no_keys),12,DIM),new LinearLayout.LayoutParams(-1,dp(38)));return;}
        for(RhythmProfiles.Pad p:draft.pads){
            LinearLayout item=row();item.setPadding(dp(4),0,dp(3),0);
            item.setBackground(background(0xff192531,EDGE,9));
            TextView handle=title("⠿",18,DIM);handle.setGravity(Gravity.CENTER);
            handle.setContentDescription(tr(R.string.rhythm_drag_named,keyLabel(p.code)));
            item.addView(handle,new LinearLayout.LayoutParams(dp(24),-1));
            handles.add(new Handle(handle,p));
            TextView rename=button(keyLabel(p.code),false,()->openKey(p));rename.setContentDescription(tr(R.string.rhythm_bind_named,keyLabel(p.code)));
            item.addView(rename,new LinearLayout.LayoutParams(dp(43),dp(27)));space(item,4);
            TextView state=title(p.placed()?"":tr(R.string.rhythm_unplaced),9,0xffffdb93);
            item.addView(state,weight());
            String[] sizes={tr(R.string.rhythm_small),tr(R.string.rhythm_medium),tr(R.string.rhythm_large)};
            int[] sizeDescriptions={R.string.rhythm_small_a11y,R.string.rhythm_medium_a11y,R.string.rhythm_large_a11y};
            LinearLayout segment=row();segment.setPadding(dp(2),dp(2),dp(2),dp(2));
            segment.setBackground(background(0xff121e2b,EDGE,7));
            for(int j=0;j<sizes.length;j++){
                final int size=j;
                View choice=new RhythmControls.Size(getContext(),sizes[j],j==p.size,
                        tr(sizeDescriptions[j],keyLabel(p.code)),()->{
                    rememberScroll();p.size=size;rebuild();
                });
                LinearLayout.LayoutParams box=new LinearLayout.LayoutParams(dp(27),-1);
                if(j>0)box.leftMargin=dp(1);
                segment.addView(choice,box);
            }
            item.addView(segment,new LinearLayout.LayoutParams(-2,dp(31)));space(item,3);
            TextView del=title("×",15,RED);del.setGravity(Gravity.CENTER);
            del.setContentDescription(tr(R.string.rhythm_remove_named,keyLabel(p.code)));
            del.setOnClickListener(v->{rememberScroll();draft.pads.remove(p);rebuild();});
            item.addView(del,new LinearLayout.LayoutParams(dp(24),-1));
            body.addView(item,new LinearLayout.LayoutParams(-1,dp(39)));gap(body,4);
        }
    }

    private static final class Key {
        final int code;final String label;final float weight;
        Key(int code,String label,float weight){this.code=code;this.label=label;this.weight=weight;}
    }
    private static Key k(int code,String label,float width){return new Key(code,label,width);}
    private static void letters(ArrayList<Key> row,String text){
        for(char c:text.toCharArray())row.add(k(KeyEvent.KEYCODE_A+c-'A',String.valueOf(c),1));
    }
    private static ArrayList<ArrayList<Key>> keyboardLayout(){
        ArrayList<ArrayList<Key>> all=new ArrayList<>();
        ArrayList<Key> r=new ArrayList<>();r.add(k(KeyEvent.KEYCODE_ESCAPE,"Esc",1));
        for(int i=0;i<12;i++)r.add(k(KeyEvent.KEYCODE_F1+i,"F"+(i+1),1));
        r.add(k(KeyEvent.KEYCODE_FORWARD_DEL,"Del",1));all.add(r);
        r=new ArrayList<>();r.add(k(KeyEvent.KEYCODE_GRAVE,"\u0060",1));
        for(int i=1;i<=10;i++)r.add(k(KeyEvent.KEYCODE_0+(i%10),""+(i%10),1));
        r.add(k(KeyEvent.KEYCODE_MINUS,"-",1));r.add(k(KeyEvent.KEYCODE_EQUALS,"=",1));
        r.add(k(KeyEvent.KEYCODE_DEL,"⌫",2));all.add(r);
        r=new ArrayList<>();r.add(k(KeyEvent.KEYCODE_TAB,"Tab",1.55f));letters(r,"QWERTYUIOP");
        r.add(k(KeyEvent.KEYCODE_LEFT_BRACKET,"[",1));r.add(k(KeyEvent.KEYCODE_RIGHT_BRACKET,"]",1));
        r.add(k(KeyEvent.KEYCODE_BACKSLASH,"\\",1.45f));all.add(r);
        r=new ArrayList<>();r.add(k(KeyEvent.KEYCODE_CAPS_LOCK,"Caps",1.8f));letters(r,"ASDFGHJKL");
        r.add(k(KeyEvent.KEYCODE_SEMICOLON,";",1));r.add(k(KeyEvent.KEYCODE_APOSTROPHE,"'",1));
        r.add(k(KeyEvent.KEYCODE_ENTER,"Enter",2.2f));all.add(r);
        r=new ArrayList<>();r.add(k(KeyEvent.KEYCODE_SHIFT_LEFT,"Shift",2.3f));letters(r,"ZXCVBNM");
        r.add(k(KeyEvent.KEYCODE_COMMA,",",1));r.add(k(KeyEvent.KEYCODE_PERIOD,".",1));
        r.add(k(KeyEvent.KEYCODE_SLASH,"/",1));r.add(k(KeyEvent.KEYCODE_SHIFT_RIGHT,"Shift",2.7f));all.add(r);
        r=new ArrayList<>();r.add(k(KeyEvent.KEYCODE_CTRL_LEFT,"Ctrl",1.3f));r.add(k(KeyEvent.KEYCODE_META_LEFT,"Win",1.15f));
        r.add(k(KeyEvent.KEYCODE_ALT_LEFT,"Alt",1.2f));r.add(k(KeyEvent.KEYCODE_SPACE,"Space",5.4f));
        r.add(k(KeyEvent.KEYCODE_ALT_RIGHT,"Alt",1.2f));r.add(k(KeyEvent.KEYCODE_CTRL_RIGHT,"Ctrl",1.3f));
        r.add(k(KeyEvent.KEYCODE_DPAD_LEFT,"←",1));r.add(k(KeyEvent.KEYCODE_DPAD_UP,"↑",1));r.add(k(KeyEvent.KEYCODE_DPAD_DOWN,"↓",1));r.add(k(KeyEvent.KEYCODE_DPAD_RIGHT,"→",1));
        all.add(r);return all;
    }
    private static final ArrayList<ArrayList<Key>> KEYBOARD_ROWS=keyboardLayout();
    private String keyLabel(int code){
        if(code==KeyEvent.KEYCODE_SPACE)return tr(R.string.rhythm_space);
        for(ArrayList<Key> r:KEYBOARD_ROWS)for(Key k:r)if(k.code==code)return k.label;
        return KeyEvent.keyCodeToString(code).replace("KEYCODE_","");
    }
    private void buildKeyboard(LinearLayout body){
        for(ArrayList<Key> keys:KEYBOARD_ROWS){
            LinearLayout band=row();
            for(Key key:keys){
                TextView b=button(key.code==KeyEvent.KEYCODE_SPACE?tr(R.string.rhythm_space):key.label,picked==key.code,()->{picked=key.code;rebuild();});
                b.setPadding(0,0,0,0);b.setTextSize(10);b.setSelected(picked==key.code);
                LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(32),key.weight);
                params.setMargins(dp(1),0,dp(1),0);band.addView(b,params);
            }
            body.addView(band,new LinearLayout.LayoutParams(-1,dp(34)));gap(body,3);
        }
        line(panel);
        LinearLayout footer=row();footer.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        footer.setPadding(dp(9),0,dp(11),0);
        TextView done=button(bindNew?tr(R.string.rhythm_add):tr(R.string.rhythm_confirm),true,()->{
            if(picked==KeyEvent.KEYCODE_UNKNOWN)return;
            if(bindNew)draft.pads.add(new RhythmProfiles.Pad(picked));
            else if(binding!=null)binding.code=picked;
            binding=null;page=DETAIL;rebuild();
        });
        done.setEnabled(picked!=KeyEvent.KEYCODE_UNKNOWN);done.setAlpha(done.isEnabled()?1f:.45f);
        footer.addView(done,new LinearLayout.LayoutParams(-2,dp(28)));
        panel.addView(footer,new LinearLayout.LayoutParams(-1,dp(40)));
    }

    private float cx(RhythmProfiles.Pad k){return video.getX()+k.x*video.getWidth();}
    private float cy(RhythmProfiles.Pad k){return video.getY()+k.y*video.getHeight();}
    private float radius(RhythmProfiles.Pad k){
        float[] fractions={.024f,.0335f,.043f};
        return Math.max(1,Math.min(dp(64),Math.min(fractions[k.size]*video.getWidth(),video.getHeight()*.13f)));
    }
    private RhythmProfiles.Pad hitPad(float x,float y){
        RhythmProfiles.Pad best=null;float distance=Float.MAX_VALUE;
        for(RhythmProfiles.Pad k:displayed().pads)if(k.placed()){
            float dx=x-cx(k),dy=y-cy(k),dist=dx*dx+dy*dy,r=radius(k);
            if(dist<=r*r&&dist<distance){best=k;distance=dist;}
        }
        return best;
    }
    private boolean overlaps(){
        for(int i=0;i<draft.pads.size();i++){
            RhythmProfiles.Pad a=draft.pads.get(i);if(!a.placed())continue;
            for(int j=i+1;j<draft.pads.size();j++){
                RhythmProfiles.Pad b=draft.pads.get(j);if(!b.placed())continue;
                if(Math.hypot(cx(a)-cx(b),cy(a)-cy(b))<radius(a)+radius(b))return true;
            }
        }
        return false;
    }
    private void chooseDrag(RhythmProfiles.Pad key,MotionEvent e,boolean fromList){
        rememberScroll();ownsEditStream=true;pending=key;finger=e.getPointerId(0);
        downX=e.getX();downY=e.getY();pendingFromList=fromList;
        offsetX=fromList?0:downX-cx(key);offsetY=fromList?0:downY-cy(key);
        if(!fromList&&!placing)postDelayed(longPress,ViewConfiguration.getLongPressTimeout());
    }
    private void startDrag(float x,float y){
        if(pending==null)return;
        removeCallbacks(longPress);dragging=true;placementMoved=false;panel.setVisibility(INVISIBLE);
        if(placing)placementBar.setVisibility(INVISIBLE);
        else dragVisibility.hideOtherOverlays(true);
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);moveDrag(x,y);
    }
    private static float clamp(float v,float low,float high){return Math.max(low,Math.min(high,v));}
    private void moveDrag(float x,float y){
        float r=radius(pending);float vx=video.getX(),vy=video.getY(),w=video.getWidth(),h=video.getHeight();
        dragX=clamp(x-offsetX,vx+r,vx+w-r);dragY=clamp(y-offsetY,vy+r,vy+h-r);padCanvas.invalidate();
    }
    private void finishDrag(boolean save){
        removeCallbacks(longPress);
        if(save&&dragging&&(!placing||placementMoved)&&pending!=null&&video.getWidth()>0&&video.getHeight()>0){
            pending.x=(dragX-video.getX())/video.getWidth();pending.y=(dragY-video.getY())/video.getHeight();
        }
        boolean wasDragging=dragging;pending=null;finger=-1;dragging=false;
        if(wasDragging){
            if(placing)placementBar.setVisibility(VISIBLE);
            else{dragVisibility.hideOtherOverlays(false);if(open)rebuild();}
        }
        padCanvas.invalidate();
    }
    private void cancelEditTouch(){finishDrag(false);ownsEditStream=false;}
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            ownsEditStream=false;
            if(placing){
                int x=(int)e.getX(),y=(int)e.getY();
                placementBar.getHitRect(hit);
                if(placementBar.getVisibility()==VISIBLE&&hit.contains(x,y))
                    return super.dispatchTouchEvent(e)||open;
                RhythmProfiles.Pad k=hitPad(e.getX(),e.getY());
                if(k!=null){chooseDrag(k,e,false);startDrag(e.getX(),e.getY());}
                else ownsEditStream=true;
                return true;
            }
            if(open&&page==DETAIL){
                final float localX=e.getX(),localY=e.getY();
                panel.getHitRect(hit);
                boolean insidePanel=hit.contains((int)localX,(int)localY);
                if(insidePanel){
                    getLocationOnScreen(location);
                    int sx=(int)localX+location[0],sy=(int)localY+location[1];
                    for(Handle a:handles)if(a.view.getGlobalVisibleRect(hit)&&hit.contains(sx,sy)){
                        chooseDrag(a.pad,e,true);return true;
                    }
                }else{
                    RhythmProfiles.Pad k=hitPad(localX,localY);
                    if(k!=null)chooseDrag(k,e,false);
                    else ownsEditStream=true;
                    return true;
                }
            }
        }
        if(ownsEditStream){
            if(action==MotionEvent.ACTION_CANCEL){cancelEditTouch();return true;}
            if(pending!=null){
                int at=e.findPointerIndex(finger);
                if(at>=0){
                    float x=e.getX(at),y=e.getY(at);
                    if(action==MotionEvent.ACTION_MOVE){
                        if(dragging){
                            if(placing&&(Math.abs(x-downX)>dp(1)||Math.abs(y-downY)>dp(1)))placementMoved=true;
                            moveDrag(x,y);
                        }
                        else if(Math.hypot(x-downX,y-downY)>touchSlop){
                            if(pendingFromList)startDrag(x,y);
                            else{removeCallbacks(longPress);pending=null;}
                        }
                    }else if((action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP)
                            &&e.getActionIndex()==at){
                        if(dragging){
                            if(placing&&(Math.abs(x-downX)>dp(1)||Math.abs(y-downY)>dp(1)))placementMoved=true;
                            moveDrag(x,y);
                        }
                        finishDrag(true);
                    }
                }
            }
            if(action==MotionEvent.ACTION_UP)ownsEditStream=false;
            return true;
        }
        boolean handled=super.dispatchTouchEvent(e);
        return handled||open;
    }

    private final class PadCanvas extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        PadCanvas(Context context){super(context);paint.setTextAlign(Paint.Align.CENTER);}
        @Override public boolean onTouchEvent(MotionEvent e){
            if(open)return true;
            int a=e.getActionMasked(),i=e.getActionIndex(),pointer=e.getPointerId(i);
            if(a==MotionEvent.ACTION_DOWN){
                RhythmProfiles.Pad k=hitPad(e.getX(i),e.getY(i));
                if(k==null)return false;
                requestUnbufferedDispatch(e);
                if(k!=null)touches.press(pointer,k.id,k.code);
            }else if(a==MotionEvent.ACTION_POINTER_DOWN){
                RhythmProfiles.Pad k=hitPad(e.getX(i),e.getY(i));
                if(k!=null)touches.press(pointer,k.id,k.code);
            }else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP)touches.release(pointer);
            else if(a==MotionEvent.ACTION_CANCEL)touches.clear();
            invalidate();return true;
        }
        @Override protected void onDraw(Canvas c){
            if(video.getWidth()<=0||video.getHeight()<=0)return;
            RhythmProfiles.Profile p=displayed();
            if(open||p.visible){
                for(RhythmProfiles.Pad k:p.pads)if(k.placed()&&(!dragging||k!=pending))
                    paintPad(c,k,cx(k),cy(k),touches.held(k.id),dragging);
            }
            if(dragging&&pending!=null){
                paint.setColor(0x509ec8fb);paint.setStrokeWidth(dp(1));
                c.drawLine(video.getX(),dragY,video.getX()+video.getWidth(),dragY,paint);
                c.drawLine(dragX,video.getY(),dragX,video.getY()+video.getHeight(),paint);
                paintPad(c,pending,dragX,dragY,true,false);
            }
        }
        private void paintPad(Canvas c,RhythmProfiles.Pad p,float x,float y,boolean down,boolean muted){
            float r=radius(p);
            paint.setStyle(Paint.Style.FILL);paint.setColor(down?BLUE:muted?0x24091625:0x55091625);
            c.drawCircle(x,y,r,paint);
            paint.setColor(down?0xffe2f1ff:muted?0x55b3cde6:0xa0b3cde6);
            paint.setStrokeWidth(dp(down?2:1));paint.setStyle(Paint.Style.STROKE);c.drawCircle(x,y,r,paint);
            if(down&&dragging){paint.setColor(0x70b6d9fa);c.drawCircle(x,y,r+dp(5),paint);}
            paint.setStyle(Paint.Style.FILL);paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setColor(down?DARK_TEXT:muted?0x99e8f3ff:TEXT);
            paint.setTextSize(Math.min(dp(18),r*.75f));String label=keyLabel(p.code);
            if(paint.measureText(label)>r*1.65f)paint.setTextSize(paint.getTextSize()*r*1.65f/paint.measureText(label));
            c.drawText(label,x,y-(paint.ascent()+paint.descent())*.5f,paint);
        }
    }
    private final class Icon extends View {
        final int kind;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Icon(int kind){super(RhythmOverlay.this.getContext());this.kind=kind;}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            float s=dp(ICON_DP)/24f;
            c.save();c.translate((getWidth()-24*s)/2,(getHeight()-24*s)/2);c.scale(s,s);
            p.setColor(kind==ICON_DELETE?RED:kind==ICON_NEXT?DIM:TEXT);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            Path path=new Path();
            if(kind==ICON_GEAR){
                for(int i=0;i<48;i++){
                    float a=(float)Math.toRadians(-90+i*7.5),r=(i%6==1||i%6==2||i%6==3)?10:8.2f;
                    float x=12f+(float)Math.cos(a)*r,y=12f+(float)Math.sin(a)*r;
                    if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
                }
                path.close();c.drawPath(path,p);c.drawCircle(12,12,3.1f,p);
            }else if(kind==ICON_BACK){
                c.drawLine(5,12,20,12,p);path.moveTo(12,5);path.lineTo(5,12);path.lineTo(12,19);c.drawPath(path,p);
            }else if(kind==ICON_CLOSE){
                c.drawLine(6,6,18,18,p);c.drawLine(18,6,6,18,p);
            }else if(kind==ICON_PENCIL){
                path.moveTo(5,19);path.lineTo(6,15);path.lineTo(16,5);path.lineTo(20,9);path.lineTo(10,19);path.close();
                c.drawPath(path,p);c.drawLine(14,7,18,11,p);
            }else if(kind==ICON_NEXT){
                path.moveTo(10,7);path.lineTo(15,12);path.lineTo(10,17);c.drawPath(path,p);
            }else if(kind==ICON_DELETE){
                c.drawLine(4,7,20,7,p);c.drawLine(9,4,15,4,p);
                path.moveTo(6,7);path.lineTo(7,20);path.lineTo(17,20);path.lineTo(18,7);c.drawPath(path,p);
                c.drawLine(10,10,10,16,p);c.drawLine(14,10,14,16,p);
            }
            c.restore();
        }
    }
    public void releaseAll(){
        touches.clear();cancelEditTouch();padCanvas.invalidate();
    }
    @Override protected void onDetachedFromWindow(){releaseAll();super.onDetachedFromWindow();}
}
