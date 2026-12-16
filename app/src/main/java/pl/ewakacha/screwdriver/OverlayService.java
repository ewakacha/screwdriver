package pl.ewakacha.screwdriver;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class OverlayService extends Service {
    WindowManager wm;
    View frame;
    LinearLayout controls;
    WindowManager.LayoutParams fp, gp;
    int x,y,w,h;
    boolean left;
    float downX,downY;
    int startX,startY,startW,startH;
    android.media.projection.MediaProjection projection;
    android.hardware.display.VirtualDisplay display;
    android.media.ImageReader reader;
    final Handler handler = new Handler(Looper.getMainLooper());
    final ExecutorService dictionaryWorker = Executors.newSingleThreadExecutor();
    com.google.mlkit.vision.text.TextRecognizer recognizer;
    View bubble;
    TextView waitingLabel;
    boolean pinned, held, pressed, moved, destroyed;
    int generation, dotStep;
    long pressedAt;

    // Rozróżniamy przytrzymanie od przeciągania, ale sygnał reakcji
    // pokazujemy już przy ACTION_DOWN, bez oczekiwania na OCR.
    final Runnable hold = () -> {
        if (pressed && !moved && !destroyed) {
            held = true;
            readText();
        }
    };
    final Runnable animateDots = new Runnable() {
        public void run() {
            if (waitingLabel == null || !pressed || destroyed) return;
            dotStep = (dotStep+1)%3;
            waitingLabel.setText(dotStep==0?"•":dotStep==1?"• •":"• • •");
            handler.postDelayed(this, 250);
        }
    };

    public int onStartCommand(Intent i,int flags,int id) {
        if(i==null){stopSelf();return START_NOT_STICKY;}
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("ocr","Screwdriver",NotificationManager.IMPORTANCE_LOW));
        startForeground(1,new Notification.Builder(this,"ocr").setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle("Screwdriver").setContentText("Odczyt ekranu aktywny").build());
        try {
            Intent consent=i.getParcelableExtra("consent");
            projection=getSystemService(android.media.projection.MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,consent);
            projection.registerCallback(new android.media.projection.MediaProjection.Callback(){public void onStop(){stopSelf();}},handler);
            android.util.DisplayMetrics m=new android.util.DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(m);
            reader=android.media.ImageReader.newInstance(m.widthPixels,m.heightPixels,PixelFormat.RGBA_8888,2);
            reader.setOnImageAvailableListener(q->{
                if(!held && !destroyed) {
                    try(android.media.Image im=q.acquireLatestImage()){} catch(IllegalStateException ignored){}
                }
            },handler);
            display=projection.createVirtualDisplay("Screwdriver",m.widthPixels,m.heightPixels,m.densityDpi,
                android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);
            recognizer=com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS);

            // Przygotowujemy oba mechanizmy, zanim użytkownik dotknie uchwytu.
            dictionaryWorker.execute(()->Dictionary.warmUp(getApplicationContext()));
            Bitmap blank=Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888);
            blank.eraseColor(Color.WHITE);
            try {
                recognizer.process(com.google.mlkit.vision.common.InputImage.fromBitmap(blank,0))
                    .addOnCompleteListener(task->blank.recycle());
            } catch (Exception e) {
                blank.recycle();
            }
        } catch(Exception e) {
            Toast.makeText(this,"Nie można uruchomić odczytu",Toast.LENGTH_LONG).show();
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    void removeBubble() {
        handler.removeCallbacks(animateDots);
        waitingLabel=null;
        if(bubble!=null) {
            wm.removeView(bubble);
            bubble=null;
        }
    }
    void hideBubble() {
        generation++;
        pressed=false;
        held=false;
        pinned=false;
        removeBubble();
    }
    void releaseBubble() {
        if(pinned) {
            pressed=false;
            held=false;
            generation++;
        } else hideBubble();
    }
    TextView bubbleLabel(CharSequence text) {
        TextView label=new TextView(this);
        label.setTextColor(0xff222222);
        label.setBackgroundColor(0xffe6f4f1);
        label.setPadding(dp(10),dp(8),dp(10),dp(8));
        label.setTextSize(16);
        label.setText(text);
        return label;
    }

    int bottomLimit() {
        android.util.DisplayMetrics m=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getMetrics(m);
        return m.heightPixels-dp(48);
    }
    int controlsBottom() { return y+h+controlsGap()+controlsHeight(); }
    int controlsWidth() { return dp(38); }
    int controlsHeight() { return dp(36)*4; }
    int controlsGap() { return dp(2); }
    int controlsReserve() { return controlsGap()+controlsHeight(); }
    int controlsX(int screenWidth) {
        return Math.max(0,Math.min(left?x:x+w-controlsWidth(),screenWidth-controlsWidth()));
    }

    void showWaiting() {
        removeBubble();
        dotStep=2;
        waitingLabel=bubbleLabel("• • •");
        waitingLabel.setGravity(Gravity.CENTER);
        waitingLabel.setTextColor(0xff176e66);
        waitingLabel.setContentDescription("Szukam tłumaczenia");
        bubble=waitingLabel;
        android.util.DisplayMetrics m=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getMetrics(m);
        int width=dp(80),height=dp(38),gap=dp(4);
        WindowManager.LayoutParams p=params(width,height,WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        p.alpha=.85f;
        p.x=Math.max(0,Math.min(x+(w-width)/2,m.widthPixels-width));
        p.y=y>=height+gap?y-height-gap:Math.min(bottomLimit()-height,controlsBottom()+gap);
        p.y=Math.max(0,p.y);
        wm.addView(bubble,p);
        handler.postDelayed(animateDots,250);
    }

    void showBubble(CharSequence text) {
        if(!held || destroyed)return;
        removeBubble();
        TextView label=bubbleLabel(text);
        android.util.DisplayMetrics m=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getMetrics(m);
        int width=m.widthPixels-dp(16),bottom=bottomLimit(),gap=dp(4);
        label.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        int bh=label.getMeasuredHeight();
        int below=Math.max(0,bottom-controlsBottom()-gap),above=Math.max(0,y-gap);
        boolean useBelow=bh>above;
        pinned=bh>Math.max(above,below);
        int height=bh;
        if(pinned) {
            LinearLayout panel=new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            TextView close=new TextView(this);
            close.setText("×");close.setTextSize(26);close.setGravity(Gravity.CENTER);
            close.setTextColor(0xff176e66);close.setBackgroundColor(0xffb9ded2);
            close.setContentDescription("Zamknij tłumaczenie");
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(48),dp(48));
            cp.gravity=Gravity.RIGHT;
            panel.addView(close,cp);
            close.setOnClickListener(v->hideBubble());
            ScrollView scroll=new ScrollView(this);
            scroll.setFillViewport(false);
            scroll.addView(label);
            height=Math.max(dp(96),bottom-dp(16));
            panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            bubble=panel;
        } else bubble=label;
        WindowManager.LayoutParams p=params(width,height,pinned?0:WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        p.alpha=pinned?1f:.85f;
        p.x=dp(8);
        p.y=pinned?dp(8):(useBelow?controlsBottom()+gap:Math.max(0,y-bh-gap));
        wm.addView(bubble,p);
    }

    boolean current(int token) { return !destroyed && held && generation==token; }

    void readText() {
        final int token=++generation;
        if(reader==null||recognizer==null){showBubble("Brak obrazu");return;}
        try(android.media.Image im=reader.acquireLatestImage()) {
            if(im==null) {
                handler.postDelayed(()->{if(current(token))readText();},50);
                return;
            }
            android.media.Image.Plane plane=im.getPlanes()[0];
            int stride=plane.getRowStride()/plane.getPixelStride();
            Bitmap full=Bitmap.createBitmap(stride,im.getHeight(),Bitmap.Config.ARGB_8888);
            full.copyPixelsFromBuffer(plane.getBuffer());
            int[] pos=new int[2];frame.getLocationOnScreen(pos);
            int l=Math.max(0,pos[0]+dp(2)),t=Math.max(0,pos[1]+dp(2));
            int cw=Math.min(w-dp(4),im.getWidth()-l),ch=Math.min(h-dp(4),im.getHeight()-t);
            if(cw<=0||ch<=0){full.recycle();showBubble("Poza ekranem");return;}
            Bitmap crop=Bitmap.createBitmap(full,l,t,cw,ch);
            if(crop!=full)full.recycle();
            final long ocrStart=SystemClock.elapsedRealtime();
            try {
                recognizer.process(com.google.mlkit.vision.common.InputImage.fromBitmap(crop,0))
                    .addOnSuccessListener(result->{
                        if(!current(token))return;
                        String raw=result.getText();
                        if(raw.isEmpty()){showBubble("Nie rozpoznano tekstu");return;}
                        long ocrMs=SystemClock.elapsedRealtime()-ocrStart;
                        dictionaryWorker.execute(()->{
                            long lookupStart=SystemClock.elapsedRealtime();
                            CharSequence translation=Dictionary.lookup(getApplicationContext(),raw);
                            long lookupMs=SystemClock.elapsedRealtime()-lookupStart;
                            handler.post(()->{
                                if(current(token)){
                                    // Diagnostyka wyłącznie czasu działania, bez odczytanych słów.
                                    android.util.Log.d("Screwdriver","OCR "+ocrMs+" ms; słownik "+lookupMs+
                                        " ms; razem "+(SystemClock.elapsedRealtime()-pressedAt)+" ms");
                                    showBubble(translation);
                                }
                            });
                        });
                    })
                    .addOnFailureListener(e->{if(current(token))showBubble("Błąd odczytu");})
                    .addOnCompleteListener(task->crop.recycle());
            } catch(Exception e) { crop.recycle();throw e; }
        } catch(Exception e){if(current(token))showBubble("Błąd obrazu");}
    }

    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    WindowManager.LayoutParams params(int width,int height,int flags) {
        WindowManager.LayoutParams p=new WindowManager.LayoutParams(width,height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        p.gravity=Gravity.TOP|Gravity.LEFT;return p;
    }
    public IBinder onBind(Intent i){return null;}

    void clamp() {
        android.util.DisplayMetrics m=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getMetrics(m);
        // Uchwyt jest POD ramką: obie pionowe krawędzie ekranu są dostępne.
        w=Math.max(dp(40),Math.min(w,m.widthPixels));
        h=Math.max(dp(24),Math.min(h,bottomLimit()-controlsReserve()));
        x=Math.max(0,Math.min(x,m.widthPixels-w));
        y=Math.max(0,Math.min(y,bottomLimit()-h-controlsReserve()));
    }
    void refresh() {
        clamp();
        fp.x=x;fp.y=y;fp.width=w;fp.height=h;
        android.util.DisplayMetrics m=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getMetrics(m);
        gp.x=controlsX(m.widthPixels);gp.y=y+h+controlsGap();
        wm.updateViewLayout(frame,fp);
        wm.updateViewLayout(controls,gp);
    }
    void save() {
        getSharedPreferences("frame",0).edit().putInt("x",x).putInt("y",y)
            .remove("w").remove("h").putBoolean("left",left).apply();
    }
    // Rysowane ikony: wspólna grubość, zaokrąglone końce i
    // stałe pole dotyku, niezależne od czcionki systemowej.
    private static final int SCALE=0,MOVE=1,SIDE=2,CLOSE=3;
    private void iconPath(Canvas c,Paint p,float... points) {
        Path path=new Path();
        path.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)path.lineTo(points[i],points[i+1]);
        c.drawPath(path,p);
    }
    View button(int symbol,String desc) {
        View t=new View(this){
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public CharSequence getAccessibilityClassName(){return "android.widget.Button";}
            @Override protected void onDraw(Canvas c) {
                super.onDraw(c);
                float size=dp(23),scale=size/24f;
                c.save();
                c.translate((getWidth()-size)/2f,(getHeight()-size)/2f);
                c.scale(scale,scale);
                paint.setColor(Color.WHITE);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2.15f);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                switch(symbol) {
                    case SCALE:
                        // Zawsze skierowana ku narożnikowi, który się rozciąga.
                        if(left){c.translate(24,0);c.scale(-1,1);}
                        iconPath(c,paint,4,11,4,4,11,4);
                        iconPath(c,paint,9,9,20,20);
                        iconPath(c,paint,13,20,20,20,20,13);
                        break;
                    case MOVE:
                        iconPath(c,paint,12,3,12,21);
                        iconPath(c,paint,3,12,21,12);
                        iconPath(c,paint,8,7,12,3,16,7);
                        iconPath(c,paint,8,17,12,21,16,17);
                        iconPath(c,paint,7,8,3,12,7,16);
                        iconPath(c,paint,17,8,21,12,17,16);
                        break;
                    case SIDE:
                        iconPath(c,paint,4,8,20,8);
                        iconPath(c,paint,16,4,20,8,16,12);
                        iconPath(c,paint,20,16,4,16);
                        iconPath(c,paint,8,12,4,16,8,20);
                        break;
                    case CLOSE:
                        iconPath(c,paint,6,6,18,18);
                        iconPath(c,paint,18,6,6,18);
                        break;
                }
                c.restore();
            }
        };
        t.setContentDescription(desc);
        t.setClickable(true);
        controls.addView(t,new LinearLayout.LayoutParams(controlsWidth(),dp(36)));
        return t;
    }
    void drag(View t,boolean resize) {
        t.setOnTouchListener((v,e)->{
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    hideBubble();
                    downX=e.getRawX();downY=e.getRawY();
                    startX=x;startY=y;startW=w;startH=h;moved=false;
                    if(!resize) {
                        pressed=true;
                        pressedAt=SystemClock.elapsedRealtime();
                        showWaiting();
                        handler.postDelayed(hold,350);
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    int dx=Math.round(e.getRawX()-downX),dy=Math.round(e.getRawY()-downY);
                    if(!resize&&!moved){
                        if(Math.abs(dx)<dp(8)&&Math.abs(dy)<dp(8))return true;
                        moved=true;handler.removeCallbacks(hold);hideBubble();
                    }
                    if(resize){
                        android.util.DisplayMetrics m=new android.util.DisplayMetrics();
                        wm.getDefaultDisplay().getMetrics(m);
                        int maxW=left?startX+startW:m.widthPixels-startX;
                        w=Math.max(dp(40),Math.min(maxW,startW+(left?-dx:dx)));
                        h=Math.max(dp(24),Math.min(bottomLimit()-startY-controlsReserve(),startH+dy));
                        if(left)x=startX+startW-w;
                    }else{x=startX+dx;y=startY+dy;}
                    refresh();return true;
                case MotionEvent.ACTION_UP:
                    handler.removeCallbacks(hold);releaseBubble();save();return true;
                case MotionEvent.ACTION_CANCEL:
                    handler.removeCallbacks(hold);hideBubble();save();return true;
            }
            return false;
        });
    }

    public void onCreate() {
        super.onCreate();
        wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        android.content.SharedPreferences p=getSharedPreferences("frame",0);
        x=p.getInt("x",dp(24));y=p.getInt("y",dp(150));
        // Przy każdym pokazaniu ramki wracamy do szerokiego pola na tekst.
        // Zachowujemy miejsce i stronę uchwytu, nie ostatni rozmiar.
        w=dp(304);h=dp(72);
        left=p.getBoolean("left",false);clamp();
        frame=new View(this){
            Paint p=new Paint(3);
            protected void onDraw(Canvas c) {
                p.setColor(0xff248d80);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));
                c.drawRoundRect(dp(1),dp(1),getWidth()-dp(1),getHeight()-dp(1),dp(4),dp(4),p);
            }
        };
        fp=params(w,h,WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        fp.alpha=.65f;fp.x=x;fp.y=y;
        wm.addView(frame,fp);
        controls=new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable strip=new android.graphics.drawable.GradientDrawable();
        strip.setColor(0xb3248d80);
        strip.setCornerRadius(dp(5));
        controls.setBackground(strip);
        drag(button(SCALE,"Zmień rozmiar ramki"),true);
        drag(button(MOVE,"Przesuń ramkę / przytrzymaj, aby tłumaczyć"),false);
        button(SIDE,"Zmień stronę uchwytu").setOnClickListener(v->{
            hideBubble();left=!left;refresh();controls.getChildAt(0).invalidate();save();
        });
        button(CLOSE,"Zamknij ramkę").setOnClickListener(v->{save();stopSelf();});
        android.util.DisplayMetrics m=new android.util.DisplayMetrics();
        wm.getDefaultDisplay().getMetrics(m);
        gp=params(controlsWidth(),controlsHeight(),0);
        gp.x=controlsX(m.widthPixels);gp.y=y+h+controlsGap();
        wm.addView(controls,gp);
    }

    public void onDestroy() {
        destroyed=true;
        handler.removeCallbacksAndMessages(null);
        hideBubble();
        dictionaryWorker.shutdownNow();
        if(display!=null)display.release();
        if(reader!=null)reader.close();
        if(projection!=null)projection.stop();
        if(recognizer!=null)recognizer.close();
        save();
        if(frame!=null)wm.removeView(frame);
        if(controls!=null)wm.removeView(controls);
        super.onDestroy();
    }
}
