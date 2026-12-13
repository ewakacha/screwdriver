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
 TextView t=new TextView(this); t.setText("Screwdriver 0.3\nRamka testowa"); t.setTextSize(20); l.addView(t);
 Button p=new Button(this); p.setText("Zezwól na nakładkę"); l.addView(p); p.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
 Button s=new Button(this); s.setText("Pokaż ramkę"); l.addView(s); s.setOnClickListener(v->{if(Settings.canDrawOverlays(this)){startService(new Intent(this,OverlayService.class)); moveTaskToBack(true);}else Toast.makeText(this,"Najpierw nadaj zgodę",0).show();});
 Button e=new Button(this); e.setText("Schowaj ramkę"); l.addView(e); e.setOnClickListener(v->stopService(new Intent(this,OverlayService.class)));
 setContentView(l);
 }
}