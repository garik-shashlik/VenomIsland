package com.venom.island;
import android.app.*;import android.app.usage.*;import android.content.*;import android.content.pm.ApplicationInfo;import android.graphics.*;import android.graphics.drawable.*;import android.media.MediaMetadata;import android.media.session.*;import android.os.*;import android.provider.Settings;import android.view.*;import java.util.*;
public class IslandService extends Service{
 static IslandService current; static void ping(){if(current!=null)current.ui.post(current::refresh);}
 static void notification(String s){if(current!=null)current.ui.post(()->{current.msg=s;current.msgUntil=System.currentTimeMillis()+3400;current.openFor(3100);});}
 final Handler ui=new Handler(Looper.getMainLooper()); WindowManager wm; WindowManager.LayoutParams lp; Island island; BroadcastReceiver battery; MediaController player;
 boolean expanded=false,charging=false,playing=false,wasPlaying=false,hidden=false;int level=0;String song="SYMBIOTE CORE",artist="TOUCH TO AWAKEN",msg="";long msgUntil=0,chargeUntil=0;
 int dp(float n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
 final Runnable collapse=()->setExpanded(false);
 final Runnable tick=new Runnable(){public void run(){refresh();ui.postDelayed(this,850);}};
 public void onCreate(){super.onCreate();current=this;if(!Settings.canDrawOverlays(this)){stopSelf();return;}
 NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("venom","Venom Island active",NotificationManager.IMPORTANCE_LOW));
 Notification.Builder nb=new Notification.Builder(this,"venom").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Venom Island работает").setContentText("Нажмите для настроек").setOngoing(true).setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));
 if(Build.VERSION.SDK_INT>=34)startForeground(9,nb.build(),android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);else startForeground(9,nb.build());
 wm=(WindowManager)getSystemService(WINDOW_SERVICE);island=new Island(this);
 lp=new WindowManager.LayoutParams(dp(124),dp(45),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,PixelFormat.TRANSLUCENT);lp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;lp.y=0;lp.dimAmount=0f;if(Build.VERSION.SDK_INT>=28)lp.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;wm.addView(island,lp);
 battery=new BroadcastReceiver(){boolean initialized=false;public void onReceive(Context c,Intent intent){int state=intent.getIntExtra(BatteryManager.EXTRA_STATUS,-1);boolean next=state==BatteryManager.BATTERY_STATUS_CHARGING||state==BatteryManager.BATTERY_STATUS_FULL;level=intent.getIntExtra(BatteryManager.EXTRA_LEVEL,0);if(initialized&&next&&!charging){chargeUntil=System.currentTimeMillis()+3300;openFor(3300);}charging=next;initialized=true;island.invalidate();}};
 registerReceiver(battery,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));ui.post(tick);
 }
 void openFor(long time){setExpanded(true);ui.removeCallbacks(collapse);ui.postDelayed(collapse,time);}
 void setExpanded(boolean value){expanded=value;if(lp==null)return;ui.removeCallbacks(collapse);if(value){lp.width=dp(325);lp.height=dp(157);wm.updateViewLayout(island,lp);}island.invalidate();if(!value)ui.postDelayed(()->{if(!expanded&&lp!=null){lp.width=dp(124);lp.height=dp(45);try{wm.updateViewLayout(island,lp);}catch(Exception ignored){}}},450);}
 void media(String cmd){if(player==null)return;try{MediaController.TransportControls c=player.getTransportControls();if(cmd.equals("next"))c.skipToNext();else if(cmd.equals("prev"))c.skipToPrevious();else{PlaybackState p=player.getPlaybackState();if(p!=null&&p.getState()==PlaybackState.STATE_PLAYING)c.pause();else c.play();}}catch(Exception ignored){}refresh();}
 void refresh(){
 player=null;playing=false;String nextSong="SYMBIOTE CORE",nextArtist="TOUCH TO AWAKEN";
 try{MediaSessionManager m=(MediaSessionManager)getSystemService(MEDIA_SESSION_SERVICE);for(MediaController c:m.getActiveSessions(new ComponentName(this,MediaListener.class))){PlaybackState s=c.getPlaybackState();if(s!=null&&s.getState()==PlaybackState.STATE_PLAYING){player=c;playing=true;MediaMetadata d=c.getMetadata();if(d!=null){String title=d.getString(MediaMetadata.METADATA_KEY_TITLE),a=d.getString(MediaMetadata.METADATA_KEY_ARTIST);if(title!=null)nextSong=title;if(a!=null)nextArtist=a;}break;}}}catch(Exception ignored){}
 song=nextSong;artist=nextArtist;if(playing&&!wasPlaying)openFor(3400);wasPlaying=playing;
 boolean game=isGame();if(game!=hidden){hidden=game;island.setVisibility(game?View.GONE:View.VISIBLE);if(game)setExpanded(false);}
 island.invalidate();
 }
 boolean isGame(){try{AppOpsManager op=(AppOpsManager)getSystemService(APP_OPS_SERVICE);if(op.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),getPackageName())!=AppOpsManager.MODE_ALLOWED)return false;UsageStatsManager sm=(UsageStatsManager)getSystemService(USAGE_STATS_SERVICE);UsageEvents e=sm.queryEvents(System.currentTimeMillis()-10000,System.currentTimeMillis());UsageEvents.Event item=new UsageEvents.Event();String pkg=null;while(e.hasNextEvent()){e.getNextEvent(item);if(item.getEventType()==UsageEvents.Event.ACTIVITY_RESUMED)pkg=item.getPackageName();}if(pkg==null||pkg.equals(getPackageName()))return false;ApplicationInfo info=getPackageManager().getApplicationInfo(pkg,0);return info.category==ApplicationInfo.CATEGORY_GAME;}catch(Exception ignored){return false;}}
 public int onStartCommand(Intent i,int flags,int id){return START_STICKY;}
 public void onDestroy(){ui.removeCallbacksAndMessages(null);if(battery!=null)unregisterReceiver(battery);if(island!=null&&wm!=null)wm.removeView(island);current=null;super.onDestroy();}
 public IBinder onBind(Intent i){return null;}
 class Island extends View{
 Paint p=new Paint(3);long start=System.currentTimeMillis();float downY;boolean lastExpanded=false;Island(Context c){super(c);setBackgroundColor(Color.TRANSPARENT);setLayerType(View.LAYER_TYPE_HARDWARE,null);}
 void fill(Canvas c,int color){p.setColor(color);p.setStyle(Paint.Style.FILL);p.setShader(null);}
 void text(Canvas c,String s,float x,float y,float size,int color){fill(c,color);p.setTextSize(size);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));c.drawText(s,x,y,p);}
 protected void onDraw(Canvas canvas){super.onDraw(canvas);float sc=getResources().getDisplayMetrics().density;canvas.save();canvas.scale(sc,sc);float w=getWidth()/sc;float h=getHeight()/sc;float cx=w/2;long now=System.currentTimeMillis();float pulse=(float)Math.sin(now/290.0);
 float iw=expanded?Math.min(310,w-10):112,ih=expanded?136:35;float left=cx-iw/2,top=0;
 fill(canvas,0xff020204);p.clearShadowLayer();canvas.drawRoundRect(left,top,left+iw,top+ih,expanded?29:19,expanded?29:19,p);
 fill(canvas,0xffbd252a);canvas.drawCircle(cx+(expanded?iw/2-24:34),top+17,expanded?2.8f:2.5f+pulse*.5f,p);
 if(expanded){
  float t=(now-start)/190f;fill(canvas,0xff17171b);p.setStrokeWidth(1.3f);p.setStyle(Paint.Style.STROKE);
  canvas.drawRoundRect(left+1,top+1,left+iw-1,top+ih-1,28,28,p);p.setStyle(Paint.Style.FILL);
  if(now-start<1200){for(int i=0;i<6;i++){float angle=(float)(i*Math.PI/3+t*.1);float reach=23+(float)(18*Math.sin(t+i));float px=cx+(float)Math.cos(angle)*(iw/2+reach),py=top+ih/2+(float)Math.sin(angle)*(ih/2+reach);p.setColor(0xff08080a);p.setStrokeWidth(3.2f);canvas.drawLine(cx,top+ih/2,px,py,p);}}
  String mode=playing?"NOW PLAYING":now<msgUntil?"NOTIFICATION":now<chargeUntil?"CHARGING":"SYMBIOTE CORE";
  text(canvas,mode,left+18,top+25,11,0xfffa4248);
  String headline=playing?song:now<msgUntil?msg:charging?"БАТАРЕЯ "+level+"%":"AWAKE";
  if(headline.length()>27)headline=headline.substring(0,27)+"…";
  text(canvas,headline,left+18,top+54,15,0xffffffff);
  String sub=playing?artist:charging?"ENERGY FLOW":"VENOM ISLAND · 01";
  if(sub.length()>32)sub=sub.substring(0,32);
  text(canvas,sub,left+18,top+74,11,0xff88888f);
  if(playing){text(canvas,"◀◀",left+46,top+112,15,-1);text(canvas,"Ⅱ",cx-6,top+112,22,-1);text(canvas,"▶▶",left+iw-77,top+112,15,-1);}
  else{fill(canvas,0xff2e2e33);canvas.drawRoundRect(left+20,top+102,left+iw-20,top+106,3,3,p);fill(canvas,0xffee363a);canvas.drawRoundRect(left+20,top+102,left+20+(iw-40)*(charging?level/100f:.5f),top+106,3,3,p);}
 }else {fill(canvas,0xffee3339);canvas.drawCircle(cx+35,top+17,2.7f+pulse*.6f,p);}
 canvas.restore();postInvalidateDelayed(45);}
 public boolean onTouchEvent(android.view.MotionEvent e){if(e.getAction()==MotionEvent.ACTION_DOWN){downY=e.getY();return true;}if(e.getAction()==MotionEvent.ACTION_UP){if(expanded&&e.getY()-downY<-dp(32)){setExpanded(false);return true;}if(expanded&&playing&&e.getY()>dp(92)){float x=e.getX()/(float)getWidth();media(x<.38?"prev":x>.62?"next":"toggle");return true;}setExpanded(!expanded);return true;}return true;}
 }
}