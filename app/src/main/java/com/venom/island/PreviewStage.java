package com.venom.island;

import android.content.Context;
import android.graphics.*;
import android.view.Gravity;
import android.widget.FrameLayout;
import static com.venom.island.IslandCard.*;

/** Local samples only. Preview does not read media or notifications. */
final class PreviewStage extends FrameLayout {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private final IslandView island;
    private Shader background;
    private int mode = IDLE;
    private final Runnable reveal;

    PreviewStage(Context context) {
        super(context);
        d = getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        island = new IslandView(context,true);
        reveal = () -> island.expand(true);
        LayoutParams box = new LayoutParams(-1,-1,Gravity.CENTER);
        box.setMargins(Math.round(12*d),0,Math.round(12*d),0);
        addView(island,box);
        setContentDescription("Предпросмотр. Нажми, чтобы свернуть или раскрыть остров");
        setOnClickListener(v -> {
            removeCallbacks(reveal);
            island.expand(!island.expanded);
        });
    }

    void select(int next) {
        removeCallbacks(reveal);
        if (mode == next && island.expanded) {
            island.expand(false);
            postDelayed(reveal,375);
        } else {
            mode = next;
            island.display(IslandCard.demo(next));
            island.expand(true);
        }
    }

    void setPercent(int size) {
        island.scaleFactor = size/100f;
        island.invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        postDelayed(reveal,350);
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(reveal);
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
        super.onSizeChanged(w,h,oldW,oldH);
        if (w>0) background = new RadialGradient(w*.52f,h*.27f,w*.68f,
                new int[]{0xff862039,0xff39111e,0xff141217},
                new float[]{0,.58f,1}, Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas c) {
        p.setShader(background);
        c.drawRoundRect(0,0,getWidth(),getHeight(),23*d,23*d,p);
        p.setShader(null);
        p.setColor(0x25ffbac8);
        for (int i=-11;i<=11;i++) {
            float x=getWidth()/2f+i*12*d;
            float n = i%5==0 ? 6*d : 3*d;
            p.setStrokeWidth(d);
            c.drawLine(x,7*d,x,7*d+n,p);
            c.drawLine(x,getHeight()-7*d,x,getHeight()-7*d-n,p);
        }
    }
}
