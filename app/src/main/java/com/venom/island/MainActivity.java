package com.venom.island;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;
import static android.view.ViewGroup.LayoutParams.*;

public final class MainActivity extends Activity {
    private static final int BG = 0xff0a090c, PANEL = 0xff16151a, INK = 0xfffaf7fa,
            MUTED = 0xffb3abb7, RED = 0xffed244c, PINK = 0xffff6681, EDGE = 0xff2b2830;
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private SharedPreferences prefs;
    private LinearLayout root;
    private TextView status, power, test, overlay, listener, camera, games, findPlayer;
    private final TextView[] tabs = new TextView[4];
    private SeekBar height, size;
    private PreviewStage preview;
    private Switch dismiss;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable sync = this::refresh;
    private int dp(float v) { return Math.round(v*getResources().getDisplayMetrics().density); }
    private LinearLayout.LayoutParams row(int w,int h) { return new LinearLayout.LayoutParams(w,h); }
    private LinearLayout.LayoutParams full(int gap) {
        LinearLayout.LayoutParams params = row(MATCH_PARENT,WRAP_CONTENT);
        params.topMargin = dp(gap);
        return params;
    }
    private LinearLayout.LayoutParams flex() { return new LinearLayout.LayoutParams(0,WRAP_CONTENT,1); }

    private GradientDrawable box(int background,int border,int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(background);
        shape.setCornerRadius(dp(radius));
        if (border != 0) shape.setStroke(Math.max(1,dp(.8f)),border);
        return shape;
    }

