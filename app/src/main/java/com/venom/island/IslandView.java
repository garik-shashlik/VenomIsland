package com.venom.island;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.PathInterpolator;
import java.io.InputStream;
import java.util.Locale;

import static com.venom.island.IslandMotion.*;
import static com.venom.island.IslandCard.*;

/** Shared rendering for the real overlay and the permission-free settings preview. */
final class IslandView extends View {
    private static final int RED = 0xffff395e, WHITE = 0xfffcf8fa, SOFT = 0xffb3abb6;
    private static final Typeface STRONG = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    private static final PathInterpolator OPEN = new PathInterpolator(.25f,.03f,.17f,1);
    private static final PathInterpolator CLOSE = new PathInterpolator(.32f,.08f,.32f,1);
    private static final float CX = W / 2;
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Path clip = new Path(), path = new Path();
    private final RectF rect = new RectF();
    private final Rect crop = new Rect();
    private final Shader surface = new LinearGradient(0,0,W,H,0xff1a131b,0xff060609,Shader.TileMode.CLAMP);
    private final Shader glow = new RadialGradient(20,-8,158,0x552d0009,0x00000000,Shader.TileMode.CLAMP);
    private final Shader rim = new LinearGradient(0,0,W,H,
            new int[]{0xffa92e49,0x35ffabba,0x29ffe5e9,0xff5d1227},
            new float[]{0,.35f,.72f,1}, Shader.TileMode.CLAMP);
    private final Shader ink = new LinearGradient(20,0,W-20,0,0xffaf0c33,0xffff5370,Shader.TileMode.CLAMP);
    private final Shader iris = new RadialGradient(0,0,12,0xa9d81035,0x00d81035,Shader.TileMode.CLAMP);
    private final Shader flare = new LinearGradient(-48,0,48,0,
            new int[]{0x00ffece9,0x35ffded9,0x00ffece9},null,Shader.TileMode.CLAMP);
    private final Shader shade = new LinearGradient(0,0,0,H,
            new int[]{0x45040008,0x1e000000,0x56050008},null,Shader.TileMode.CLAMP);

    private final boolean preview;
    private final float density;
    private static Bitmap artwork;
    private ValueAnimator motion, fade;
    private IslandCard previous;
    private float blend = 1;
    private long cachedTime = -1, cachedDuration = -1;
    private String timeText = "", totalText = "";
    private int pressedButton;
    private boolean running;
    float scaleFactor = 1, progress;
    boolean expanded;
    IslandCard card = new IslandCard(IDLE);
    Runnable geometryChanged, closed;
    interface DrawListener { void onDrawn(IslandCard card); }
    DrawListener onDrawn;

