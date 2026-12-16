package com.venom.island;

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import java.util.List;

/** Subscribe to metadata and playback changes instead of polling artwork every second. */
final class MusicSource {
    interface Listener { void changed(IslandCard song, boolean started); }
    private final MediaSessionManager manager;
    private final ComponentName component;
    private final Handler main;
    private final Listener listener;
    private MediaController controller;
    private IslandCard track;
    private boolean registered;
    private boolean stopped;
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = list -> select(list);
    private final MediaController.Callback callback = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState state) { refresh(); }
        @Override public void onMetadataChanged(MediaMetadata meta) { refresh(); }
        @Override public void onSessionDestroyed() { refresh(); }
    };

    MusicSource(Context context, Handler main, Listener listener) {
        this.main = main;
        this.listener = listener;
        manager = context.getSystemService(MediaSessionManager.class);
        component = new ComponentName(context, MediaListener.class);
    }

    void refresh() {
        if (stopped) return;
        try {
            if (!registered) {
                manager.addOnActiveSessionsChangedListener(sessions,component,main);
                registered = true;
            }
            select(manager.getActiveSessions(component));
        } catch (SecurityException e) { disconnect(); }
    }

    private void select(List<MediaController> list) {
        if (stopped) return;
        MediaController selected = null;
        PlaybackState status = null;
        if (list != null) for (MediaController candidate : list) {
            PlaybackState state = candidate.getPlaybackState();
            if (state == null) continue;
            if (state.getState() == PlaybackState.STATE_PLAYING) {
                selected = candidate;
                status = state;
                break;
            }
            if (controller != null && controller.getSessionToken().equals(candidate.getSessionToken())
                    && (state.getState() == PlaybackState.STATE_PAUSED
                        || state.getState() == PlaybackState.STATE_BUFFERING)) {
                selected = candidate;
                status = state;
            }
        }
        if (selected == null) { unbind(); return; }
        boolean same = controller != null && controller.getSessionToken().equals(selected.getSessionToken());
        boolean wasPlaying = same && track != null && track.playing;
        if (!same) {
            if (controller != null) controller.unregisterCallback(callback);
            controller = selected;
            controller.registerCallback(callback,main);
        }
        MediaMetadata meta = controller.getMetadata();
        String title = meta == null ? null : meta.getString(MediaMetadata.METADATA_KEY_TITLE);
        String artist = meta == null ? null : meta.getString(MediaMetadata.METADATA_KEY_ARTIST);
        if (title == null || title.trim().isEmpty()) title = "Музыка";
        if (artist == null || artist.trim().isEmpty()) artist = "Сейчас играет";
        if (!same || track == null || !title.equals(track.title) || !artist.equals(track.subtitle))
            track = new IslandCard(IslandCard.MUSIC);
        track.title = title;
        track.subtitle = artist;
        track.playing = status.getState() == PlaybackState.STATE_PLAYING;
        track.canSeek = (status.getActions() & PlaybackState.ACTION_SEEK_TO) != 0;
        track.position = Math.max(0,status.getPosition());
        track.updated = status.getLastPositionUpdateTime();
        track.speed = status.getPlaybackSpeed();
        track.duration = meta == null ? 0 : meta.getLong(MediaMetadata.METADATA_KEY_DURATION);
        track.cover = null;
        if (meta != null) {
            track.cover = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (track.cover == null) track.cover = meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (track.cover == null) track.cover = meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        }
        listener.changed(track, track.playing && !wasPlaying);
    }

    void transport(int command) {
        if (controller == null || track == null) return;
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

    private void unbind() {
        if (controller == null) return;
        controller.unregisterCallback(callback);
        controller = null;
        track = null;
        listener.changed(null,false);
    }

    void disconnect() {
        if (registered) {
            try { manager.removeOnActiveSessionsChangedListener(sessions); }
            catch (SecurityException ignored) { }
            registered = false;
        }
        unbind();
    }

    void stop() { stopped = true; disconnect(); }
}
