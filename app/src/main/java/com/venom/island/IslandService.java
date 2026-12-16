package com.venom.island;

import android.app.*;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.*;
import android.content.pm.ApplicationInfo;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.Toast;

import static com.venom.island.IslandMotion.*;
import static com.venom.island.IslandCard.*;

public final class IslandService extends Service {
    static IslandService current;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final IslandCard idle = new IslandCard(IDLE);
    private SharedPreferences prefs;
    private FloatingIsland overlay;
    private IslandView island;
    private MusicSource music;
    private IslandCard track;
    private NotificationTap messageTarget;
    private boolean hidden, touching, initialized, plugged, registered;
    private int level;
    private final Runnable collapse = () -> expand(false);

    @Override public void onCreate() {
        super.onCreate();
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return; }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("venom","Остров",NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this,"venom").setSmallIcon(R.drawable.island_status)
                .setContentTitle("GhoulIsland активен").setContentText("Открыть настройки")
                .setOngoing(true).setContentIntent(PendingIntent.getActivity(this,0,
                        new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT))
                .build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(9,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(9,n);

        prefs = getSharedPreferences("venom_settings",MODE_PRIVATE);
        overlay = new FloatingIsland(this,prefs);
        island = overlay.view;
        island.closed = this::restoreBase;
        overlay.input.setOnClickListener(v -> tap());
        overlay.input.setOnTouchListener(new Gestures());
        if (!overlay.attach()) { stopSelf(); return; }
        music = new MusicSource(this,ui,this::musicChanged);
        current = this;
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(events,filter);
        registered = true;
        music.rescan();
        ui.post(checkGames);
    }

    private boolean available() {
        return !hidden && overlay != null && overlay.visible()
                && getSystemService(PowerManager.class).isInteractive()
                && !getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    void applySettings() { if (overlay != null) overlay.applySettings(); }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        applySettings();
    }

    void migrateOverlay() {
        if (overlay == null) return;
        reset();
        if (!overlay.attach()) stopSelf();
    }

    void listenerChanged(boolean connected) {
        if (connected) music.rescan();
        else {
            music.disconnect();
            if (island.card.kind == MESSAGE) reset();
        }
    }

    void mediaNotice(String key, MusicNotice notice) {
        music.notification(key,notice);
    }

    String findPlayer() {
        music.rescan();
        if (track == null) return MediaListener.connected
                ? "Плеер не найден. Включи трек и проверь уведомление плеера в шторке."
                : "Ожидаю подключения к уведомлениям. Проверь доступ и повтори поиск.";
        if (available() && island.card.kind == MUSIC) openFor(5000);
        return track.source + " · " + track.title;
    }

    private void musicChanged(IslandCard song, boolean started) {
        if (current != this) return;
        track = song;
        if (island.card.kind == MESSAGE || island.card.kind == CHARGE) return;
        if (!island.expanded && island.progress > 0) return;
        island.display(track == null ? idle : track);
        if (started && !island.expanded && !touching) {
            // The first player can arrive before WindowManager attaches both views.
            island.postOnAnimation(() -> {
                if (current == this && track != null && track.playing && island.card == track
                        && !island.expanded && !touching && available()) openFor(3900);
            });
        }
    }

    void showMessage(String app, String sender, String text, NotificationTap target) {
        if (!available() || touching || !prefs.getBoolean("messages",true)) return;
        messageTarget = target;
        island.display(IslandCard.message(app,sender,text));
        openFor(5600);
    }

    void notificationRemoved(String key, long posted) {
        if (messageTarget == null || !messageTarget.key.equals(key)
                || messageTarget.posted != posted) return;
        messageTarget = null;
        if (island.card.kind == MESSAGE) expand(false);
    }

    private void restoreBase() {
        messageTarget = null;
        island.display(track == null ? idle : track);
    }

    private void reset() {
        ui.removeCallbacks(collapse);
        touching = false;
        messageTarget = null;
        if (track != null) track.scrub = -1;
        island.reset(track == null ? idle : track);
    }

    private void expand(boolean open) {
        ui.removeCallbacks(collapse);
        island.expand(open);
    }

    void testAnimation() {
        if (island.expanded) expand(false);
        else openFor(3000);
    }

    private void openFor(long time) {
        expand(true);
        ui.postDelayed(collapse,time);
    }

    private void tap() {
        if (island.card.kind != MESSAGE) {
            expand(!island.expanded);
            return;
        }
        // Consume once, even if a second tap arrives during the closing animation.
        NotificationTap action = messageTarget;
        messageTarget = null;
        if (island.expanded && action != null && available()) {
            NotificationTap.Result result = action.open(this);
            if (result == NotificationTap.Result.ORIGINAL) {
                MediaListener.dismissOpened(action);
            } else if (result == NotificationTap.Result.FAILED) {
                Toast.makeText(this,"Не удалось открыть приложение. Проверь шторку уведомлений.",
                        Toast.LENGTH_SHORT).show();
            }
        }
        expand(false);
    }

