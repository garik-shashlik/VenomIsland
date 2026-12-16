package com.venom.island;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.service.notification.StatusBarNotification;

/** The action belongs to one version of a notification, never to the whole app. */
final class NotificationTap {
    enum Result { ORIGINAL, LAUNCHER, FAILED }

    final String key;
    final long posted;
    final boolean autoCancel;
    private final String pkg;
    private final boolean localProfile;
    private final PendingIntent target;

    NotificationTap(StatusBarNotification item) {
        key = item.getKey();
        posted = item.getPostTime();
        pkg = item.getPackageName();
        localProfile = Process.myUserHandle().equals(item.getUser());
        target = item.getNotification().contentIntent;
        autoCancel = (item.getNotification().flags & Notification.FLAG_AUTO_CANCEL) != 0;
    }

    boolean canCancel(StatusBarNotification item) {
        if (!autoCancel || target == null || item == null || !item.isClearable()
                || !key.equals(item.getKey()) || posted != item.getPostTime()) return false;
        Notification n = item.getNotification();
        return n != null && target.equals(n.contentIntent)
                && (n.flags & Notification.FLAG_AUTO_CANCEL) != 0
                && (n.flags & (Notification.FLAG_GROUP_SUMMARY | Notification.FLAG_ONGOING_EVENT
                    | Notification.FLAG_NO_CLEAR)) == 0;
    }

    // Only called synchronously from a tap on the visible, unlocked overlay.
    private static Bundle options() {
        if (Build.VERSION.SDK_INT < 34) return null;
        ActivityOptions options = ActivityOptions.makeBasic();
        // API 36 MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE, compiled with SDK 35.
        final int allowIfVisible = 4;
        options.setPendingIntentBackgroundActivityStartMode(Build.VERSION.SDK_INT >= 36
                ? allowIfVisible : ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
        return options.toBundle();
    }

    Result open(Context context) {
        if (target != null) {
            try {
                if (Build.VERSION.SDK_INT >= 34 && target.isActivity()) {
                    target.send(context,0,null,null,null,null,options());
                } else {
                    target.send();
                }
                return Result.ORIGINAL;
            } catch (PendingIntent.CanceledException | SecurityException unavailable) {
                // A notification can outlive its deep link. Keep it in the shade.
            }
        }
        // Never open the personal copy of an app for a work-profile notification.
        if (!localProfile) return Result.FAILED;
        PackageManager pm = context.getPackageManager();
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                context.startIntentSender(pm.getLaunchIntentSenderForPackage(pkg),
                        null,0,0,0,options());
            } else {
                Intent launch = pm.getLaunchIntentForPackage(pkg);
                if (launch == null) {
                    launch = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                            .setPackage(pkg);
                }
                context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
            return Result.LAUNCHER;
        } catch (IntentSender.SendIntentException | RuntimeException unavailable) {
            return Result.FAILED;
        }
    }
}
