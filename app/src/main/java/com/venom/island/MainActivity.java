package com.venom.island;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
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
        layout.addView(b);
        b.setOnClickListener(v->action.run());
    }

    private TextView label(String caption,int size) {
        TextView t=new TextView(this);
        t.setText(caption);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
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
        layout.setBackgroundColor(0xff141416);

        label("VENOM ISLAND",26);
        label("Настрой положение острова относительно камеры",14);

        int saved=getSharedPreferences("venom_settings",MODE_PRIVATE).getInt("height_dp",0);
        TextView amount=label("",16);
        final SeekBar height=new SeekBar(this);
        height.setMax(240);
        height.setProgress(Math.max(0,Math.min(240,saved+120)));
        height.setContentDescription("Высота острова — выше или ниже");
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

        label("Размер острова",17);
        int currentSize=getSharedPreferences("venom_settings",MODE_PRIVATE).getInt("size_percent",100);
        TextView sizeValue=label(currentSize+"%",16);
        final SeekBar size=new SeekBar(this);
        size.setMax(60); // 65% — 125%
        size.setProgress(Math.max(0,Math.min(60,currentSize-65)));
        size.setContentDescription("Размер острова в процентах");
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
            Toast.makeText(this,"Остров включён",Toast.LENGTH_SHORT).show();
        });
        button("Остановить остров",()->stopService(new Intent(this,IslandService.class)));

        android.widget.ScrollView scroll=new android.widget.ScrollView(this);
        scroll.addView(layout);
        setContentView(scroll);
    }
}
