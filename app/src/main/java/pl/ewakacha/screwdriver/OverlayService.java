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
 case MotionEvent.ACTION_DOWN:downX=e.getRawX();downY=e.getRawY();startX=x;startY=y;startW=w;startH=h;return true;
 case MotionEvent.ACTION_MOVE:int dx=Math.round(e.getRawX()-downX),dy=Math.round(e.getRawY()-downY);
 if(resize){w=startW+(left?-dx:dx);h=startH+dy;if(left)x=startX+startW-Math.max(dp(40),w);}else{x=startX+dx;y=startY+dy;}refresh();return true;
 case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:save();return true;
 }return false;});}
 public void onCreate(){super.onCreate();wm=(WindowManager)getSystemService(WINDOW_SERVICE);
 android.content.SharedPreferences p=getSharedPreferences("frame",0);
 x=p.getInt("x",dp(24));y=p.getInt("y",dp(150));w=p.getInt("w",dp(180));h=p.getInt("h",dp(34));left=p.getBoolean("left",false);clamp();
 frame=new View(this){Paint p=new Paint(3);protected void onDraw(Canvas c){p.setColor(0xff248d80);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));c.drawRoundRect(dp(1),dp(1),getWidth()-dp(1),getHeight()-dp(1),dp(4),dp(4),p);}};
 fp=params(w,h,WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);fp.alpha=0.65f;fp.x=x;fp.y=y;wm.addView(frame,fp);
 controls=new LinearLayout(this);controls.setOrientation(LinearLayout.VERTICAL);
 drag(button("✥","Przesuń ramkę"),false);
 drag(button("↘","Zmień rozmiar ramki"),true);
 button("⇄","Zmień stronę uchwytu").setOnClickListener(v->{left=!left;refresh();save();});
 button("×","Zamknij ramkę").setOnClickListener(v->{save();stopSelf();});
 gp=params(dp(38),dp(144),0);gp.x=left?x-dp(38):x+w;gp.y=y;wm.addView(controls,gp);
 }
 public void onDestroy(){save();if(frame!=null)wm.removeView(frame);if(controls!=null)wm.removeView(controls);super.onDestroy();}
}