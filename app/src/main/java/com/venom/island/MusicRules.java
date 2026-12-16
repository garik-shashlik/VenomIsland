package com.venom.island;

import java.util.Locale;

final class MusicRules {
    static final String LANE = "com.skiy.lane";
    static final int PREVIOUS = 1, PLAY = 2, NEXT = 3, PAUSE = 4, TOGGLE = 5;

    private MusicRules() {}

    static int action(CharSequence label) {
        if (label == null) return 0;
        switch (label.toString().trim().toLowerCase(Locale.ROOT)) {
            case "previous": case "previous track": case "skip to previous": case "prev":
            case "назад": case "предыдущий": case "предыдущий трек": case "попередній":
            case "⏮": case "⏮️": return PREVIOUS;
            case "next": case "next track": case "skip to next":
            case "далее": case "вперёд": case "вперед": case "следующий":
            case "следующий трек": case "наступний": case "⏭": case "⏭️": return NEXT;
            case "play": case "resume": case "воспроизвести": case "играть":
            case "продолжить": case "відтворити": case "▶": case "▶️": return PLAY;
            case "pause": case "приостановить": case "пауза":
            case "⏸": case "⏸️": return PAUSE;
            case "play/pause": case "play / pause": case "воспроизведение/пауза":
            case "⏯": case "⏯️": return TOGGLE;
            default: return 0;
        }
    }

    static boolean media(String pkg, boolean standard, boolean ongoing, boolean hasName,
                         boolean playControl, boolean skipControl) {
        return standard || (hasName && ((playControl && skipControl)
                || (LANE.equals(pkg) && (playControl || (ongoing && skipControl)))));
    }

    // High priority sessions come first in Android's list. Preserve that order on ties.
    static int priority(boolean playing, boolean pending, boolean paused,
                        boolean identified, boolean previous, boolean activeNotice) {
        if (playing) return 6;
        if (activeNotice && !paused) return 5;
        if (pending && (identified || previous)) return 4;
        if (paused && previous) return 3;
        if (identified && paused) return 2;
        return 0;
    }
}
