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
 lp=new WindowManager.LayoutParams(dp(164),dp(68),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);lp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;lp.y=dp(positionDp()+2);lp.dimAmount=0f;wm.addView(island,lp);if(VenomAccessibility.instance!=null)migrateOverlay();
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
 void setExpanded(boolean value){expanded=value;if(lp==null)return;ui.removeCallbacks(collapse);if(value){float s=islandScale();lp.width=dp(Math.max(325f,325f*s));lp.height=dp(Math.max(174f,174f*s));wm.updateViewLayout(island,lp);}island.invalidate();if(!value)ui.postDelayed(()->{if(!expanded&&lp!=null){lp.width=dp(164);lp.height=dp(68);try{wm.updateViewLayout(island,lp);}catch(Exception ignored){}}},680);}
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
   Island(Context context){super(context);setBackgroundColor(Color.TRANSPARENT);setLayerType(View.LAYER_TYPE_HARDWARE,null);}
   void color(int c){p.reset();p.setAntiAlias(true);p.setColor(c);p.setStyle(Paint.Style.FILL);}
   void text(Canvas c,String s,float x,float y,float size,int ink){
      color(ink);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(size);c.drawText(s,x,y,p);
   }
   float mix(float a,float b,float t){return a+(b-a)*t;}
   String shorten(String s,int max){if(s==null)return "";return s.length()>max?s.substring(0,max-1)+"…":s;}
   @Override protected void onDraw(Canvas canvas){
      super.onDraw(canvas);
      float sc=getResources().getDisplayMetrics().density;
      canvas.save();canvas.scale(sc,sc);
      float w=getWidth()/sc,center=w/2f;
      // Scale only rendered island, not the invisible tap target.
      canvas.scale(islandScale(),islandScale(),center,20f);
      long ns=System.nanoTime();
      float dt=Math.min(.045f,Math.max(.001f,(ns-lastFrame)/1000000000f));
      lastFrame=ns;
      float target=expanded?1f:0f;
      // Critically damped-ish physics with controlled overshoot.
      velocity+=(target-morph)*180f*dt;
      velocity*=Math.exp(-18f*dt);
      morph+=velocity*dt;
      if(Math.abs(target-morph)<.002f&&Math.abs(velocity)<.02f){morph=target;velocity=0;}
      float t=Math.max(0,Math.min(1,morph));
      float eased=t*t*(3-2*t);
      float iw=mix(92,310,eased),ih=mix(31,139,eased);
      float top=mix(15,9,eased),left=center-iw/2;
      long now=System.currentTimeMillis();
      float beat=(float)Math.sin(now/260.0);
      // Organic silhouette: six curved side lobes retract into the smooth pill.
      float wobble=(float)Math.sin(now/115.0)*Math.min(.6f,t*(1-t)*2.8f);
      Path blob=new Path();
      float rad=mix(16,28,eased);
      blob.moveTo(left+rad,top);
      blob.cubicTo(left+iw*.37f,top-1.6f*t,left+iw*.63f,top+1.6f*t,left+iw-rad,top);
      blob.cubicTo(left+iw-rad*.35f,top,left+iw,top+rad*.35f,left+iw,top+rad);
      blob.cubicTo(left+iw+6*t*(1-t),top+ih*.34f+wobble,left+iw-3*t*(1-t),top+ih*.68f-wobble,left+iw,top+ih-rad);
      blob.quadTo(left+iw,top+ih,left+iw-rad,top+ih);
      blob.cubicTo(left+iw*.67f,top+ih+4*t*(1-t),left+iw*.35f,top+ih-4*t*(1-t),left+rad,top+ih);
      blob.quadTo(left,top+ih,left,top+ih-rad);
      blob.cubicTo(left-5*t*(1-t),top+ih*.65f,left+6*t*(1-t),top+ih*.32f,left,top+rad);
      blob.quadTo(left,top,left+rad,top);
      blob.close();
      // Veins of a crimson kagune appear while the ghoul unfolds.
      if(t>.02f&&t<.96f){
        float open=(float)Math.sin(Math.PI*Math.min(1f,Math.max(0f,t)));
        for(int k=0;k<4;k++){
          float side=k<2?-1f:1f;
          float shift=(k%2==0?-.3f:.3f)*ih;
          float rootX=center+side*(iw*.35f);
          float rootY=top+ih*.5f+shift;
          float tipX=rootX+side*(12f+22f*open);
          float tipY=rootY+(k%2==0?-1f:1f)*(9f+12f*open);
          Path kagune=new Path();
          kagune.moveTo(rootX,rootY);
          kagune.cubicTo(rootX+side*9f,rootY-12f*open,
              tipX-side*7f,tipY+13f*open,tipX,tipY);
          color(0xffd91639);p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(1.7f+1.6f*open);p.setStrokeCap(Paint.Cap.ROUND);
          canvas.drawPath(kagune,p);p.setStyle(Paint.Style.FILL);
        }
      }
      color(0xff080609);canvas.drawPath(blob,p);
      color(0xff5d1b2c);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);
      canvas.drawPath(blob,p);p.setStyle(Paint.Style.FILL);

      if(t>.06f&&t<.98f){
        float growth=(float)Math.sin(t*Math.PI);
        color(0xff050507);p.setStrokeWidth(2.4f*growth);p.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<5;i++){
          float theta=(float)(i*2*Math.PI/5+now/500.0);
          float ax=center+(float)Math.cos(theta)*iw*.43f;
          float ay=top+ih/2+(float)Math.sin(theta)*ih*.42f;
          float len=13*growth*(.6f+.4f*(float)Math.sin(now/250.0+i));
          canvas.drawLine(ax,ay,ax+(float)Math.cos(theta)*len,ay+(float)Math.sin(theta)*len,p);
        }
      }
      float coreX=center+mix(23,iw/2-23,eased);
      float coreY=top+mix(15,19,eased);
      // Kakugan-inspired red iris: a thin white glint around a crimson pupil.
      color(0xffefeff3);canvas.drawCircle(coreX,coreY,4.0f+.35f*beat,p);
      color(0xffe62244);canvas.drawCircle(coreX,coreY,3.0f+.5f*beat,p);
      color(0xff280609);canvas.drawCircle(coreX,coreY,1.3f,p);

      // The reference video's idle micro-island breathes with live red waveform strokes.
      if(t<.5f&&playing){
         float opacity=1f-Math.min(1f,t*2f);
         for(int i=0;i<5;i++){
           float wave=(float)Math.abs(Math.sin(now/175f+i*.79f));
           float x=center+19+i*4.4f;
           float h=(3.5f+9f*wave)*opacity;
           color(0xfffb345b);p.setStrokeWidth(2.15f);p.setStrokeCap(Paint.Cap.ROUND);
           canvas.drawLine(x,top+ih/2-h/2,x,top+ih/2+h/2,p);
         }
      }

      if(t>.58f){
        float fade=Math.min(1f,(t-.58f)/.35f);
        canvas.saveLayerAlpha(left,top,left+iw,top+ih,(int)(255*fade));
        boolean fresh=now<msgUntil;
        if(fresh){
          text(canvas,shorten(msgApp,34),left+17,top+25,11,0xfffc586b);
          text(canvas,shorten(msgSender,30),left+17,top+52,15,0xffffffff);
          String body=msgBody.replace((char)10,' ').replace((char)13,' ');
          int split=Math.min(body.length(),33);
          if(body.length()>33){int sp=body.lastIndexOf(' ',33);if(sp>15)split=sp;}
          text(canvas,shorten(body.substring(0,split),33),left+17,top+76,12,0xffececf0);
          if(split<body.length())text(canvas,shorten(body.substring(split).trim(),38),left+17,top+94,12,0xffadaeb8);
        }else if(playing){
          // Music card: album cover, bright track metadata, seek line and transport controls.
          float ax=left+16,ay=top+20,as=49;
          Path cover=new Path();
          cover.addRoundRect(ax,ay,ax+as,ay+as,10,10,Path.Direction.CW);
          canvas.save();canvas.clipPath(cover);
          if(albumArt!=null&&!albumArt.isRecycled()){
             color(0xffffffff);
             canvas.drawBitmap(albumArt,null,new RectF(ax,ay,ax+as,ay+as),p);
          }else{
             color(0xff38141d);canvas.drawRect(ax,ay,ax+as,ay+as,p);
             color(0xffb6203d);canvas.drawCircle(ax+as*.4f,ay+as*.52f,15,p);
             color(0xfff3476b);canvas.drawCircle(ax+as*.57f,ay+as*.39f,10,p);
             text(canvas,"眼",ax+13,ay+33,20,0xfff6d9df);
          }
          canvas.restore();
          text(canvas,shorten(song,27),left+77,top+39,14,0xffff3658);
          text(canvas,shorten(artist,32),left+77,top+59,10,0xffc7c6ce);
          float fraction=0f;
          if(mediaDuration>0){
            float ms=mediaPosition+(android.os.SystemClock.elapsedRealtime()-mediaUpdateTime)*mediaSpeed;
            fraction=Math.max(0,Math.min(1,ms/mediaDuration));
          }
          float lineY=top+86;
          color(0xff383842);canvas.drawRoundRect(left+20,lineY,left+iw-20,lineY+3,2,2,p);
          color(0xffe32245);canvas.drawRoundRect(left+20,lineY,left+20+(iw-40)*fraction,lineY+3,2,2,p);
          color(0xfff9c9d3);canvas.drawCircle(left+20+(iw-40)*fraction,lineY+1.5f,3.8f,p);
          // Pressable transport targets aligned with the actual touch handler.
          text(canvas,"◀◀",left+53,top+125,19,0xffe6d6df);
          text(canvas,"Ⅱ",center-8,top+128,26,0xfffff7fa);
          text(canvas,"▶▶",left+iw-92,top+125,19,0xffe6d6df);
        }else{
          String mode=now<chargeUntil?"CHARGING":"ONE-EYED GHOUL";
          text(canvas,mode,left+18,top+27,11,0xffff3658);
          String headline=charging?"БАТАРЕЯ "+level+"%":"AWAKE";
          text(canvas,shorten(headline,30),left+18,top+56,17,0xffffffff);
          text(canvas,charging?"RC CELL SURGE":"GHOUL ISLAND",left+18,top+77,11,0xff9899a3);
          color(0xff35353c);canvas.drawRoundRect(left+20,top+104,left+iw-20,top+108,3,3,p);
          color(0xffe32245);canvas.drawRoundRect(left+20,top+104,left+20+(iw-40)*(charging?level/100f:.5f),top+108,3,3,p);
        }
        canvas.restore();
      }
      canvas.restore();
      if(Math.abs(morph-target)>.002f||expanded||playing||charging)postInvalidateDelayed(16);
      else postInvalidateDelayed(110);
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