    private void ripple(View view,int bg,int stroke,int radius) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x35ffffff),box(bg,stroke,radius),
                box(Color.WHITE,0,radius)));
    }

    private TextView label(String caption,int size,int color) {
        TextView t = new TextView(this);
        t.setText(caption);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(MEDIUM);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setIncludeFontPadding(false);
        return t;
    }

    private TextView action(String caption,Runnable task) {
        TextView t = label(caption,14,INK);
        t.setMinHeight(dp(48));
        t.setGravity(Gravity.CENTER);
        ripple(t,PANEL,EDGE,16);
        t.setOnClickListener(v -> task.run());
        return t;
    }

    private LinearLayout line() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout section(String title) {
        TextView heading = label(title,18,INK);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(heading,full(24));
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setBackground(box(PANEL,EDGE,21));
        group.setPadding(dp(16),dp(8),dp(16),dp(8));
        root.addView(group,full(11));
        return group;
    }

    private void divider(LinearLayout panel) {
        View v = new View(this);
        v.setBackgroundColor(EDGE);
        panel.addView(v,row(MATCH_PARENT,Math.max(1,dp(.6f))));
    }

    private void note(String copy) {
        TextView hint = label(copy,12,MUTED);
        hint.setTypeface(Typeface.DEFAULT);
        hint.setLineSpacing(dp(3),1);
        hint.setPadding(dp(4),0,dp(4),0);
        root.addView(hint,full(9));
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("venom_settings",MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(BG);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18),dp(18),dp(18),dp(38));
        scroll.addView(root);
        setContentView(scroll);
        LinearLayout header = line();
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.island_status);
        logo.setColorFilter(RED);
        header.addView(logo,row(dp(30),dp(30)));
        TextView brand = label("GhoulIsland",25,INK);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        brand.setLetterSpacing(-.04f);
        brand.setPadding(dp(9),0,0,0);
        header.addView(brand,flex());
        status = label("",11,MUTED);
        status.setPadding(dp(11),dp(7),dp(11),dp(7));
        header.addView(status);
        root.addView(header,full(0));

        preview = new PreviewStage(this);
        LinearLayout.LayoutParams hero = full(18);
        hero.height = dp(181);
        root.addView(preview,hero);
        LinearLayout modes = line();
        modes.setPadding(dp(4),dp(4),dp(4),dp(4));
        modes.setBackground(box(PANEL,EDGE,16));
        String[] names = {"Фото","Плеер","Чат","Заряд"};
        for (int i=0;i<tabs.length;i++) {
            final int mode = i;
            TextView t = action(names[i], () -> { select(mode); preview.select(mode); });
            t.setTextSize(13);
            t.setMinHeight(dp(40));
            modes.addView(t,flex());
            tabs[i] = t;
        }
        select(0);
        root.addView(modes,full(10));
        LinearLayout actions = line();
        power = action("",this::toggleService);
        power.setMinHeight(dp(54));
        actions.addView(power,flex());
        test = action("Проверить",() -> {
            if (IslandService.current != null) IslandService.current.testAnimation();
        });
        test.setMinHeight(dp(54));
        ripple(test,RED,0,16);
        LinearLayout.LayoutParams second = flex();
        second.leftMargin = dp(10);
        actions.addView(test,second);
        root.addView(actions,full(14));
        note("Коснись капсулы или потяни её вниз. Свайп вверх свернёт карточку.");

        findPlayer = action("Найти плеер",this::findMusic);
        findPlayer.setTextColor(PINK);
        root.addView(findPlayer,full(10));

        LinearLayout shape = section("Положение и размер");
        height = slider(shape,"Высота","height_dp",-120,120,0,v -> {});
        divider(shape);
        size = slider(shape,"Масштаб","size_percent",65,125,100,preview::setPercent);
        divider(shape);
        TextView reset = action("Сбросить высоту и размер",() -> {
            height.setProgress(120);
            size.setProgress(35);
        });
        reset.setTextColor(PINK);
        ripple(reset,PANEL,0,10);
        shape.addView(reset,full(3));

        LinearLayout behavior = section("События");
        Switch messages = option(behavior,"Показывать уведомления","messages");
        divider(behavior);
        dismiss = option(behavior,"Убирать из шторки после показа","dismiss");
        dismiss.setEnabled(messages.isChecked());
        divider(behavior);
        option(behavior,"Подключение зарядки","charging");
        divider(behavior);
        option(behavior,"Вибрация при касании","haptics");
        note("Если баннер появляется дважды, отключи всплывающие баннеры в настройках нужного приложения. Сами уведомления оставь включёнными.");

        LinearLayout access = section("Доступы Android");
        overlay = permission(access,"Поверх приложений",this::overlaySettings);
        divider(access);
        listener = permission(access,"Уведомления и музыка",
                () -> open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        divider(access);
        camera = permission(access,"В области камеры",() -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        divider(access);
        games = permission(access,"Скрывать в играх",() -> open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        note("Для запуска достаточно разрешить показ поверх приложений. Остальные доступы включай по желанию.");
        TextView version = label("GHOUL ISLAND   /   4.1",10,0xff908592);
        version.setLetterSpacing(.15f);
        version.setGravity(Gravity.CENTER);
        root.addView(version,full(26));
    }

    private void select(int selected) {
        for (int i=0;i<tabs.length;i++) {
            boolean on = selected == i;
            ripple(tabs[i],on?0xff49202f:PANEL,on?0xff80233d:0,12);
            tabs[i].setTextColor(on?0xffffa4b4:MUTED);
            tabs[i].setSelected(on);
        }
    }

    private void save(String key,int value) {
        prefs.edit().putInt(key,value).apply();
        if (IslandService.current != null) IslandService.current.applySettings();
    }

    private SeekBar slider(LinearLayout panel,String title,String key,int min,int max,int start,IntConsumer change) {
        LinearLayout l = line();
        l.addView(label(title,15,INK),flex());
        TextView amount = label("",13,PINK);
        l.addView(amount);
        panel.addView(l,full(12));
        SeekBar s = new SeekBar(this);
        s.setMax(max-min);
        s.setProgress(Math.min(max,Math.max(min,prefs.getInt(key,start)))-min);
        s.setProgressTintList(ColorStateList.valueOf(RED));
        s.setThumbTintList(ColorStateList.valueOf(0xffff6681));
        s.setProgressBackgroundTintList(ColorStateList.valueOf(0xff443942));
        s.setPadding(dp(10),0,dp(10),0);
        panel.addView(s,row(MATCH_PARENT,dp(48)));
        IntConsumer display = n -> {
            String value = min>0 ? n+"%" : n==0 ? "0 dp" : (n<0?"↑ ":"↓ ")+Math.abs(n)+" dp";
            amount.setText(value);
            s.setContentDescription(title+", "+value);
            change.accept(n);
        };
        display.accept(s.getProgress()+min);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar,int progress,boolean user) {
                display.accept(progress+min);
                save(key,progress+min);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        return s;
    }

    private Switch option(LinearLayout panel,String title,String key) {
        Switch s = new Switch(this);
        s.setText(title);
        s.setTextColor(INK);
        s.setTextSize(14);
        s.setMinHeight(dp(54));
        s.setSwitchPadding(dp(12));
        s.setChecked(prefs.getBoolean(key,true));
        int[][] states = {{android.R.attr.state_checked},{}};
        s.setThumbTintList(new ColorStateList(states,new int[]{PINK,0xffbbb5bc}));
        s.setTrackTintList(new ColorStateList(states,new int[]{0xff94213b,0xff453d48}));
        s.setOnCheckedChangeListener((btn,on) -> {
            prefs.edit().putBoolean(key,on).apply();
            if (key.equals("messages")) dismiss.setEnabled(on);
        });
        panel.addView(s,full(0));
        return s;
    }

    private TextView permission(LinearLayout panel,String title,Runnable open) {
        LinearLayout l = line();
        l.setMinimumHeight(dp(54));
        l.setOnClickListener(v -> open.run());
        ripple(l,PANEL,0,9);
        l.addView(label(title,14,INK),flex());
        TextView indicator = label("",12,PINK);
        indicator.setPadding(dp(6),0,0,0);
        l.addView(indicator);
        panel.addView(l,full(0));
        return indicator;
    }

    private void mark(TextView t,boolean on) {
        t.setText(on?"Включено  ›":"Открыть  ›");
        t.setTextColor(on?0xff94d7bb:PINK);
    }

    private void refresh() {
        boolean allowed = Settings.canDrawOverlays(this);
        boolean active = IslandService.current != null;
        power.setText(active?"Остановить":allowed?"Запустить остров":"Разрешить поверх приложений");
        ripple(power,active?PANEL:RED,active?EDGE:0,16);
        test.setVisibility(active?View.VISIBLE:View.GONE);
        findPlayer.setVisibility(active?View.VISIBLE:View.GONE);
        status.setText(active?"Активен":"Выключен");
        status.setTextColor(active?0xff9aebc4:MUTED);
        status.setBackground(box(active?0xff142e26:PANEL,0,20));
        mark(overlay,allowed);
        mark(camera,VenomAccessibility.instance != null);
        NotificationManager nm = getSystemService(NotificationManager.class);
        boolean access = Build.VERSION.SDK_INT >= 27 ?
                nm.isNotificationListenerAccessGranted(new ComponentName(this,MediaListener.class))
                : MediaListener.connected;
        mark(listener,access);
        int mode = getSystemService(AppOpsManager.class).checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),getPackageName());
        mark(games,mode == AppOpsManager.MODE_ALLOWED);
    }

    private void findMusic() {
        IslandService service = IslandService.current;
        if (service == null) { refresh(); return; }
        ComponentName component = new ComponentName(this,MediaListener.class);
        if (!MediaListener.connected) {
            if (Build.VERSION.SDK_INT < 27 || !getSystemService(NotificationManager.class)
                    .isNotificationListenerAccessGranted(component)) {
                open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                return;
            }
            try { MediaListener.requestRebind(component); } catch (SecurityException ignored) { }
        }
        Toast.makeText(this,service.findPlayer(),Toast.LENGTH_LONG).show();
    }

    private void open(Intent intent) {
        try { startActivity(intent); }
        catch (ActivityNotFoundException e) {
            Toast.makeText(this,"Открой настройки Android вручную",Toast.LENGTH_SHORT).show();
        }
    }

    private void overlaySettings() {
        open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));
    }

    private void toggleService() {
        Intent service = new Intent(this,IslandService.class);
        if (IslandService.current != null) stopService(service);
        else if (!Settings.canDrawOverlays(this)) { overlaySettings(); return; }
        else startForegroundService(service);
        ui.removeCallbacks(sync);
        ui.postDelayed(sync,250);
        ui.postDelayed(sync,900);
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
        ui.postDelayed(sync,700);
    }

    @Override protected void onPause() {
        ui.removeCallbacks(sync);
        super.onPause();
    }
}
