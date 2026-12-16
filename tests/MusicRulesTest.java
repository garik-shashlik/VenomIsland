package com.venom.island;

import static com.venom.island.MusicRules.*;

public final class MusicRulesTest {
    public static void main(String[] args) {
        assert media("com.skiy.lane",false,true,true,true,false);
        assert media("com.skiy.lane",false,true,true,false,true);
        assert !media("com.skiy.lane",false,false,true,false,false);
        assert media("other.player",true,false,true,false,false);
        assert media("other.player",false,false,true,true,true);
        assert !media("chat",false,true,true,true,false);
        assert action("Пауза") == PAUSE && action(" NEXT ") == NEXT;
        assert action("Назад") == PREVIOUS && action("Play") == PLAY;
        assert action("Удалить") == 0 && action(null) == 0;
        int playing = priority(true,false,false,true,false,false);
        int queued = priority(false,true,false,true,false,false);
        int paused = priority(false,false,true,true,true,false);
        int other = priority(false,false,true,true,false,false);
        int activeNotice = priority(false,false,false,true,false,true);
        assert playing > activeNotice && activeNotice > queued;
        assert queued > paused && paused > other && other > 0;
        assert priority(false,false,false,false,false,false) == 0;
        System.out.println("Media selection, Lane and transport labels OK");
    }
}
