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
        if (Build.VERSION.SDK_INT >= 34 && !n.isClearable()) return;

        // Only normal user messages: keep call alerts, alarms, security and system events untouched.
        String category = n.category;
        if (!Notification.CATEGORY_MESSAGE.equals(category)
                && !Notification.CATEGORY_EMAIL.equals(category)) return;

        CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        if (title == null || title.length() == 0) return;
        if (IslandService.current == null || IslandService.current.hidden) return;
        final String headline = title.toString();
        final String key = sbn.getKey();
        // Dismiss only if our overlay is running and actually accepted the event.
        boolean shown = IslandService.showMessage(headline);
        if (shown) {
            try { cancelNotification(key); } catch (SecurityException ignoredException) { }
        }
    }

    @Override public void onListenerDisconnected() { IslandService.ping(); }
}
