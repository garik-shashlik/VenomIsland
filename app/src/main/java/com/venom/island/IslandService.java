package com.venom.island;
import android.app.*;import android.app.usage.*;import android.content.*;import android.content.pm.ApplicationInfo;import android.graphics.*;import android.graphics.drawable.*;import android.media.MediaMetadata;import android.media.session.*;import android.os.*;import android.provider.Settings;import android.view.*;import java.util.*;
public class IslandService extends Service{
 static IslandService current; static void ping(){if(current!=null)current.ui.post(current::refresh);}
 static boolean showMessage(String app,String sender,String body){IslandService v=current;if(v==null||v.hidden||v.island==null||v.island.getVisibility()!=View.VISIBLE)return false;v.ui.post(()->{v.msgApp=app;v.msgSender=sender;v.msgBody=body;v.msgUntil=System.currentTimeMillis()+5500;v.openFor(5400);});return true;}
 final Handler ui=new Handler(Looper.getMainLooper()); WindowManager wm; WindowManager.LayoutParams lp; Island island; BroadcastReceiver battery; MediaController player;
 boolean expanded=false,charging=false,playing=false,wasPlaying=false,hidden=false;int level=0;String song="ONE-EYED GHOUL",artist="KAGUNE AWAKENS",msgApp="",msgSender="",msgBody="";long msgUntil=0,chargeUntil=0;android.graphics.Bitmap albumArt=null;long mediaDuration=0,mediaPosition=0,mediaUpdateTime=0;float mediaSpeed=1f;
 int dp(float n){return Math.round(getResources().getDisplayMetrics().density*n);}
 int positionDp(){return getSharedPreferences("venom_settings",MODE_PRIVATE).getInt("height_dp",0);}
 float islandScale(){int pct=getSharedPreferences("venom_settings",MODE_PRIVATE).getInt("size_percent",100);return Math.max(65,Math.min(125,pct))/100f;}
 void applySizeSetting(){
   if(lp==null||wm==null||island==null)return;
   if(expanded){
     float s=islandScale();
     lp.width=dp(Math.max(325f,325f*s));
     lp.height=dp(Math.max(174f,174f*s));
     try{wm.updateViewLayout(island,lp);}catch(Exception ignored){}
   }
   island.invalidate();
 }
 void applyHeightSetting(){
   if(lp==null||wm==null||island==null)return;
   // Normal overlay is anchored below the system bar; accessibility overlay uses display coordinates.
   lp.y=dp(positionDp()+(lp.type==WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY?0:2));
   try{wm.updateViewLayout(island,lp);}catch(Exception ignored){}
 }
 final Runnable collapse=()->setExpanded(false);
 final Runnable tick=new Runnable(){public void run(){refresh();ui.postDelayed(this,850);}};
 public void onCreate(){super.onCreate();current=this;if(!Settings.canDrawOverlays(this)){stopSelf();return;}
 NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("venom","GhoulIsland active",NotificationManager.IMPORTANCE_LOW));
 Notification.Builder nb=new Notification.Builder(this,"venom").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("GhoulIsland активен").setContentText("Нажмите для настроек").setOngoing(true).setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
 if(Build.VERSION.SDK_INT>=34)startForeground(9,nb.build(),android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);else startForeground(9,nb.build());
 wm=(WindowManager)getSystemService(WINDOW_SERVICE);island=new Island(this);
 lp=new WindowManager.LayoutParams(dp(268),dp(140),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);lp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;lp.y=dp(positionDp()+2);lp.dimAmount=0f;wm.addView(island,lp);if(VenomAccessibility.instance!=null)migrateOverlay();
 battery=new BroadcastReceiver(){boolean initialized=false;public void onReceive(Context c,Intent intent){int state=intent.getIntExtra(BatteryManager.EXTRA_STATUS,-1);boolean next=state==BatteryManager.BATTERY_STATUS_CHARGING||state==BatteryManager.BATTERY_STATUS_FULL;level=intent.getIntExtra(BatteryManager.EXTRA_LEVEL,0);if(initialized&&next&&!charging){chargeUntil=System.currentTimeMillis()+3300;openFor(3300);}charging=next;initialized=true;island.invalidate();}};
 registerReceiver(battery,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));ui.post(tick);
 }

 /** Switch to a trusted accessibility overlay so the small pill can overlap the
  * camera/status-bar region. A normal app overlay is below the status bar.
  * Android may still prohibit this on some Nothing OS builds.
  */
 void migrateOverlay(){
    if(island==null || lp==null) return;
    try{if(wm!=null)wm.removeViewImmediate(island);}catch(Exception ignored){}
    VenomAccessibility access=VenomAccessibility.instance;
    if(access!=null){
      try{
        wm=(WindowManager)access.getSystemService(WINDOW_SERVICE);
        lp.type=WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
        lp.flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            |WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            |WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            |WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        lp.y=dp(positionDp());
        if(Build.VERSION.SDK_INT>=28)
          lp.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        wm.addView(island,lp);
        island.invalidate();
        return;
      }catch(Exception ignored){
        // Fall back to the normal touchable overlay on restricted devices.
      }
    }
    try{
       wm=(WindowManager)getSystemService(WINDOW_SERVICE);
       lp.type=WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
       lp.flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                |WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
       lp.y=dp(positionDp()+2);
       wm.addView(island,lp);
    }catch(Exception ignored){}
 }

 void openFor(long time){setExpanded(true);ui.removeCallbacks(collapse);ui.postDelayed(collapse,time);}
 void setExpanded(boolean value){expanded=value;if(lp==null)return;ui.removeCallbacks(collapse);if(value){float s=islandScale();lp.width=dp(Math.max(325f,325f*s));lp.height=dp(Math.max(174f,174f*s));wm.updateViewLayout(island,lp);}island.invalidate();if(!value)ui.postDelayed(()->{if(!expanded&&lp!=null){lp.width=dp(268);lp.height=dp(140);try{wm.updateViewLayout(island,lp);}catch(Exception ignored){}}},680);}
 void media(String cmd){if(player==null)return;try{MediaController.TransportControls c=player.getTransportControls();if(cmd.equals("next"))c.skipToNext();else if(cmd.equals("prev"))c.skipToPrevious();else{PlaybackState p=player.getPlaybackState();if(p!=null&&p.getState()==PlaybackState.STATE_PLAYING)c.pause();else c.play();}}catch(Exception ignored){}refresh();}
 void refresh(){
  player=null;playing=false;
  String nextSong="ONE-EYED GHOUL",nextArtist="KAGUNE AWAKENS";
  android.graphics.Bitmap nextArt=null;
  long nextDuration=0,nextPosition=0,nextUpdated=0;
  float nextSpeed=1f;
  try{
    MediaSessionManager manager=(MediaSessionManager)getSystemService(MEDIA_SESSION_SERVICE);
    for(MediaController controller:manager.getActiveSessions(new ComponentName(this,MediaListener.class))){
      PlaybackState state=controller.getPlaybackState();
      if(state!=null&&state.getState()==PlaybackState.STATE_PLAYING){
        player=controller;
        playing=true;
        nextPosition=state.getPosition();
        nextUpdated=state.getLastPositionUpdateTime();
        nextSpeed=state.getPlaybackSpeed();
        MediaMetadata meta=controller.getMetadata();
        if(meta!=null){
          String title=meta.getString(MediaMetadata.METADATA_KEY_TITLE);
          String by=meta.getString(MediaMetadata.METADATA_KEY_ARTIST);
          if(title!=null&&!title.isEmpty())nextSong=title;
          if(by!=null&&!by.isEmpty())nextArtist=by;
          nextDuration=meta.getLong(MediaMetadata.METADATA_KEY_DURATION);
          nextArt=meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
          if(nextArt==null)nextArt=meta.getBitmap(MediaMetadata.METADATA_KEY_ART);
          if(nextArt==null)nextArt=meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        }
        break;
      }
    }
  }catch(Exception ignored){}
  song=nextSong;artist=nextArtist;albumArt=nextArt;
  mediaDuration=nextDuration;mediaPosition=nextPosition;mediaUpdateTime=nextUpdated;mediaSpeed=nextSpeed;
  if(playing&&!wasPlaying)openFor(3600);
  wasPlaying=playing;
  boolean game=isGame();
  if(game!=hidden){hidden=game;island.setVisibility(game?View.GONE:View.VISIBLE);if(game)setExpanded(false);}
  island.invalidate();
 }
 boolean isGame(){try{AppOpsManager op=(AppOpsManager)getSystemService(APP_OPS_SERVICE);if(op.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),getPackageName())!=AppOpsManager.MODE_ALLOWED)return false;UsageStatsManager sm=(UsageStatsManager)getSystemService(USAGE_STATS_SERVICE);UsageEvents e=sm.queryEvents(System.currentTimeMillis()-10000,System.currentTimeMillis());UsageEvents.Event item=new UsageEvents.Event();String pkg=null;while(e.hasNextEvent()){e.getNextEvent(item);if(item.getEventType()==UsageEvents.Event.ACTIVITY_RESUMED)pkg=item.getPackageName();}if(pkg==null||pkg.equals(getPackageName()))return false;ApplicationInfo info=getPackageManager().getApplicationInfo(pkg,0);return info.category==ApplicationInfo.CATEGORY_GAME;}catch(Exception ignored){return false;}}
 public int onStartCommand(Intent i,int flags,int id){return START_STICKY;}
 public void onDestroy(){ui.removeCallbacksAndMessages(null);if(battery!=null)unregisterReceiver(battery);if(island!=null&&wm!=null)wm.removeView(island);current=null;super.onDestroy();}
 public IBinder onBind(Intent i){return null;}
 class Island extends View {
   final Paint p=new Paint(3);
   float morph=0f, velocity=0f, downY;
   long lastFrame=System.nanoTime();
   Island(Context context){super(context);setBackgroundColor(Color.TRANSPARENT);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
   void color(int c){p.reset();p.setAntiAlias(true);p.setColor(c);p.setStyle(Paint.Style.FILL);}
   void text(Canvas c,String s,float x,float y,float size,int ink){
      color(ink);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(size);c.drawText(s,x,y,p);
   }
   float mix(float a,float b,float t){return a+(b-a)*t;}
   String shorten(String s,int max){if(s==null)return "";return s.length()>max?s.substring(0,max-1)+"…":s;}
   // Organic four-lobe kagune. Tapered closed silhouettes, inner veins, damped motion.
   // Drawn entirely inside the enlarged transparent idle window, behind the capsule.
   void drawKagune(Canvas c,float cx,float pillTop,long now,float strength){
      if(strength<=.001f)return;
      float sec=now/1000f;
      float midY=pillTop+16f;
      c.saveLayerAlpha(0,0,getWidth()/getResources().getDisplayMetrics().density,
          getHeight()/getResources().getDisplayMetrics().density,
          Math.min(255,Math.round(235f*strength)));
      for(int i=0;i<4;i++){
         float side=i<2?-1f:1f;
         boolean upper=(i%2==0);
         float phase=i*1.63f;
         float slither=(float)Math.sin(sec*(upper?2.45f:1.95f)+phase);
         float slow=(float)Math.sin(sec*.9f+phase*.78f);
         float rootX=cx+side*(upper?29f:39f);
         float rootY=midY+(upper?-2f:8f);
         float reach=(upper?34f:41f)*(.94f+.06f*slow);
         float tipX=rootX+side*(reach-8f+8f*slither);
         float tipY=rootY+(upper?12f:23f)+18f*(float)Math.sin(sec*1.85f+phase);
         float bendX=rootX+side*(upper?13f:18f)+side*9f*(float)Math.sin(sec*1.4f+phase);
         float bendY=rootY+(upper?-4f:9f)+13f*(float)Math.sin(sec*2.15f+phase+1.0f);
         float thick=upper?5.7f:7.8f;
         // An asymmetric fleshy teardrop, not a constant-width stroke.
         Path flesh=new Path();
         flesh.moveTo(rootX,rootY-thick*.7f);
         flesh.cubicTo(bendX, bendY-7f,
               tipX-side*10f,tipY-(upper?10f:12f),tipX,tipY);
         flesh.cubicTo(tipX-side*4f,tipY+2.5f,
               tipX-side*8f,tipY+(upper?5f:8f),
               bendX+side*4f,bendY+thick);
         flesh.cubicTo(rootX+side*6f,rootY+thick*1.25f,
               rootX+side*3f,rootY+thick*.6f,rootX,rootY-thick*.7f);
         flesh.close();
         color(0xff571323);
         p.setShader(new LinearGradient(rootX,rootY,tipX,tipY,
             new int[]{0xff17060c,0xff631325,0xffb6203d,0xff3d0919},
             new float[]{0f,.26f,.62f,1f},Shader.TileMode.CLAMP));
         c.drawPath(flesh,p);
         p.setShader(null);
         // A dimensional dark cord on the underside.
         Path ridge=new Path();
         ridge.moveTo(rootX,rootY+thick*.3f);
         ridge.cubicTo(bendX+side*4f,bendY+thick*.7f,
             tipX-side*10f,tipY+4f,tipX,tipY);
         color(0xff230711);p.setStyle(Paint.Style.STROKE);
         p.setStrokeWidth(upper?2.1f:3.1f);p.setStrokeCap(Paint.Cap.ROUND);
         c.drawPath(ridge,p);
         // Thin wet specular reflection running along the leading edge.
         Path shine=new Path();
         shine.moveTo(rootX+side*5f,rootY-thick*.45f);
         shine.cubicTo(bendX,bendY-5f,
              tipX-side*10f,tipY-(upper?8f:10f),tipX-side*2f,tipY-1f);
         color(0xfff45c7a);p.setStrokeWidth(upper?.95f:1.3f);
         c.drawPath(shine,p);
         // Forked veins branch toward the extremity.
         for(int k=1;k<=3;k++){
            float u=k*.22f;
            float ax=rootX+(bendX-rootX)*u+side*13f*u;
            float ay=rootY+(bendY-rootY)*u+2f;
            Path vein=new Path();
            vein.moveTo(ax,ay);
            vein.quadTo(ax+side*6,ay+3f,ax+side*(11f+k*2),ay+thick*(k%2==0?1f:-.5f));
            color(0xffd9344e);p.setStrokeWidth(.65f);c.drawPath(vein,p);
         }
         p.setStyle(Paint.Style.FILL);
      }
      c.restore();
   }
   @Override protected void onDraw(Canvas canvas){
      super.onDraw(canvas);
      float density=getResources().getDisplayMetrics().density;
      canvas.save();
      canvas.scale(density,density);
      float center=getWidth()/density/2f;
      canvas.scale(islandScale(),islandScale(),center,16f);
      long frame=System.nanoTime();
      float dt=Math.min(.033f,Math.max(.001f,(frame-lastFrame)*1e-9f));
      lastFrame=frame;

      // Crisp two-stage expansion: width leads, height follows.
      // Damp the spring to prevent wobbling and rubbery overshoot.
      float target=expanded?1f:0f;
      velocity+=(target-morph)*225f*dt;
      velocity*=(float)Math.exp(-23f*dt);
      morph+=velocity*dt;
      if(Math.abs(target-morph)<.001f&&Math.abs(velocity)<.012f){morph=target;velocity=0;}
      float t=Math.max(0f,Math.min(1f,morph));
      float horizontal=t*t*(3f-2f*t);
      float vertical=Math.max(0f,Math.min(1f,(t-.19f)/.81f));
      vertical=vertical*vertical*(3f-2f*vertical);
      float width=mix(92f,299f,horizontal);
      float height=mix(29f,124f,vertical);
      float top=mix(10f,7f,vertical),left=center-width/2f;
      float radius=mix(15f,25f,vertical);
      long now=System.currentTimeMillis();
      boolean fresh=now<msgUntil;

      // In idle mode kagune bloom around the compact island; opening retracts them.
      float kaguneStrength=1f-Math.max(0f,Math.min(1f,t/.34f));
      kaguneStrength=kaguneStrength*kaguneStrength*(3f-2f*kaguneStrength);
      // Keep wide tendrils inside the overlay even at 125% visual size.
      canvas.save();
      canvas.scale(Math.min(1f,.96f/islandScale()),Math.min(1f,.96f/islandScale()),center,16f);
      drawKagune(canvas,center,top,now,kaguneStrength);
      canvas.restore();
      // The pill sits above the organic shapes, making their roots look embedded.
      
      color(0xff050507);
      canvas.drawRoundRect(left,top,left+width,top+height,radius,radius,p);
      color(0xff20141b);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.55f);
      canvas.drawRoundRect(left+.45f,top+.45f,left+width-.45f,top+height-.45f,radius,radius,p);
      p.setStyle(Paint.Style.FILL);

      if(t<.68f){
        float opacity=Math.max(0f,1f-t/.68f);
        canvas.saveLayerAlpha(left,top,left+width,top+height,(int)(255*opacity));
        float irisX=center+21f, irisY=top+height*.5f;
        color(0xff9d1834);canvas.drawCircle(irisX,irisY,4.7f,p);
        color(0xfffa294e);canvas.drawCircle(irisX,irisY,3f,p);
        color(0xff110307);canvas.drawCircle(irisX,irisY,1.25f,p);
        if(playing){
           for(int i=0;i<4;i++){
              float amp=3f+6f*(float)Math.abs(Math.sin(now/190f+i*1.35f));
              float x=center-23+i*6f;
              color(0xffd52b48);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);
              canvas.drawLine(x,irisY-amp*.5f,x,irisY+amp*.5f,p);
           }
        }else{
           // Ghoul eye motif only: no perpetual elaborate particle animation.
           color(0xff5d1d2b);canvas.drawRoundRect(center-22,irisY-1f,center-5,irisY+1f,2,2,p);
        }
        canvas.restore();
      }

      if(t>.42f){
        // Contents fade in after the expanding shell has enough room.
        float opacity=Math.max(0f,Math.min(1f,(t-.42f)/.43f));
        canvas.saveLayerAlpha(left,top,left+width,top+height,(int)(255*opacity));
        if(fresh){
          text(canvas,shorten(msgApp,27),left+17,top+22,11,0xffff4566);
          text(canvas,shorten(msgSender,26),left+17,top+49,15,0xffffffff);
          String message=msgBody.replace((char)10,' ').replace((char)13,' ');
          int split=Math.min(message.length(),39);
          if(split<message.length()){int space=message.lastIndexOf(' ',split);if(space>17)split=space;}
          text(canvas,shorten(message.substring(0,split),40),left+17,top+72,11.8f,0xffe6e2e7);
          if(split<message.length())
              text(canvas,shorten(message.substring(split).trim(),42),left+17,top+88,11.8f,0xffada6b0);
        }else if(playing){
          // Reference style: album art at left, text on right, thin scrubber and controls.
          float ax=left+14f,ay=top+14f,sz=44f;
          Path clip=new Path();
          clip.addRoundRect(ax,ay,ax+sz,ay+sz,9f,9f,Path.Direction.CW);
          canvas.save();canvas.clipPath(clip);
          if(albumArt!=null&&!albumArt.isRecycled()){
              color(0xffffffff);
              canvas.drawBitmap(albumArt,null,new RectF(ax,ay,ax+sz,ay+sz),p);
          }else{
              color(0xff310b19);canvas.drawRect(ax,ay,ax+sz,ay+sz,p);
              color(0xffeb284a);canvas.drawCircle(ax+22,ay+22,15,p);
              color(0xff080407);canvas.drawCircle(ax+22,ay+22,6,p);
          }
          canvas.restore();
          text(canvas,shorten(song,29),left+69,top+29,13.2f,0xfff5eaf0);
          text(canvas,shorten(artist,32),left+69,top+48,10f,0xffac99a4);
          float fraction=0f;
          if(mediaDuration>0){
              long elapsed=mediaUpdateTime>0?Math.max(0,android.os.SystemClock.elapsedRealtime()-mediaUpdateTime):0;
              float played=mediaPosition+elapsed*mediaSpeed;
              fraction=Math.max(0f,Math.min(1f,played/mediaDuration));
          }
          float lineY=top+73;
          color(0xff38323a);canvas.drawRoundRect(left+20,lineY,left+width-20,lineY+2.5f,2,2,p);
          color(0xffdc3154);canvas.drawRoundRect(left+20,lineY,left+20+(width-40)*fraction,lineY+2.5f,2,2,p);
          color(0xffffd6e0);canvas.drawCircle(left+20+(width-40)*fraction,lineY+1.25f,2.4f,p);
          // Draw vector transport icons, not ambiguous Unicode glyphs.
          float cy=top+99f;
          color(0xfff7f4f6);
          float prev=center-51f,next=center+51f;
          p.setStrokeWidth(2f);p.setStrokeCap(Paint.Cap.ROUND);
          canvas.drawLine(prev-8,cy-7,prev-8,cy+7,p);
          Path a=new Path();a.moveTo(prev+5,cy-8);a.lineTo(prev-6,cy);a.lineTo(prev+5,cy+8);a.close();canvas.drawPath(a,p);
          Path b=new Path();b.moveTo(next-5,cy-8);b.lineTo(next+6,cy);b.lineTo(next-5,cy+8);b.close();canvas.drawPath(b,p);
          canvas.drawLine(next+8,cy-7,next+8,cy+7,p);
          canvas.drawRoundRect(center-6,cy-9,center-2,cy+9,1,1,p);
          canvas.drawRoundRect(center+2,cy-9,center+6,cy+9,1,1,p);
          // The red kagune motif is a restrained two-pixel line, not a tentacle.
          color(0xffbb2140);canvas.drawRoundRect(left+15,top+113,left+width-15,top+114,1,1,p);
        }else{
          text(canvas,now<chargeUntil?"CHARGING":"GHOUL ISLAND",left+19,top+29,11,0xffe84362);
          text(canvas,charging?"БАТАРЕЯ "+level+"%":"AWAKE",left+19,top+56,18,0xfff9f4f7);
          text(canvas,charging?"RC CELL SURGE":"KAKUGAN ACTIVE",left+19,top+76,11,0xff998792);
          color(0xff332a31);canvas.drawRoundRect(left+20,top+97,left+width-20,top+100,2,2,p);
          color(0xffcf2047);canvas.drawRoundRect(left+20,top+97,left+20+(width-40)*(charging?level/100f:.5f),top+100,2,2,p);
        }
        canvas.restore();
      }
      canvas.restore();
      // Continuously redraw idle kagune on display vsync: their geometry changes every frame.
      postInvalidateOnAnimation();
   }
   @Override public boolean onTouchEvent(MotionEvent e){
      if(e.getAction()==MotionEvent.ACTION_DOWN){downY=e.getY();return true;}
      if(e.getAction()==MotionEvent.ACTION_UP){
        if(expanded&&e.getY()-downY<-dp(28)){setExpanded(false);return true;}
        if(expanded&&playing&&e.getY()>dp(103)){
          float x=e.getX()/(float)getWidth();
          media(x<.38?"prev":x>.62?"next":"toggle");return true;
        }
        setExpanded(!expanded);return true;
      }
      return true;
   }
 }
}

