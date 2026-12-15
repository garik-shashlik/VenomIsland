package com.venom.island;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Only alert on real user-facing messages and calls.
 * Ongoing notifications (VPN, utilities, background processes) are ignored.
 */
public class MediaListener extends NotificationListenerService {
    @Override public void onListenerConnected() { IslandService.ping(); }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getPackageName().equals(getPackageName())) return;
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return;

        int ignored = Notification.FLAG_ONGOING_EVENT
                    | Notification.FLAG_NO_CLEAR
                    | Notification.FLAG_GROUP_SUMMARY;
        if ((n.flags & ignored) != 0) return;

        String category = n.category;
        if (!Notification.CATEGORY_MESSAGE.equals(category)
                && !Notification.CATEGORY_CALL.equals(category)
                && !Notification.CATEGORY_EMAIL.equals(category)) return;

        CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        if (title == null || title.length() == 0) return;

        // The music player itself is handled by MediaSessionManager.
        IslandService.notification(title.toString());
    }

    @Override public void onListenerDisconnected() { IslandService.ping(); }
}
