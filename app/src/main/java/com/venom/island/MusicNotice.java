package com.venom.island;

import android.app.Notification;
import android.app.PendingIntent;
import android.graphics.Bitmap;
import android.media.session.MediaSession;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;
import static com.venom.island.MusicRules.*;

/** Minimal, in-memory information from an existing media notification. */
final class MusicNotice {
    final String key, pkg, title, artist;
    final MediaSession.Token token;
    final long posted;
    final Bitmap artwork;
    final PendingIntent previous, toggle, next;
    final boolean playing;
    final boolean explicitPause;
    final boolean ongoing;

    private MusicNotice(StatusBarNotification sbn, MediaSession.Token token, String title,
                        String artist, PendingIntent[] commands) {
        this.key = sbn.getKey();
        this.pkg = sbn.getPackageName();
        this.posted = sbn.getPostTime();
        this.token = token;
        this.title = title;
        this.artist = artist;
        artwork = sbn.getNotification().largeIcon;
        previous = commands[PREVIOUS];
        next = commands[NEXT];
        toggle = commands[PAUSE] != null ? commands[PAUSE] :
                commands[PLAY] != null ? commands[PLAY] : commands[TOGGLE];
        playing = commands[PAUSE] != null;
        explicitPause = commands[PLAY] != null && !playing;
        ongoing = sbn.isOngoing();
    }

    private static String text(Bundle extras, String key) {
        CharSequence value = extras.getCharSequence(key);
        if (value == null) return "";
        return value.subSequence(0,Math.min(256,value.length())).toString().replace('\n',' ').trim();
    }

    static MusicNotice read(StatusBarNotification sbn) {
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0
                || Notification.CATEGORY_CALL.equals(n.category)
                || Notification.CATEGORY_ALARM.equals(n.category)
                || Notification.CATEGORY_MESSAGE.equals(n.category)
                || Notification.CATEGORY_PROGRESS.equals(n.category)
                || Notification.CATEGORY_NAVIGATION.equals(n.category)) return null;
        try {
            Bundle b = n.extras;
            String pkg = sbn.getPackageName();
            String template = b.getString(Notification.EXTRA_TEMPLATE,"");
            boolean standard = Notification.CATEGORY_TRANSPORT.equals(n.category)
                    || b.containsKey(Notification.EXTRA_MEDIA_SESSION)
                    || (template != null && template.endsWith("MediaStyle"));
            boolean lane = LANE.equals(pkg) && sbn.isOngoing()
                    && !b.containsKey(Notification.EXTRA_PROGRESS) && !b.containsKey(Notification.EXTRA_PROGRESS_MAX);
            if (!standard && n.actions == null && !lane) return null;
            PendingIntent[] commands = new PendingIntent[6];
            if (n.actions != null) for (Notification.Action a : n.actions) {
                if (a == null || a.actionIntent == null) continue;
                int action = MusicRules.action(a.title);
                if (action > 0 && pkg.equals(a.actionIntent.getCreatorPackage()))
                    commands[action] = a.actionIntent;
            }
            String title = text(b,Notification.EXTRA_TITLE);
            if (title.isEmpty()) title = text(b,Notification.EXTRA_TITLE_BIG);
            boolean playback = commands[PLAY] != null || commands[PAUSE] != null || commands[TOGGLE] != null;
            boolean skip = commands[PREVIOUS] != null || commands[NEXT] != null;
            String artist = text(b,Notification.EXTRA_TEXT);
            if (artist.isEmpty()) artist = text(b,Notification.EXTRA_SUB_TEXT);
            boolean namedTrack = lane && !title.isEmpty() && !artist.isEmpty();
            if (!namedTrack && !MusicRules.media(pkg,standard,sbn.isOngoing(),!title.isEmpty(),playback,skip))
                return null;
            Object value = b.getParcelable(Notification.EXTRA_MEDIA_SESSION);
            MediaSession.Token token = value instanceof MediaSession.Token ? (MediaSession.Token)value : null;
            return new MusicNotice(sbn,token,title,artist,commands);
        } catch (RuntimeException invalidNotification) {
            return null;
        }
    }

    void transport(int command) {
        PendingIntent action = command == 1 ? previous : command == 2 ? toggle : next;
        if (action != null) {
            try { action.send(); } catch (PendingIntent.CanceledException ignored) { }
        }
    }
}
