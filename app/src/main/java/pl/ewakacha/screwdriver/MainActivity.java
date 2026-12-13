package pl.ewakacha.screwdriver;
import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.provider.Settings;
import android.widget.*;
public class MainActivity extends Activity {
 public void onCreate(Bundle b) {
 super.onCreate(b);
 LinearLayout l=new LinearLayout(this); l.setOrientation(1); l.setPadding(32,64,32,32);
 TextView t=new TextView(this); t.setText("Screwdriver 0.4\nRozpoznawanie tekstu"); t.setTextSize(20); l.addView(t);
 Button p=new Button(this); p.setText("Zezwól na nakładkę"); l.addView(p); p.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
 Button s=new Button(this); s.setText("Pokaż ramkę"); l.addView(s); s.setOnClickListener(v->{if(Settings.canDrawOverlays(this)){stopService(new Intent(this,OverlayService.class)); startActivityForResult(((android.media.projection.MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE)).createScreenCaptureIntent(),42);}else Toast.makeText(this,"Najpierw nadaj zgodę",0).show();});
 Button e=new Button(this); e.setText("Schowaj ramkę"); l.addView(e); e.setOnClickListener(v->stopService(new Intent(this,OverlayService.class)));
 setContentView(l);
 }
 protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==42 && result==RESULT_OK && data!=null){Intent i=new Intent(this,OverlayService.class);i.putExtra("consent",data);startForegroundService(i);moveTaskToBack(true);}}
}