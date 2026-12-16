package com.venom.island;

import android.graphics.Bitmap;
import android.os.SystemClock;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import static com.venom.island.IslandMotion.*;

final class IslandCard {
    static final int IDLE = 0, MUSIC = 1, MESSAGE = 2, CHARGE = 3;
    final int kind;
    String title = "", subtitle = "", source = "";
    Bitmap cover;
    boolean playing, canSeek;
    int controls = 7;

    boolean hasControl(int button) { return (controls & (1 << (button-1))) != 0; }
    long position, updated, duration;
    float speed = 1, scrub = -1;
    int level;
    StaticLayout body;

    IslandCard(int kind) { this.kind = kind; }

    static IslandCard message(String app, String sender, String text) {
        IslandCard card = new IslandCard(MESSAGE);
        card.source = app;
        card.title = sender;
        card.subtitle = text;
        // The layout is cached per card, in the same logical coordinates as the canvas.
        TextPaint p = new TextPaint(TextPaint.ANTI_ALIAS_FLAG | TextPaint.SUBPIXEL_TEXT_FLAG);
        p.setColor(0xffddd8dd);
        p.setTextSize(13.5f);
        card.body = StaticLayout.Builder.obtain(text, 0, text.length(), p, (int)W - 40)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                .setLineSpacing(2, 1).setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END)
                .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE).build();
        return card;
    }

    long elapsed() {
        return scrub >= 0 ? Math.round(scrub * duration)
                : IslandMotion.position(position, updated, speed, playing,
                        SystemClock.elapsedRealtime(), duration);
    }

    static IslandCard demo(int kind) {
        if (kind == MESSAGE) return message("TikTok", "Акира", "Смотри, какой сегодня закат над Токио!");
        IslandCard card = new IslandCard(kind);
        if (kind == MUSIC) {
            card.title = "Midnight in Tokyo";
            card.subtitle = "Ghoul Radio";
            card.duration = 212000;
            card.position = 73000;
            card.updated = SystemClock.elapsedRealtime();
            card.playing = true;
        }
        card.level = 78;
        return card;
    }
}
