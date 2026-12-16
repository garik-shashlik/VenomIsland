package com.venom.island;

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static android.media.session.PlaybackState.*;

/** All updates run on the main thread. The observer set and the displayed track are independent. */
final class MusicSource {
    interface Listener { void changed(IslandCard song, boolean started); }
    private final Context context;
    private final MediaSessionManager manager;
    private final ComponentName component;
    private final Handler main;
    private final Listener listener;
    private final Map<String,MusicNotice> notices = new LinkedHashMap<>();
    private final Map<MediaSession.Token,Watch> watches = new LinkedHashMap<>();
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = this::reconcile;
    private boolean registered, stopped;
    private MediaController controller;
    private MusicNotice notice;
    private IslandCard track;
    private final Runnable evaluate = this::select;

    MusicSource(Context context, Handler main, Listener listener) {
        this.context = context;
        this.main = main;
        this.listener = listener;
        manager = context.getSystemService(MediaSessionManager.class);
        component = new ComponentName(context, MediaListener.class);
    }

    private final class Watch extends MediaController.Callback {
        final MediaController player;
        Watch(MediaController player) { this.player = player; }
        @Override public void onPlaybackStateChanged(PlaybackState state) { schedule(); }
        @Override public void onMetadataChanged(MediaMetadata meta) { schedule(); }
        @Override public void onSessionDestroyed() {
            if (watches.get(player.getSessionToken()) != this) return;
            watches.remove(player.getSessionToken());
            release();
            notices.values().removeIf(n -> player.getSessionToken().equals(n.token));
            schedule();
        }
        void release() {
            try { player.unregisterCallback(this); } catch (RuntimeException ignored) { }
        }
    }

    private void schedule() {
        if (stopped) return;
        main.removeCallbacks(evaluate);
        main.post(evaluate);
    }

    // Restore players which posted their notification before the island started.
    void rescan() {
        if (stopped) return;
        notices.clear();
        for (MusicNotice item : MediaListener.currentPlayers()) notices.put(item.key,item);
        refresh();
    }

    void notification(String key, MusicNotice item) {
        if (stopped) return;
        if (item != null) notices.put(key,item);
        else if (notices.remove(key) == null) return;
        refresh();
    }

    void refresh() {
        if (stopped) return;
        if (!registered) {
            try {
                manager.addOnActiveSessionsChangedListener(sessions,component,main);
                registered = true;
            } catch (SecurityException unavailable) { }
        }
        List<MediaController> active = null;
        try { active = manager.getActiveSessions(component); }
        catch (SecurityException unavailable) { }
        reconcile(active);
    }

    private void reconcile(List<MediaController> active) {
        if (stopped) return;
        Map<MediaSession.Token,MediaController> next = new LinkedHashMap<>();
        if (active != null) for (MediaController player : active)
            next.put(player.getSessionToken(),player);
        // Some players publish a MediaStyle token before Android lists the session.
        for (MusicNotice n : notices.values()) {
            if (n.token == null || next.containsKey(n.token)) continue;
            try {
                Watch known = watches.get(n.token);
                MediaController player = known == null ? new MediaController(context,n.token) : known.player;
                if (n.pkg.equals(player.getPackageName())) next.put(n.token,player);
            } catch (RuntimeException invalidToken) { }
        }
        for (MediaSession.Token token : new ArrayList<>(watches.keySet())) {
            if (!next.containsKey(token)) watches.remove(token).release();
        }
        // Subscribe even when playback state is null, paused or buffering. Transitioning
        // to playing often changes only the state, not the list of active sessions.
        Map<MediaSession.Token,Watch> ordered = new LinkedHashMap<>();
        for (MediaController player : next.values()) {
            Watch watch = watches.get(player.getSessionToken());
            if (watch == null) {
                watch = new Watch(player);
                try { player.registerCallback(watch,main); }
                catch (RuntimeException expired) { continue; }
            }
            ordered.put(player.getSessionToken(),watch);
        }
        watches.clear();
        watches.putAll(ordered);
        main.removeCallbacks(evaluate);
        select();
    }

    private MusicNotice findNotice(MediaController player) {
        MusicNotice match = null;
        for (MusicNotice n : notices.values()) {
            if (!n.pkg.equals(player.getPackageName())) continue;
            if (player.getSessionToken().equals(n.token)) return n;
            if (n.token == null && (match == null || n.posted > match.posted)) match = n;
        }
        return match;
    }

    private static String first(String... values) {
        for (String value : values) if (value != null && !value.trim().isEmpty()) return value.trim();
        return "";
    }

    private static String field(MediaMetadata meta, String key) {
        return meta == null ? "" : meta.getString(key);
    }

    private static boolean current(MusicNotice n) {
        return n != null && (n.playing || (!n.explicitPause && n.ongoing));
    }

