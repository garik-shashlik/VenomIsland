package com.venom.island;
import android.service.notification.*;import android.app.Notification;
public class MediaListener extends NotificationListenerService{
 public void onListenerConnected(){IslandService.ping();}
 public void onNotificationPosted(StatusBarNotification n){if(n==null||n.getPackageName().equals(getPackageName()))return;Notification a=n.getNotification();if(a==null||a.extras==null||Notification.CATEGORY_TRANSPORT.equals(a.category))return;CharSequence t=a.extras.getCharSequence(Notification.EXTRA_TITLE);if(t!=null)IslandService.notification(t.toString());}
 public void onListenerDisconnected(){IslandService.ping();}
}