package pl.ewakacha.screwdriver;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
public class OverlayService extends Service {
 WindowManager wm; View frame; TextView grip; WindowManager.LayoutParams fp,gp;
 int x,y,w,h; float downX,downY; int startX,startY;
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 WindowManager.LayoutParams params(int width,int height,int flags){
 WindowManager.LayoutParams p=new WindowManager.LayoutParams(width,height,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,flags|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
 p.gravity=Gravity.TOP|Gravity.LEFT; return p;
 }
 public IBinder onBind(Intent i){return null;}
 public void onCreate(){super.onCreate(); wm=(WindowManager)getSystemService(WINDOW_SERVICE);
 x=dp(24);y=dp(150);w=dp(180);h=dp(34);
 frame=new View(this){Paint p=new Paint(3); protected void onDraw(Canvas c){p.setColor(0xff248d80);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));c.drawRoundRect(dp(1),dp(1),getWidth()-dp(1),getHeight()-dp(1),dp(4),dp(4),p);}};
 fp=params(w,h,WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);fp.alpha=0.65f;fp.x=x;fp.y=y;wm.addView(frame,fp);
 grip=new TextView(this);grip.setText("↕");grip.setTextSize(22);grip.setGravity(Gravity.CENTER);grip.setTextColor(0xffffffff);grip.setBackgroundColor(0x99248d80);
 gp=params(dp(38),dp(44),0);gp.x=x+w;gp.y=y;wm.addView(grip,gp);
 grip.setOnTouchListener((v,e)->{switch(e.getActionMasked()){
 case MotionEvent.ACTION_DOWN: downX=e.getRawX();downY=e.getRawY();startX=x;startY=y;return true;
 case MotionEvent.ACTION_MOVE: android.util.DisplayMetrics m=new android.util.DisplayMetrics();wm.getDefaultDisplay().getMetrics(m);x=Math.max(0,Math.min(m.widthPixels-w-dp(38),startX+Math.round(e.getRawX()-downX)));y=Math.max(0,Math.min(m.heightPixels-dp(80),startY+Math.round(e.getRawY()-downY)));fp.x=x;fp.y=y;gp.x=x+w;gp.y=y;wm.updateViewLayout(frame,fp);wm.updateViewLayout(grip,gp);return true;
 case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:return true;
 }return false;});
 }
 public void onDestroy(){if(frame!=null)wm.removeView(frame);if(grip!=null)wm.removeView(grip);super.onDestroy();}
}