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
 LinearLayout l=new LinearLayout(this); l.setOrientation(1); l.setPadding(32,64,32,32);l.setBackgroundColor(0xffeff8f6);
 ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.screwdriver_icon);int size=(int)(88*getResources().getDisplayMetrics().density);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(size,size);lp.gravity=android.view.Gravity.CENTER_HORIZONTAL;l.addView(logo,lp);
 TextView t=new TextView(this); t.setText("Screwdriver 0.7\nSłownik EN–PL"); t.setTextSize(24);t.setGravity(android.view.Gravity.CENTER);t.setTextColor(0xff176e66);t.setPadding(0,20,0,32); l.addView(t);
 Button p=new Button(this); p.setText("Zezwól na nakładkę"); l.addView(p); p.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))));
 Button s=new Button(this); s.setText("Pokaż ramkę"); l.addView(s); s.setOnClickListener(v->{if(Settings.canDrawOverlays(this)){stopService(new Intent(this,OverlayService.class)); startActivityForResult(captureIntent(),42);}else Toast.makeText(this,"Najpierw nadaj zgodę",0).show();});
 Button e=new Button(this); e.setText("Schowaj ramkę"); l.addView(e); e.setOnClickListener(v->stopService(new Intent(this,OverlayService.class)));
 Button sync=new Button(this);sync.setText("Odśwież moje słowa");l.addView(sync);sync.setOnClickListener(v->{sync.setEnabled(false);new Thread(()->{boolean ok=false;java.io.File temp=new java.io.File(getFilesDir(),"moje_slowa.tmp");try{java.net.HttpURLConnection conn=(java.net.HttpURLConnection)new java.net.URL("https://raw.githubusercontent.com/ewakacha/screwdriver/main/moje_slowa.txt").openConnection();conn.setConnectTimeout(10000);conn.setReadTimeout(10000);conn.setUseCaches(false);try(java.io.InputStream in=conn.getInputStream();java.io.OutputStream out=new java.io.FileOutputStream(temp)){byte[] buf=new byte[4096];int n,total=0;while((n=in.read(buf))!=-1){total+=n;if(total>1000000)throw new java.io.IOException("limit");out.write(buf,0,n);}}finally{conn.disconnect();}ok=temp.renameTo(new java.io.File(getFilesDir(),"moje_slowa.txt"));}catch(Exception ignored){}final boolean success=ok;runOnUiThread(()->{sync.setEnabled(true);Toast.makeText(this,success?"Słowniczek odświeżony":"Nie udało się pobrać słowniczka",Toast.LENGTH_SHORT).show();});}).start();});
 TextView info=new TextView(this);info.setText("Źródła, licencje i prywatność");info.setPadding(0,24,0,24);l.addView(info);info.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Źródła i prywatność").setMessage("Dane: współtwórcy polskiego Wikisłownika (pl.wiktionary.org), surowa ekstrakcja Kaikki.org. CC BY-SA 4.0: https://creativecommons.org/licenses/by-sa/4.0/ . Zmiany: wybór pól, indeks SQLite i prezentacja. Baza na tej samej licencji. Szczegóły i źródła: https://github.com/ewakacha/screwdriver/blob/main/DICTIONARY-LICENSE.md . Przycisk odświeżania pobiera publiczny plik słów z GitHuba, nie wysyła odczytanego tekstu. OCR Google ML Kit działa lokalnie; biblioteka może zbierać dane diagnostyczne.").setPositiveButton("OK",null).show());
 ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(l);setContentView(scroll);
 }
 private Intent captureIntent(){android.media.projection.MediaProjectionManager manager=(android.media.projection.MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);if(Build.VERSION.SDK_INT>=34)return manager.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay());return manager.createScreenCaptureIntent();}
 protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==42 && result==RESULT_OK && data!=null){Intent i=new Intent(this,OverlayService.class);i.putExtra("consent",data);startForegroundService(i);moveTaskToBack(true);}}
}