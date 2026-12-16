package com.venom.island;

import static com.venom.island.IslandMotion.*;

/** Run with java -ea after compiling together with IslandMotion.java. */
public final class IslandMotionTest {
    public static void main(String[] args) {
        assert width(0)==94 && height(0)==30;
        assert width(1)==304 && height(1)==132;
        assert height(.15f)==30 && width(.15f)>94;
        assert contentAlpha(.4f)==0 && contentAlpha(1)==1;
        float oldW=0,oldH=0;
        for (int frame=0;frame<=1000;frame++) {
            float t=frame/1000f;
            float w=width(t), h=height(t);
            assert w>=oldW && h>=oldH && w<=W && h<=H;
            assert 2*radius(t)<=h+.001f : "Radius out of bounds at "+t;
            oldW=w; oldH=h;
        }
        for (int screen : new int[]{320,360,400,480}) {
            for (float density : new float[]{1,1.5f,2,2.625f,3,4}) {
                for (int pct=65;pct<=125;pct++) {
                    int available = Math.round(density*(screen-12));
                    float unit=Math.min(pct*density/100f,available/W);
                    for (int n=0;n<=100;n++) {
                        float t=n/100f;
                        assert Math.round(unit*width(t))<=available;
                        assert Math.round(unit*height(t))<=Math.ceil(unit*H);
                    }
                    for (int i=1;i<=3;i++) {
                        float x=Math.round((W/2+(i-2)*GAP)*unit)/unit;
                        assert button(x,Math.round(BUTTON_Y*unit)/unit)==i;
                        assert button(x,TRACK_Y)==0;
                    }
                }
            }
        }
        assert button(20,103)==0 && button(282,105)==0;
        assert seekFraction(0)==0 && seekFraction(W/2)==.5f && seekFraction(W)==1;
        assert position(10000,5000,1.25f,true,7000,16000)==12500;
        assert position(10000,5000,1.25f,false,7000,16000)==10000;
        assert position(10000,5000,1,true,15000,16000)==16000;
        assert position(-1,0,1,false,7000,16000)==0;
        assert !settle(true,-24,.8f) && settle(false,24,.2f);
        assert settle(true,-4,.95f) && !settle(false,2,.05f);
        System.out.println("Motion, geometry, controls and playhead OK");
    }
}
