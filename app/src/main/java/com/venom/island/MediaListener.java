package com.venom.island;

import android.app.Notification;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.ArrayList;
import java.util.List;

/** GhoulIsland notification preview: messages and visible TikTok activity. */
public class MediaListener extends NotificationListenerService {
    static boolean connected;
    private static MediaListener instance;

    static List<MusicNotice> currentPlayers() {
        List<MusicNotice> players = new ArrayList<>();
        if (instance == null || !connected) return players;
        try {
            StatusBarNotification[] all = instance.getActiveNotifications();
            if (all != null) for (StatusBarNotification item : all) {
                if (item == null || instance.getPackageName().equals(item.getPackageName())) continue;
                MusicNotice notice = MusicNotice.read(item);
                if (notice != null) players.add(notice);
            }
        } catch (RuntimeException disconnected) { }
        return players;
    }

    @Override public void onListenerConnected() {
        instance = this;
        connected = true;
        if (IslandService.current != null) IslandService.current.listenerChanged(true);
    }

    private String clean(CharSequence text) {
        if (text == null) return "";
        return text.subSequence(0, Math.min(1024, text.length())).toString().replace('\n', ' ').replace('\r', ' ').trim();
    }

    private String appLabel(String pkg) {
        if (pkg.equals("org.telegram.messenger") || pkg.equals("org.telegram.messenger.web")
            || pkg.equals("org.thunderdog.challegram")) return "Telegram";
        if (pkg.equals("com.zhiliaoapp.musically") || pkg.equals("com.ss.android.ugc.trill")
                || pkg.equals("com.ss.android.ugc.aweme")) return "TikTok";
        try {
            ApplicationInfo info=getPackageManager().getApplicationInfo(pkg,0);
            return clean(getPackageManager().getApplicationLabel(info));
        } catch (Exception e) { return pkg; }
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        IslandService service = IslandService.current;
        if (service == null || sbn == null || sbn.getPackageName().equals(getPackageName())) return;
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return;

        // Ongoing media arrives here before the ordinary message filters.
        MusicNotice notice = MusicNotice.read(sbn);
        service.mediaNotice(sbn.getKey(),notice);
        if (notice != null) return;

        int ignoredFlags = Notification.FLAG_ONGOING_EVENT |
                Notification.FLAG_NO_CLEAR | Notification.FLAG_GROUP_SUMMARY;
        if ((n.flags & ignoredFlags) != 0 || !sbn.isClearable()) return;

        String category = n.category;
        String pkg = sbn.getPackageName();
        // Many apps (TikTok included) classify direct messages, comments and
        // social alerts as null/STATUS rather than MESSAGE; read them by content.
        // Never intercept calls, alarms, navigation or media/ongoing services.
        if (Notification.CATEGORY_CALL.equals(category)
                || Notification.CATEGORY_ALARM.equals(category)
                || Notification.CATEGORY_TRANSPORT.equals(category)
                || Notification.CATEGORY_SERVICE.equals(category)
                || Notification.CATEGORY_NAVIGATION.equals(category)
                || Notification.CATEGORY_PROGRESS.equals(category)
                || Notification.CATEGORY_SYSTEM.equals(category)) return;

        Bundle b=n.extras;
        String sender=clean(b.getCharSequence(Notification.EXTRA_TITLE));
        String body=clean(b.getCharSequence(Notification.EXTRA_BIG_TEXT));
        if(body.isEmpty())body=clean(b.getCharSequence(Notification.EXTRA_TEXT));
        if(body.isEmpty()){
            CharSequence[] lines=b.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if(lines!=null)for(int index=lines.length-1;index>=0;index--){
                body=clean(lines[index]);if(!body.isEmpty())break;
            }
        }
        if(body.isEmpty())body=clean(b.getCharSequence(Notification.EXTRA_SUB_TEXT));

        if(body.isEmpty() && b.getParcelableArray(Notification.EXTRA_MESSAGES)!=null) {
            try {
                java.util.List<android.app.Notification.MessagingStyle.Message> messages =
                        android.app.Notification.MessagingStyle.Message.getMessagesFromBundleArray(
                        b.getParcelableArray(Notification.EXTRA_MESSAGES));
                if(messages!=null && !messages.isEmpty()){
                    android.app.Notification.MessagingStyle.Message last=messages.get(messages.size()-1);
                    body=clean(last.getText());
                    if(sender.isEmpty() && last.getSender()!=null) sender=clean(last.getSender());
                }
            }catch(Exception ignoredException){}
        }
        if (body.isEmpty()) return;
        String label = appLabel(pkg);
        service.showMessage(label, sender.isEmpty() ? label : sender, body, new NotificationTap(sbn));
    }

    static void dismissOpened(NotificationTap action) {
        MediaListener listener = instance;
        if (listener == null || !connected || !action.autoCancel) return;
        try {
            // A conversation can reuse its key for a new message while the finger is down.
            StatusBarNotification[] matches = listener.getActiveNotifications(new String[]{action.key});
            if (matches != null && matches.length == 1 && action.canCancel(matches[0]))
                listener.cancelNotification(action.key);
        } catch (RuntimeException disconnected) {
            // Leave Android in charge when notification access is unavailable.
        }
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        IslandService service = IslandService.current;
        if (service != null && sbn != null) {
            service.mediaNotice(sbn.getKey(),null);
            service.notificationRemoved(sbn.getKey(),sbn.getPostTime());
        }
    }

    @Override public void onDestroy() {
        if (instance == this) onListenerDisconnected();
        super.onDestroy();
    }

    @Override public void onListenerDisconnected() {
        if (instance != this) return;
        instance = null;
        connected = false;
        if (IslandService.current != null) IslandService.current.listenerChanged(false);
    }
}
