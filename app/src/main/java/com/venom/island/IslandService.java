package com.venom.island;
import android.app.*;import android.app.usage.*;import android.content.*;import android.content.pm.ApplicationInfo;import android.graphics.*;import android.graphics.drawable.*;import android.media.MediaMetadata;import android.media.session.*;import android.os.*;import android.provider.Settings;import android.view.*;import java.util.*;
public class IslandService extends Service{
 static IslandService current; static void ping(){if(current!=null)current.ui.post(current::refresh);}
 static boolean showMessage(String app,String sender,String body){IslandService v=current;if(v==null||v.hidden||v.island==null||v.island.getVisibility()!=View.VISIBLE)return false;v.ui.post(()->{v.msgApp=app;v.msgSender=sender;v.msgBody=body;v.msgUntil=System.currentTimeMillis()+5500;v.openFor(5400);});return true;}
 final Handler ui=new Handler(Looper.getMainLooper()); WindowManager wm; WindowManager.LayoutParams lp; Island island; BroadcastReceiver battery; MediaController player;
 boolean expanded=false,charging=false,playing=false,wasPlaying=false,hidden=false;int level=0;String song="SYMBIOTE CORE",artist="TOUCH TO AWAKEN",msgApp="",msgSender="",msgBody="";long msgUntil=0,chargeUntil=0;android.graphics.Bitmap albumArt=null;long mediaDuration=0,mediaPosition=0,mediaUpdateTime=0;float mediaSpeed=1f;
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
 NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("venom","Venom Island active",NotificationManager.IMPORTANCE_LOW));
 Notification.Builder nb=new Notification.Builder(this,"venom").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Venom Island работает").setContentText("Нажмите для настроек").setOngoing(true).setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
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
  String nextSong="SYMBIOTE CORE",nextArtist="TOUCH TO AWAKEN";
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
      color(0xff020204);canvas.drawPath(blob,p);
      color(0xff242429);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);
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
      color(0xfff23e45);canvas.drawCircle(coreX,coreY,2.1f+.5f*beat,p);

      if(t>.68f){
        float fade=Math.min(1,(t-.68f)/.32f);
        canvas.saveLayerAlpha(left,top,left+iw,top+ih,(int)(255*fade));
        boolean fresh=now<msgUntil;
        String mode=fresh?msgApp:playing?"NOW PLAYING":now<chargeUntil?"CHARGING":"SYMBIOTE CORE";
        text(canvas,shorten(mode,34),left+18,top+24,11,0xfffa4248);
        if(fresh){
           text(canvas,shorten(msgSender,30),left+18,top+52,15,0xffffffff);
           // Render the actual message, splitting into readable two lines if long.
           String body=msgBody.replace((char)10,' ').replace((char)13,' ');
           int split=Math.min(body.length(),33);
           if(body.length()>33){
               int sp=body.lastIndexOf(' ',33);
               if(sp>15)split=sp;
           }
           text(canvas,shorten(body.substring(0,split),33),left+18,top+74,12,0xffdedee5);
           if(split<body.length())text(canvas,shorten(body.substring(split).trim(),37),left+18,top+91,12,0xffbebec8);
           text(canvas,"НОВОЕ СООБЩЕНИЕ",left+18,top+120,10,0xfffa4248);
        } else {
           String headline=playing?song:charging?"БАТАРЕЯ "+level+"%":"AWAKE";
           text(canvas,shorten(headline,29),left+18,top+54,15,0xffffffff);
           String sub=playing?artist:charging?"ENERGY FLOW":"VENOM ISLAND · 01";
           text(canvas,shorten(sub,34),left+18,top+74,11,0xff9999a2);
        }
        if(!fresh&&playing){
           text(canvas,"◀◀",left+46,top+112,15,-1);
           text(canvas,"Ⅱ",center-6,top+112,22,-1);
           text(canvas,"▶▶",left+iw-77,top+112,15,-1);
        }else if(!fresh){
           color(0xff34343b);canvas.drawRoundRect(left+20,top+105,left+iw-20,top+108,3,3,p);
           color(0xfffa4147);canvas.drawRoundRect(left+20,top+105,left+20+(iw-40)*(charging?level/100f:.5f),top+108,3,3,p);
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

