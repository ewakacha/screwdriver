package pl.ewakacha.screwdriver;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
public class OverlayService extends Service {
 WindowManager wm; View frame; LinearLayout controls; WindowManager.LayoutParams fp,gp;
 int x,y,w,h; boolean left; float downX,downY; int startX,startY,startW,startH;
 android.media.projection.MediaProjection projection;
 android.hardware.display.VirtualDisplay display;
 android.media.ImageReader reader;
 android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
 com.google.mlkit.vision.text.TextRecognizer recognizer;
 View bubble; boolean pinned, held, moved; int generation;
 Runnable hold=()->{held=true;readText();};
 public int onStartCommand(Intent i,int flags,int id){
 if(i==null){stopSelf();return START_NOT_STICKY;}
 NotificationManager nm=getSystemService(NotificationManager.class);
 nm.createNotificationChannel(new NotificationChannel("ocr","Screwdriver",NotificationManager.IMPORTANCE_LOW));
 startForeground(1,new Notification.Builder(this,"ocr").setSmallIcon(android.R.drawable.ic_menu_search).setContentTitle("Screwdriver").setContentText("Odczyt ekranu aktywny").build());
 try{
 Intent consent=i.getParcelableExtra("consent");
 projection=getSystemService(android.media.projection.MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,consent);
 projection.registerCallback(new android.media.projection.MediaProjection.Callback(){public void onStop(){stopSelf();}},handler);
 android.util.DisplayMetrics m=new android.util.DisplayMetrics();wm.getDefaultDisplay().getRealMetrics(m);
 reader=android.media.ImageReader.newInstance(m.widthPixels,m.heightPixels,PixelFormat.RGBA_8888,2);
 reader.setOnImageAvailableListener(q->{if(!held){try(android.media.Image im=q.acquireLatestImage()){} }},handler);
 display=projection.createVirtualDisplay("Screwdriver",m.widthPixels,m.heightPixels,m.densityDpi,android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);
 recognizer=com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS);
 }catch(Exception e){Toast.makeText(this,"Nie można uruchomić odczytu",Toast.LENGTH_LONG).show();stopSelf();}
 return START_NOT_STICKY;
 }
 void hideBubble(){generation++;held=false;pinned=false;if(bubble!=null){wm.removeView(bubble);bubble=null;}}
 void releaseBubble(){if(pinned){held=false;generation++;}else hideBubble();}
 void showBubble(String text){
 if(!held)return;
 if(bubble!=null){wm.removeView(bubble);bubble=null;}
 TextView label=new TextView(this);label.setTextColor(0xff222222);label.setBackgroundColor(0xffe6f4f1);label.setPadding(dp(10),dp(8),dp(10),dp(8));label.setTextSize(16);label.setText(text);
 android.util.DisplayMetrics m=new android.util.DisplayMetrics();wm.getDefaultDisplay().getMetrics(m);
 int width=m.widthPixels-dp(16), bottom=m.heightPixels-dp(48), gap=dp(4);
 label.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
 int bh=label.getMeasuredHeight(), below=Math.max(0,bottom-y-h-gap), above=Math.max(0,y-gap);
 boolean useBelow=bh<=below||below>=above;
 pinned=bh>Math.max(above,below);
 int height=bh;
 if(pinned){
 LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
 TextView close=new TextView(this);close.setText("×");close.setTextSize(26);close.setGravity(Gravity.CENTER);close.setTextColor(0xff176e66);close.setBackgroundColor(0xffb9ded2);close.setContentDescription("Zamknij tłumaczenie");
 LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(48),dp(48));cp.gravity=Gravity.RIGHT;panel.addView(close,cp);close.setOnClickListener(v->hideBubble());
 ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.addView(label);
 height=Math.max(dp(96),bottom-dp(16));panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));bubble=panel;
 }else bubble=label;
 WindowManager.LayoutParams p=params(width,height,pinned?0:WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
 p.alpha=pinned?1f:.85f;p.x=dp(8);p.y=pinned?dp(8):(useBelow?y+h+gap:Math.max(0,y-bh-gap));wm.addView(bubble,p);
 }
 void readText(){int token=++generation;if(reader==null||recognizer==null){showBubble("Brak obrazu");return;}
 try(android.media.Image im=reader.acquireLatestImage()){
 if(im==null){handler.postDelayed(()->{if(held&&generation==token)readText();},100);return;}
 android.media.Image.Plane plane=im.getPlanes()[0];int stride=plane.getRowStride()/plane.getPixelStride();
 Bitmap full=Bitmap.createBitmap(stride,im.getHeight(),Bitmap.Config.ARGB_8888);full.copyPixelsFromBuffer(plane.getBuffer());
 int[] pos=new int[2];frame.getLocationOnScreen(pos);
 int l=Math.max(0,pos[0]+dp(2)),t=Math.max(0,pos[1]+dp(2));
 int cw=Math.min(w-dp(4),im.getWidth()-l),ch=Math.min(h-dp(4),im.getHeight()-t);
 if(cw<=0||ch<=0){full.recycle();showBubble("Poza ekranem");return;}
 Bitmap crop=Bitmap.createBitmap(full,l,t,cw,ch);if(crop!=full)full.recycle();
 recognizer.process(com.google.mlkit.vision.common.InputImage.fromBitmap(crop,0)).addOnSuccessListener(result->{if(held&&generation==token)showBubble(result.getText().isEmpty()?"Nie rozpoznano tekstu":Dictionary.lookup(this,result.getText()));}).addOnFailureListener(e->{if(held&&generation==token)showBubble("Błąd odczytu");}).addOnCompleteListener(task->crop.recycle());
 }catch(Exception e){showBubble("Błąd obrazu");}
 }
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 WindowManager.LayoutParams params(int width,int height,int flags){
 WindowManager.LayoutParams p=new WindowManager.LayoutParams(width,height,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,flags|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
 p.gravity=Gravity.TOP|Gravity.LEFT; return p;
 }
 public IBinder onBind(Intent i){return null;}
 void clamp(){
 android.util.DisplayMetrics m=new android.util.DisplayMetrics();wm.getDefaultDisplay().getMetrics(m);
 w=Math.max(dp(40),Math.min(w,m.widthPixels-dp(40)));
 h=Math.max(dp(24),Math.min(h,m.heightPixels-dp(180)));
 x=Math.max(left?dp(38):0,Math.min(x,m.widthPixels-w-(left?0:dp(38))));
 y=Math.max(0,Math.min(y,m.heightPixels-Math.max(h,dp(144))-dp(48)));
 }
 void refresh(){clamp();fp.x=x;fp.y=y;fp.width=w;fp.height=h;gp.x=left?x-dp(38):x+w;gp.y=y;wm.updateViewLayout(frame,fp);wm.updateViewLayout(controls,gp);}
 void save(){getSharedPreferences("frame",0).edit().putInt("x",x).putInt("y",y).putInt("w",w).putInt("h",h).putBoolean("left",left).apply();}
 TextView button(String s,String desc){TextView t=new TextView(this);t.setText(s);t.setTextSize(20);t.setGravity(Gravity.CENTER);t.setTextColor(0xffffffff);t.setBackgroundColor(0x99248d80);t.setContentDescription(desc);controls.addView(t,new LinearLayout.LayoutParams(dp(38),dp(36)));return t;}
 void drag(TextView t,boolean resize){t.setOnTouchListener((v,e)->{switch(e.getActionMasked()){
 case MotionEvent.ACTION_DOWN:hideBubble();downX=e.getRawX();downY=e.getRawY();startX=x;startY=y;startW=w;startH=h;moved=false;if(!resize)handler.postDelayed(hold,500);return true;
 case MotionEvent.ACTION_MOVE:int dx=Math.round(e.getRawX()-downX),dy=Math.round(e.getRawY()-downY);
 if(!resize&&!moved){if(Math.abs(dx)<dp(8)&&Math.abs(dy)<dp(8))return true;moved=true;handler.removeCallbacks(hold);hideBubble();}if(resize){w=startW+(left?-dx:dx);h=startH+dy;if(left)x=startX+startW-Math.max(dp(40),w);}else{x=startX+dx;y=startY+dy;}refresh();return true;
 case MotionEvent.ACTION_UP:handler.removeCallbacks(hold);releaseBubble();save();return true;
 case MotionEvent.ACTION_CANCEL:handler.removeCallbacks(hold);hideBubble();save();return true;
 }return false;});}
 public void onCreate(){super.onCreate();wm=(WindowManager)getSystemService(WINDOW_SERVICE);
 android.content.SharedPreferences p=getSharedPreferences("frame",0);
 x=p.getInt("x",dp(24));y=p.getInt("y",dp(150));w=p.getInt("w",dp(180));h=p.getInt("h",dp(34));left=p.getBoolean("left",false);clamp();
 frame=new View(this){Paint p=new Paint(3);protected void onDraw(Canvas c){p.setColor(0xff248d80);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));c.drawRoundRect(dp(1),dp(1),getWidth()-dp(1),getHeight()-dp(1),dp(4),dp(4),p);}};
 fp=params(w,h,WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);fp.alpha=0.65f;fp.x=x;fp.y=y;wm.addView(frame,fp);
 controls=new LinearLayout(this);controls.setOrientation(LinearLayout.VERTICAL);
 drag(button("✥","Przesuń ramkę"),false);
 drag(button("↘","Zmień rozmiar ramki"),true);
 button("⇄","Zmień stronę uchwytu").setOnClickListener(v->{hideBubble();left=!left;refresh();save();});
 button("×","Zamknij ramkę").setOnClickListener(v->{save();stopSelf();});
 gp=params(dp(38),dp(144),0);gp.x=left?x-dp(38):x+w;gp.y=y;wm.addView(controls,gp);
 }
 public void onDestroy(){handler.removeCallbacksAndMessages(null);hideBubble();if(display!=null)display.release();if(reader!=null)reader.close();if(projection!=null)projection.stop();if(recognizer!=null)recognizer.close();save();if(frame!=null)wm.removeView(frame);if(controls!=null)wm.removeView(controls);super.onDestroy();}
}