package com.venom.island;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.hardware.input.InputManager;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.WindowManager.LayoutParams;
import static android.view.WindowManager.LayoutParams.*;
import static com.venom.island.IslandMotion.*;

/** Keep the drawing surface stationary. Only the small input surface follows the mask. */
final class FloatingIsland {
    private final Context context;
    private final SharedPreferences prefs;
    private WindowManager manager;
    private LayoutParams frame, hit;
    final IslandView view;
    final View input;
    float unit;

    FloatingIsland(Context context, SharedPreferences prefs) {
        this.context = context;
        this.prefs = prefs;
        view = new IslandView(context,false);
        input = new View(context);
        input.setContentDescription("GhoulIsland");
        view.geometryChanged = this::syncInput;
    }

    boolean attach() {
        detach();
        if (VenomAccessibility.instance != null && attachTo(VenomAccessibility.instance,true)) return true;
        return attachTo(context,false);
    }

    private boolean attachTo(Context host, boolean camera) {
        manager = host.getSystemService(WindowManager.class);
        int type = camera ? TYPE_ACCESSIBILITY_OVERLAY : TYPE_APPLICATION_OVERLAY;
        int flags = FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL;
        if (camera) flags |= FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS;
        frame = new LayoutParams(1,1,type,flags | FLAG_NOT_TOUCHABLE,PixelFormat.TRANSLUCENT);
        hit = new LayoutParams(1,1,type,flags,PixelFormat.TRANSLUCENT);
        frame.gravity = hit.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        if (camera && Build.VERSION.SDK_INT >= 28) {
            frame.layoutInDisplayCutoutMode = hit.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30 ?
                    LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS : LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        // On Android 12+, respect the system touch-through opacity limit outside the pill.
        if (!camera && Build.VERSION.SDK_INT >= 31) {
            frame.alpha = context.getSystemService(InputManager.class).getMaximumObscuringOpacityForTouch();
        }
        try {
            measure();
            manager.addView(view,frame);
            manager.addView(input,hit);
            return true;
        } catch (RuntimeException failure) {
            detach();
            return false;
        }
    }

    private void measure() {
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        float requested = Math.max(65,Math.min(125,prefs.getInt("size_percent",100))) / 100f;
        int available = Math.max(1,dm.widthPixels - Math.round(12*dm.density));
        frame.width = Math.min(available,(int)Math.ceil(requested*W*dm.density));
        unit = Math.min(requested*dm.density,frame.width/W);
        frame.height = (int)Math.ceil(H*unit);
        view.scaleFactor = unit / dm.density;
        int offset = prefs.getInt("height_dp",0);
        frame.y = Math.round((offset+(frame.type==TYPE_ACCESSIBILITY_OVERLAY ? 8 : 10))*dm.density);
        hit.y = frame.y;
        hit.width = Math.round(width(view.progress)*unit);
        hit.height = Math.round(height(view.progress)*unit);
    }

    void applySettings() {
        if (manager == null) return;
        measure();
        try {
            manager.updateViewLayout(view,frame);
            manager.updateViewLayout(input,hit);
            view.invalidate();
        } catch (IllegalArgumentException ignored) { }
    }

    private void syncInput() {
        if (manager == null || !input.isAttachedToWindow()) return;
        int w = Math.round(width(view.progress)*unit), h = Math.round(height(view.progress)*unit);
        if (hit.width == w && hit.height == h) return;
        hit.width = w;
        hit.height = h;
        manager.updateViewLayout(input,hit);
    }

    boolean visible() {
        return view.isAttachedToWindow() && input.isAttachedToWindow() && view.isShown()
                && input.isShown() && view.getWindowVisibility() == View.VISIBLE;
    }

    void hide(boolean hidden) {
        view.setVisibility(hidden ? View.GONE : View.VISIBLE);
        input.setVisibility(hidden ? View.GONE : View.VISIBLE);
    }

    void detach() {
        if (manager == null) return;
        try { manager.removeViewImmediate(input); } catch (IllegalArgumentException ignored) { }
        try { manager.removeViewImmediate(view); } catch (IllegalArgumentException ignored) { }
        manager = null;
    }
}
