package com.venom.island;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.os.Build;

/** Show eligible messages briefly in the island, then dismiss their shade entry.
 * Heads-up banners may still appear briefly: a listener cannot preempt system display.
 */
public class MediaListener extends NotificationListenerService {
    @Override public void onListenerConnected() { IslandService.ping(); }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getPackageName().equals(getPackageName())) return;
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return;

        int ignored = Notification.FLAG_ONGOING_EVENT
                    | Notification.FLAG_NO_CLEAR | Notification.FLAG_GROUP_SUMMARY;
        if ((n.flags & ignored) != 0) return;
        if (!sbn.isClearable()) return;

        // Only normal user messages: keep call alerts, alarms, security and system events untouched.
        String category = n.category;
        if (!Notification.CATEGORY_MESSAGE.equals(category)
                && !Notification.CATEGORY_EMAIL.equals(category)) return;

        CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        if (title == null || title.length() == 0) return;
        if (IslandService.current == null || IslandService.current.hidden) return;
        String app = "Сообщение";
        try {
            CharSequence label = getPackageManager().getApplicationLabel(
                getPackageManager().getApplicationInfo(sbn.getPackageName(), 0));
            if (label != null) app = label.toString();
        } catch (Exception ignoredException) { }
        CharSequence body = n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (body == null || body.length() == 0) body = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        if (body == null || body.length() == 0) {
            CharSequence[] lines = n.extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (lines != null && lines.length > 0) body = lines[lines.length-1];
        }
        final String sender = title.toString();
        final String text = body == null || body.length() == 0 ? "Новое сообщение" : body.toString();
        final String appName = app;
        final String key = sbn.getKey();
        // Dismiss only if our overlay is running and actually accepted the event.
        boolean shown = IslandService.showMessage(appName, sender, text);
        if (shown) {
            try { cancelNotification(key); } catch (SecurityException ignoredException) { }
        }
    }

    @Override public void onListenerDisconnected() { IslandService.ping(); }
}