    private void select() {
        if (stopped) return;
        int best = 0;
        MediaController chosen = null;
        PlaybackState status = null;
        MusicNotice fallback = null;
        for (Watch watch : watches.values()) {
            MediaController player = watch.player;
            PlaybackState state = player.getPlaybackState();
            int s = state == null ? STATE_NONE : state.getState();
            MusicNotice n = findNotice(player);
            boolean same = controller != null && controller.getSessionToken().equals(player.getSessionToken());
            boolean pending = s == STATE_BUFFERING || s == STATE_CONNECTING || s == STATE_SKIPPING_TO_NEXT
                    || s == STATE_SKIPPING_TO_PREVIOUS || s == STATE_SKIPPING_TO_QUEUE_ITEM;
            boolean paused = s == STATE_PAUSED || (s == STATE_NONE && n != null && !current(n));
            boolean identified = n != null && !n.title.isEmpty();
            if ((paused || pending) && !identified && !same) {
                MediaMetadata meta = player.getMetadata();
                identified = !first(field(meta,MediaMetadata.METADATA_KEY_TITLE),
                        field(meta,MediaMetadata.METADATA_KEY_DISPLAY_TITLE)).isEmpty();
            }
            int score = MusicRules.priority(s == STATE_PLAYING,pending,paused,identified,same,
                    current(n) && s != STATE_ERROR && s != STATE_STOPPED);
            if (score > best) {
                best = score;
                chosen = player;
                status = state;
                fallback = n;
            }
        }
        // A notification can be the only interface a player offers. Do not mix
        // its action intents with a different app's controller.
        if (best < 6) for (MusicNotice n : notices.values()) {
            if (n.title.isEmpty() || (n.token != null && watches.containsKey(n.token))) continue;
            if (chosen != null && n.pkg.equals(chosen.getPackageName())) continue;
            int score = current(n) ? 5 : 2;
            if (score > best || (score == best && chosen == null && fallback != null
                    && n.posted > fallback.posted)) {
                best = score;
                chosen = null;
                status = null;
                fallback = n;
            }
        }
        if (best == 0) { clearTrack(); return; }
        publish(chosen,status,fallback);
    }

    private String label(String pkg) {
        if (MusicRules.LANE.equals(pkg)) return "Lane";
        try {
            return context.getPackageManager().getApplicationInfo(pkg,0)
                    .loadLabel(context.getPackageManager()).toString();
        } catch (Exception unknown) { return pkg; }
    }

    private void publish(MediaController selected, PlaybackState state, MusicNotice n) {
        String pkg = selected != null ? selected.getPackageName() : n.pkg;
        MediaMetadata meta = selected != null ? selected.getMetadata() : null;
        String title = first(field(meta,MediaMetadata.METADATA_KEY_TITLE),
                field(meta,MediaMetadata.METADATA_KEY_DISPLAY_TITLE),n == null ? "" : n.title,"Музыка");
        String artist = first(field(meta,MediaMetadata.METADATA_KEY_ARTIST),
                field(meta,MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE),
                field(meta,MediaMetadata.METADATA_KEY_ALBUM_ARTIST),n == null ? "" : n.artist);
        boolean samePlayer = controller != null && selected != null
                ? controller.getSessionToken().equals(selected.getSessionToken())
                : notice != null && n != null && notice.key.equals(n.key);
        boolean wasPlaying = samePlayer && track != null && track.playing;
        String app = samePlayer && track != null ? track.source : label(pkg);
        if (artist.isEmpty()) artist = app;
        if (!samePlayer || track == null || !title.equals(track.title) || !artist.equals(track.subtitle))
            track = new IslandCard(IslandCard.MUSIC);
        controller = selected;
        notice = n;
        track.title = title;
        track.subtitle = artist;
        track.source = app;
        track.playing = state == null || state.getState() == STATE_NONE ? current(n)
                : state.getState() == STATE_PLAYING;
        track.canSeek = state != null && (state.getActions() & ACTION_SEEK_TO) != 0;
        track.position = state == null ? 0 : Math.max(0,state.getPosition());
        track.updated = state == null ? 0 : state.getLastPositionUpdateTime();
        track.speed = state == null ? 0 : state.getPlaybackSpeed();
        track.duration = meta == null ? 0 : Math.max(0,meta.getLong(MediaMetadata.METADATA_KEY_DURATION));
        track.cover = null;
        if (meta != null) {
            track.cover = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (track.cover == null) track.cover = meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (track.cover == null) track.cover = meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        }
        if (track.cover == null && n != null) track.cover = n.artwork;
        track.controls = selected != null ? 7 : ((n.previous != null ? 1 : 0)
                | (n.toggle != null ? 2 : 0) | (n.next != null ? 4 : 0));
        listener.changed(track,track.playing && !wasPlaying);
    }

    void transport(int command) {
        if (track == null) return;
        if (controller == null) {
            if (notice != null) notice.transport(command);
            return;
        }
        MediaController.TransportControls controls = controller.getTransportControls();
        if (command == 1) controls.skipToPrevious();
        else if (command == 3) controls.skipToNext();
        else if (track.playing) controls.pause();
        else controls.play();
    }

    void seek(long ms) {
        if (controller == null || track == null || !track.canSeek) return;
        controller.getTransportControls().seekTo(ms);
        track.position = ms;
        track.updated = android.os.SystemClock.elapsedRealtime();
    }

    private void clearTrack() {
        controller = null;
        notice = null;
        if (track != null) {
            track = null;
            listener.changed(null,false);
        }
    }

    void disconnect() {
        if (registered) {
            try { manager.removeOnActiveSessionsChangedListener(sessions); }
            catch (RuntimeException ignored) { }
            registered = false;
        }
        main.removeCallbacks(evaluate);
        for (Watch watch : watches.values()) watch.release();
        watches.clear();
        notices.clear();
        clearTrack();
    }

    void stop() { stopped = true; disconnect(); }
}