    private void feedback() {
        if (prefs.getBoolean("haptics",true)) overlay.input.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    private final class Gestures implements View.OnTouchListener {
        private float startX, startY, initial;
        private int control;
        private boolean open, dragging, seeking;
        private IslandCard pressed;

        @Override public boolean onTouch(View v,MotionEvent event) {
            float x = W/2 + (event.getX() - v.getWidth()/2f) / overlay.unit;
            float y = event.getY()/overlay.unit;
            float dx = (event.getRawX()-startX)/overlay.unit;
            float dy = (event.getRawY()-startY)/overlay.unit;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    touching = true;
                    ui.removeCallbacks(collapse);
                    startX = event.getRawX();
                    startY = event.getRawY();
                    initial = island.progress;
                    open = island.expanded;
                    pressed = island.card;
                    dragging = seeking = false;
                    control = 0;
                    if (open && initial > .94f && pressed.kind == MUSIC) {
                        control = button(x,y);
                        if (control != 0 && !pressed.hasControl(control)) control = -1;
                        island.press(control);
                        seeking = pressed.canSeek && pressed.duration > 0 && Math.abs(y-TRACK_Y) < 10
                                && x >= TRACK_LEFT-6 && x <= TRACK_RIGHT+6;
                        if (seeking) scrub(x);
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!touching) return true;
                    if (seeking) scrub(x);
                    else if (dragging || (Math.abs(dy) > 7 && Math.abs(dy) > Math.abs(dx))) {
                        if (!dragging) initial = island.progress;
                        dragging = true;
                        island.press(0);
                        island.dragTo(initial+dy/(H-SMALL_H));
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (!touching) return true;
                    touching = false;
                    island.press(0);
                    if (pressed.kind == MESSAGE && messageTarget == null) {
                        expand(false);
                    } else if (event.getActionMasked() == MotionEvent.ACTION_CANCEL || pressed != island.card) {
                        pressed.scrub = -1;
                        expand(open);
                    } else if (seeking) {
                        music.seek(Math.round(seekFraction(x)*pressed.duration));
                        pressed.scrub = -1;
                        island.invalidate();
                        feedback();
                    } else if (dragging || Math.abs(dy) > 16) {
                        boolean end = settle(open,dy,island.progress);
                        if (end != open) feedback();
                        expand(end);
                    } else if (Math.abs(dx) < 12 && Math.abs(dy) < 12) {
                        feedback();
                        if (control > 0 && control == button(x,y)) music.transport(control);
                        else if (control == 0) v.performClick();
                    }
                    if (island.expanded && (island.card.kind == MESSAGE || island.card.kind == CHARGE))
                        openFor(3500);
                    return true;
                default: return true;
            }
        }

        private void scrub(float x) { pressed.scrub = seekFraction(x); island.invalidate(); }
    }

    private final BroadcastReceiver events = new BroadcastReceiver() {
        @Override public void onReceive(Context c,Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) { reset(); return; }
            if (Intent.ACTION_USER_PRESENT.equals(intent.getAction())) { music.refresh(); return; }
            boolean next = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED,0) != 0;
            int scale = Math.max(1,intent.getIntExtra(BatteryManager.EXTRA_SCALE,100));
            level = Math.round(100*clamp(intent.getIntExtra(BatteryManager.EXTRA_LEVEL,0)/(float)scale));
            if (initialized && next && !plugged && !touching && available()
                    && island.card.kind != MESSAGE && prefs.getBoolean("charging",true)) {
                IslandCard charge = new IslandCard(CHARGE);
                charge.level = level;
                island.display(charge);
                openFor(3000);
            }
            if (!next && island.card.kind == CHARGE) expand(false);
            plugged = next;
            initialized = true;
        }
    };

    private long checkedAt;
    private final Runnable checkGames = new Runnable() {
        @Override public void run() {
            if (getSystemService(PowerManager.class).isInteractive()) {
                boolean game = foregroundGame();
                if (game != hidden) {
                    hidden = game;
                    if (hidden) reset();
                    overlay.hide(hidden);
                }
            }
            ui.postDelayed(this,1800);
        }
    };

    private boolean foregroundGame() {
        try {
            AppOpsManager op = getSystemService(AppOpsManager.class);
            if (op.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),
                    getPackageName()) != AppOpsManager.MODE_ALLOWED) return false;
            UsageStatsManager manager = getSystemService(UsageStatsManager.class);
            long now = System.currentTimeMillis();
            long since = checkedAt > 0 && checkedAt < now ? checkedAt : now-10000;
            checkedAt = now;
            UsageEvents events = manager.queryEvents(since,now);
            UsageEvents.Event event = new UsageEvents.Event();
            String pkg = null;
            while (events.hasNextEvent()) {
                events.getNextEvent(event);
                if (event.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) pkg = event.getPackageName();
            }
            if (pkg == null) return hidden;
            if (pkg.equals(getPackageName())) return false;
            return getPackageManager().getApplicationInfo(pkg,0).category == ApplicationInfo.CATEGORY_GAME;
        } catch (Exception ignored) { return false; }
    }

    @Override public int onStartCommand(Intent intent,int flags,int id) { return START_STICKY; }
    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onDestroy() {
        if (current == this) current = null;
        ui.removeCallbacksAndMessages(null);
        if (registered) unregisterReceiver(events);
        if (music != null) music.stop();
        if (overlay != null) overlay.detach();
        super.onDestroy();
    }
}
