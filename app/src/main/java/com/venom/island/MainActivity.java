package com.venom.island;
import android.app.*;import android.os.*;import android.content.*;import android.provider.Settings;import android.net.Uri;import android.widget.*;
public class MainActivity extends Activity {
 LinearLayout layout; void button(String text,Runnable action){Button b=new Button(this);b.setText(text);layout.addView(b);b.setOnClickListener(v->action.run());}
 public void onCreate(Bundle b){super.onCreate(b);layout=new LinearLayout(this);layout.setOrientation(1);layout.setPadding(35,65,35,25);layout.setBackgroundColor(0xff141416);TextView title=new TextView(this);title.setText("VENOM ISLAND\nNative Android overlay");title.setTextColor(-1);title.setTextSize(25);layout.addView(title);
 button("1. Разрешить поверх приложений",()->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
 button("2. Доступ к уведомлениям и музыке",()->startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")));
 button("3. Разрешить распознавание игр",()->startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
 button("4. Остров поверх камеры (Спецвозможности)",()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
 button("5. Запустить остров",()->{if(!Settings.canDrawOverlays(this)){Toast.makeText(this,"Сначала разреши наложение",1).show();return;}startForegroundService(new Intent(this,IslandService.class));Toast.makeText(this,"Остров включён",0).show();});
 button("Остановить остров",()->stopService(new Intent(this,IslandService.class)));
 setContentView(layout); }
}