    IslandView(Context context, boolean preview) {
        super(context);
        this.preview = preview;
        density = getResources().getDisplayMetrics().density;
        if (artwork == null) {
            try (InputStream input = context.getAssets().open("kaneki_idle.webp")) {
                artwork = BitmapFactory.decodeStream(input);
            } catch (java.io.IOException ignored) { }
        }
        paint.setFilterBitmap(true);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    private void update(float value) {
        progress = clamp(value);
        if (geometryChanged != null) geometryChanged.run();
        invalidate();
    }

    void dragTo(float value) {
        if (motion != null) motion.cancel();
        update(value);
    }

    void expand(boolean open) {
        if (open == expanded && motion != null && motion.isRunning()) return;
        expanded = open;
        if (motion != null) motion.cancel();
        float end = open ? 1 : 0;
        float delta = Math.abs(end - progress);
        if (delta < .001f || !ValueAnimator.areAnimatorsEnabled()) {
            update(end);
            if (!open && closed != null) closed.run();
            return;
        }
        motion = ValueAnimator.ofFloat(progress,end);
        motion.setDuration(Math.max(100, Math.round((open ? 450 : 340) * Math.sqrt(delta))));
        motion.setInterpolator(open ? OPEN : CLOSE);
        motion.addUpdateListener(a -> {
            update((Float)a.getAnimatedValue());
            if (!expanded && progress == 0 && closed != null) closed.run();
        });
        motion.start();
    }

    void display(IslandCard next) {
        if (card == next) { invalidate(); return; }
        if (fade != null) fade.cancel();
        previous = progress > .6f && ValueAnimator.areAnimatorsEnabled() ? card : null;
        card = next;
        blend = previous == null ? 1 : 0;
        if (previous != null) {
            fade = ValueAnimator.ofFloat(0,1);
            fade.setDuration(190);
            fade.addUpdateListener(a -> {
                blend = (Float)a.getAnimatedValue();
                if (blend >= 1) previous = null;
                invalidate();
            });
            fade.start();
        }
        invalidate();
    }

    void reset(IslandCard next) {
        if (motion != null) motion.cancel();
        if (fade != null) fade.cancel();
        expanded = false;
        card = next;
        previous = null;
        pressedButton = 0;
        blend = 1;
        update(0);
    }

    void press(int button) { pressedButton = button; invalidate(); }

    @Override protected void onDetachedFromWindow() {
        running = false;
        if (motion != null) motion.cancel();
        if (fade != null) fade.cancel();
        previous = null;
        blend = 1;
        super.onDetachedFromWindow();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        running = visibility == VISIBLE;
        if (running) invalidate();
    }

    private void fill(int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(color);
    }

    private void shader(Shader shader) { fill(Color.WHITE); paint.setShader(shader); }
    private void line(int color, float weight) {
        fill(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(weight);
    }

    private void text(Canvas c, String str, float x, float y, float width, float size,
                      Typeface font, int color, Paint.Align align) {
        fill(color);
        paint.setTextSize(size);
        paint.setTypeface(font);
        paint.setTextAlign(align);
        String label = paint.measureText(str) <= width ? str :
                TextUtils.ellipsize(str,paint,width,TextUtils.TruncateAt.END).toString();
        c.drawText(label,x,y,paint);
    }

    @Override protected void onDraw(Canvas c) {
        float s = Math.min(density * scaleFactor, getWidth() / W);
        if (s <= 0) return;
        float w = width(progress), h = height(progress), r = radius(progress), x = CX - w/2;
        c.save();
        c.translate(getWidth()/2f - s*CX, preview ? (getHeight() - h*s) / 2 : 0);
        c.scale(s,s);
        clip.rewind();
        clip.addRoundRect(x,0,x+w,h,r,r,Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        fill(0xff040406);
        c.drawRect(x,0,x+w,h,paint);
        float visibility = contentAlpha(progress);
        if (progress < .54f) {
            float alpha = 1 - smooth(.06f,.54f,progress);
            c.saveLayerAlpha(x,0,x+w,h,Math.round(255*alpha));
            compact(c,h/2);
            c.restore();
        }
        if (visibility > 0) {
            c.save();
            // The final card is revealed by the growing mask. Its image never stretches.
            c.translate(0,(h-H)*.32f);
            c.scale(.93f+.07f*visibility,.93f+.07f*visibility,CX,H/2);
            if (previous != null) drawCard(c,previous,visibility*(1-blend));
            drawCard(c,card,visibility*blend);
            c.restore();
        }
        if (expanded && progress > .36f && progress < 1) {
            c.save();
            c.translate(mix(-60,W+64,(progress-.36f)/.64f),0);
            c.skew(-.28f,0);
            shader(flare);
            c.drawRect(-48,0,48,H,paint);
            c.restore();
        }
        c.restore();
        line(0xff39212a,.82f);
        if (progress > .04f) paint.setShader(rim);
        c.drawRoundRect(x+.5f,.5f,x+w-.5f,h-.5f,r-.5f,r-.5f,paint);
        c.restore();

        if (onDrawn != null && expanded && visibility * blend > .86f) onDrawn.onDrawn(card);
        if (running && isShown() && card.kind == MUSIC && card.playing) {
            // A stable clock drives the equalizer even after weeks of device uptime.
            postInvalidateDelayed(ValueAnimator.areAnimatorsEnabled() ? 33 : 500);
        }
    }

    private void compact(Canvas c, float cy) {
        if (card.kind == MUSIC) wave(c,CX-26,cy,card.playing);
        else {
            for (int i=0;i<3;i++) {
                float x = CX-32+i*5;
                line(i == 2 ? 0xfffd4763 : i == 1 ? 0xff99283e : 0xff53222e,1.8f);
                c.drawLine(x,cy+3.3f,x+3.1f,cy-3.3f,paint);
            }
        }
        c.save();
        c.translate(CX+26,cy);
        c.scale(1+progress*.65f,1+progress*.65f);
        shader(iris);
        c.drawCircle(0,0,12,paint);
        fill(0xff690d24);
        c.drawCircle(0,0,6,paint);
        fill(0xfffe153e);
        c.drawCircle(0,0,4.7f,paint);
        fill(0xff150309);
        c.drawCircle(0,-.7f,3.3f,paint);
        fill(0xfff72c4c);
        c.drawCircle(0,-.45f,1.12f,paint);
        fill(0xffffebeb);
        c.drawOval(1.9f,-2.8f,4.4f,-1.6f,paint);
        c.restore();
    }

    private void wave(Canvas c,float x,float y,boolean playing) {
        double seconds = SystemClock.uptimeMillis() * .001;
        for (int i=0; i<5; i++) {
            double pulse = Math.sin(seconds*7.5+i*1.6)*.55 + Math.sin(seconds*4.8+i*2.7)*.45;
            float a = playing && ValueAnimator.areAnimatorsEnabled() ?
                    1.4f + (float)(pulse+1)*1.8f : 1.2f;
            float px = x+(i-2)*4.2f;
            line(i == 2 ? 0xffff98a9 : RED,2.1f);
            c.drawLine(px,y-a,px,y+a,paint);
        }
    }

    private void drawCard(Canvas c, IslandCard data, float alpha) {
        if (alpha <= 0) return;
        if (alpha < .999f) c.saveLayerAlpha(0,0,W,H,Math.round(255*alpha));
        shader(surface);
        c.drawRect(0,0,W,H,paint);
        shader(glow);
        c.drawRect(0,0,W,H,paint);
        switch (data.kind) {
            case MESSAGE: message(c,data); break;
            case CHARGE: charge(c,data); break;
            case MUSIC: music(c,data); break;
            default:
                if (artwork != null) {
                    photo(c,artwork,0,0,W,H);
                    shader(shade);
                    c.drawRect(0,0,W,H,paint);
                } else compact(c,H/2);
        }
        if (alpha < .999f) c.restore();
    }

    private void photo(Canvas c,Bitmap image,float x,float y,float w,float h) {
        int iw=image.getWidth(), ih=image.getHeight();
        float ratio=Math.min(iw/w,ih/h);
        int cw=Math.round(w*ratio), ch=Math.round(h*ratio);
        crop.set((iw-cw)/2,(ih-ch)/2,(iw-cw)/2+cw,(ih-ch)/2+ch);
        rect.set(x,y,x+w,y+h);
        fill(Color.WHITE);
        c.drawBitmap(image,crop,rect,paint);
    }

    private void message(Canvas c,IslandCard data) {
        fill(RED);
        c.drawCircle(23,23,3.2f,paint);
        text(c,data.source,32,27,105,11.8f,STRONG,0xffff8195,Paint.Align.LEFT);
        text(c,"сейчас",W-20,27,90,11,STRONG,SOFT,Paint.Align.RIGHT);
        text(c,data.title,20,53,W-40,17,BOLD,WHITE,Paint.Align.LEFT);
        c.save();
        c.translate(20,62);
        data.body.draw(c);
        c.restore();
        fill(0x66e8dce2);
        c.drawRoundRect(CX-16,H-11,CX+16,H-8,2,2,paint);
    }

    private void charge(Canvas c,IslandCard data) {
        float a = data.level/100f * smooth(.35f,1,progress);
        rect.set(24,27,102,105);
        line(0xff392029,5);
        c.drawOval(rect,paint);
        line(RED,5);
        paint.setShader(ink);
        c.drawArc(rect,-90,360*a,false,paint);
        fill(WHITE);
        path.rewind();
        path.moveTo(67,45); path.lineTo(48,69); path.lineTo(61,69); path.lineTo(58,87);
        path.lineTo(78,61); path.lineTo(66,61); path.close();
        c.drawPath(path,paint);
        text(c,data.level+"%",124,73,158,35,BOLD,WHITE,Paint.Align.LEFT);
        text(c,data.level==100?"Заряжено":"Идёт зарядка",126,96,162,13,STRONG,
                0xffff8195,Paint.Align.LEFT);
    }

    private static String clock(long seconds) {
        return String.format(Locale.ROOT,"%d:%02d",seconds / 60,seconds % 60);
    }

    private void music(Canvas c,IslandCard data) {
        c.save();
        path.rewind();
        path.addRoundRect(16,12,64,60,12,12,Path.Direction.CW);
        c.clipPath(path);
        if (data.cover != null && !data.cover.isRecycled()) photo(c,data.cover,16,12,48,48);
        else {
            fill(0xff34091b); c.drawRect(16,12,64,60,paint);
            fill(0xffde1948); c.drawCircle(40,36,19,paint);
            line(0xff921036,1);
            for (int i=8;i<=16;i+=4) c.drawCircle(40,36,i,paint);
            fill(0xff160914); c.drawCircle(40,36,5,paint);
            fill(WHITE); c.drawCircle(40,36,1.5f,paint);
        }
        c.restore();
        text(c,data.title,76,35,173,14.4f,BOLD,WHITE,Paint.Align.LEFT);
        text(c,data.subtitle,76,52,174,11.6f,STRONG,SOFT,Paint.Align.LEFT);
        wave(c,W-31,37,data.playing);
        long elapsed = data.elapsed();
        float fraction = data.duration > 0 ? clamp((float)elapsed/data.duration) : 0;
        float to = mix(TRACK_LEFT,TRACK_RIGHT,fraction);
        float thickness = data.scrub >= 0 ? 2.8f : 1.55f;
        fill(0xff39333b);
        c.drawRoundRect(TRACK_LEFT,TRACK_Y-thickness,TRACK_RIGHT,TRACK_Y+thickness,3,3,paint);
        if (data.duration > 0) {
            shader(ink);
            c.drawRoundRect(TRACK_LEFT,TRACK_Y-thickness,to,TRACK_Y+thickness,3,3,paint);
            fill(WHITE);
            c.drawCircle(to,TRACK_Y,data.scrub>=0?5:3,paint);
        }
        if (elapsed/1000 != cachedTime) timeText = clock(cachedTime=elapsed/1000);
        if (data.duration/1000 != cachedDuration) {
            cachedDuration=data.duration/1000;
            totalText=data.duration>0 ? clock(cachedDuration) : "LIVE";
        }
        if (data.duration > 0 || data.updated > 0) {
            text(c,timeText,20,107,52,11.5f,STRONG,SOFT,Paint.Align.LEFT);
            text(c,totalText,W-20,107,52,11.5f,STRONG,SOFT,Paint.Align.RIGHT);
        }
        for (int i = 1; i <= 3; i++) {
            if (data.hasControl(i)) c.save();
            else c.saveLayerAlpha(0,0,W,H,65);
            c.translate(CX+(i-2)*GAP,BUTTON_Y);
            if (pressedButton == i) c.scale(.88f,.88f);
            if (i == 2) {
                fill(RED); c.drawCircle(0,0,18,paint);
                fill(WHITE);
                if (data.playing) {
                    c.drawRoundRect(-5.4f,-6.5f,-1.4f,6.5f,1.4f,1.4f,paint);
                    c.drawRoundRect(1.4f,-6.5f,5.4f,6.5f,1.4f,1.4f,paint);
                } else triangle(c,1);
            } else {
                if (i == 1) c.scale(-1,1);
                fill(WHITE);
                triangle(c,-1);
                c.drawRoundRect(5,-6.5f,7.5f,6.5f,1.2f,1.2f,paint);
            }
            c.restore();
        }
    }

    private void triangle(Canvas c, float offset) {
        path.rewind();
        path.moveTo(offset-5,-7); path.lineTo(offset+6,0); path.lineTo(offset-5,7); path.close();
        c.drawPath(path,paint);
    }
}
