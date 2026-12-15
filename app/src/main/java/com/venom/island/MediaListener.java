package com.venom.island;

import android.app.Notification;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** GhoulIsland notification preview: messages and visible TikTok activity. */
public class MediaListener extends NotificationListenerService {
    @Override public void onListenerConnected() { IslandService.ping(); }

    private String clean(CharSequence text) {
        if (text == null) return "";
        return text.toString().replace('\n', ' ').replace('\r', ' ').trim();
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
        if (sbn == null || sbn.getPackageName().equals(getPackageName())) return;
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return;

        int ignored = Notification.FLAG_ONGOING_EVENT |
                Notification.FLAG_NO_CLEAR | Notification.FLAG_GROUP_SUMMARY;
        if ((n.flags & ignored) != 0 || !sbn.isClearable()) return;

        String category = n.category;
        String pkg = sbn.getPackageName();
        boolean tiktok = pkg.equals("com.zhiliaoapp.musically")
                || pkg.equals("com.ss.android.ugc.trill")
                || pkg.equals("com.ss.android.ugc.aweme");
        // TikTok commonly uses non-message notification categories for follows, comments and likes.
        if (!tiktok && !Notification.CATEGORY_MESSAGE.equals(category)
                && !Notification.CATEGORY_EMAIL.equals(category)) return;

        Bundle b=n.extras;
        String sender=clean(b.getCharSequence(Notification.EXTRA_TITLE));
        String body=clean(b.getCharSequence(Notification.EXTRA_BIG_TEXT));
        if(body.isEmpty())body=clean(b.getCharSequence(Notification.EXTRA_TEXT));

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
        // Never remove a message from Android unless its readable contents are available.
        if(body.isEmpty() || sender.isEmpty()) return;
        // Don't erase TikTok activity notifications: the user may want to revisit them.
        boolean shown=IslandService.showMessage(appLabel(sbn.getPackageName()),sender,body);
        if(shown && !tiktok) {
            try { cancelNotification(sbn.getKey()); }
            catch(SecurityException ignoredException) { }
        }
    }

    @Override public void onListenerDisconnected() { IslandService.ping(); }
}
