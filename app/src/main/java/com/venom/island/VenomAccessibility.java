package com.venom.island;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.os.Handler;
import android.os.Looper;

/**
 * Optional top-layer renderer. Does not inspect, record or forward UI content.
 * Users must explicitly enable this service in Android Accessibility Settings.
 */
public class VenomAccessibility extends AccessibilityService {
    static VenomAccessibility instance;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        instance=this;
        main.post(()->{ if(IslandService.current!=null)IslandService.current.migrateOverlay(); });
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        // Intentionally unused: this service ONLY hosts the camera-area overlay.
    }
    @Override public void onInterrupt() {}
    @Override public void onDestroy() {
        instance=null;
        if(IslandService.current!=null)IslandService.current.migrateOverlay();
        super.onDestroy();
    }
}
