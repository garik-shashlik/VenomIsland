package com.venom.island;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    LinearLayout layout;

    private void button(String text,Runnable action) {
        Button b=new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(0xfff4e9ec);
        b.setTextSize(14);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xff24181e,0xff100c10});
        bg.setCornerRadius(15*getResources().getDisplayMetrics().density);
        bg.setStroke(Math.max(1,(int)getResources().getDisplayMetrics().density),0xff8a253e);
        b.setBackground(bg);
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2);
        bp.setMargins(0,7,0,7);
        layout.addView(b,bp);
        b.setOnClickListener(v->action.run());
    }

    private TextView label(String caption,int size) {
        TextView t=new TextView(this);
        t.setText(caption);
        t.setTextSize(size);
        t.setTextColor(0xfff5e5e9);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setPadding(0,12,0,6);
        layout.addView(t);
        return t;
    }

    private void saveHeight(int offsetDp) {
        getSharedPreferences("venom_settings",MODE_PRIVATE).edit().putInt("height_dp",offsetDp).apply();
        if(IslandService.current!=null)IslandService.current.applyHeightSetting();
    }

    private void saveSize(int percent) {
        getSharedPreferences("venom_settings",MODE_PRIVATE).edit().putInt("size_percent",percent).apply();
        if(IslandService.current!=null)IslandService.current.applySizeSetting();
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(28,38,28,28);
        layout.setBackgroundColor(0xff0a080c);

        TextView header=label("G H O U L  I S L A N D",25);
        header.setTextColor(0xffe53656);
        header.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));
        label("赫子  •  KAGUNE INTERFACE",12).setTextColor(0xff88818a);
        label("ТВОЙ ГУЛЬ НАД КАМЕРОЙ",14);
        label("ВЫСОТА ОСТРОВА",17).setTextColor(0xffe53656);

        int saved=getSharedPreferences("venom_settings",MODE_PRIVATE).getInt("height_dp",0);
        TextView amount=label("",16);
        final SeekBar height=new SeekBar(this);
        height.setMax(240);
        height.setProgress(Math.max(0,Math.min(240,saved+120)));
        height.setContentDescription("Высота острова — выше или ниже");
        height.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffe53656));
        height.setThumbTintList(android.content.res.ColorStateList.valueOf(0xfff34868));
        layout.addView(height);
        LinearLayout marks=new LinearLayout(this);
        marks.setOrientation(LinearLayout.HORIZONTAL);
        TextView up=new TextView(this);up.setText("↑ Выше");up.setTextColor(0xfff04b55);
        TextView down=new TextView(this);down.setText("Ниже ↓");down.setTextColor(0xfff04b55);
        marks.addView(up,new LinearLayout.LayoutParams(0,-2,1));
        marks.addView(down);
        layout.addView(marks);

        final java.util.function.IntConsumer display=(position)->{
            int offset=position-120;
            String value=offset==0?"По центру (0 dp)":offset<0?"Выше на "+(-offset)+" dp":"Ниже на "+offset+" dp";
            amount.setText(value);
        };
        display.accept(height.getProgress());
        height.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onProgressChanged(SeekBar s,int progress,boolean user) {
                display.accept(progress);
                if(user)saveHeight(progress-120);
            }
            @Override public void onStartTrackingTouch(SeekBar s){}
            @Override public void onStopTrackingTouch(SeekBar s){}
        });
        button("Сбросить высоту",()->{height.setProgress(120);saveHeight(0);});

        label("РАЗМЕР КАГУНЕ",17).setTextColor(0xffe53656);
        int currentSize=getSharedPreferences("venom_settings",MODE_PRIVATE).getInt("size_percent",100);
        TextView sizeValue=label(currentSize+"%",16);
        final SeekBar size=new SeekBar(this);
        size.setMax(60); // 65% — 125%
        size.setProgress(Math.max(0,Math.min(60,currentSize-65)));
        size.setContentDescription("Размер острова в процентах");
        size.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffe53656));
        size.setThumbTintList(android.content.res.ColorStateList.valueOf(0xfff34868));
        layout.addView(size);
        LinearLayout sizes=new LinearLayout(this);
        sizes.setOrientation(LinearLayout.HORIZONTAL);
        TextView small=new TextView(this);small.setText("Меньше 65%");small.setTextColor(0xfff04b55);
        TextView large=new TextView(this);large.setText("125% Больше");large.setTextColor(0xfff04b55);
        sizes.addView(small,new LinearLayout.LayoutParams(0,-2,1));
        sizes.addView(large);
        layout.addView(sizes);
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onProgressChanged(SeekBar s,int progress,boolean user) {
                int value=progress+65;
                sizeValue.setText(value+"%");
                if(user)saveSize(value);
            }
            @Override public void onStartTrackingTouch(SeekBar s){}
            @Override public void onStopTrackingTouch(SeekBar s){}
        });
        button("Сбросить размер (100%)",()->{size.setProgress(35);saveSize(100);});


        label("РАЗРЕШЕНИЯ",17).setTextColor(0xffe53656);
        button("1. Разрешить поверх приложений",()->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
        button("2. Доступ к уведомлениям и музыке",()->startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")));
        button("3. Распознавание игр",()->startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        button("4. Остров поверх камеры (Спецвозможности)",()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        button("5. Запустить остров",()->{
            if(!Settings.canDrawOverlays(this)) {
                Toast.makeText(this,"Сначала разреши наложение",Toast.LENGTH_LONG).show();
                return;
            }
            startForegroundService(new Intent(this,IslandService.class));
            Toast.makeText(this,"GhoulIsland пробуждён",Toast.LENGTH_SHORT).show();
        });
        button("▶ ПРОВЕРИТЬ АНИМАЦИЮ",()->{
            IslandService running=IslandService.current;
            if(running==null){
                Toast.makeText(this,"Сначала запусти остров",Toast.LENGTH_SHORT).show();
            }else{
                running.openFor(2600);
            }
        });
        button("Остановить остров",()->stopService(new Intent(this,IslandService.class)));

        android.widget.ScrollView scroll=new android.widget.ScrollView(this);
        scroll.addView(layout);
        setContentView(scroll);
    }
}
