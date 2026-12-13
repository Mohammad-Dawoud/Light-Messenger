package ps.edu.lightmessenger;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.InputFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.view.Gravity;
import android.widget.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {
    private static final int MAX_LEN = 32;
    private static final int INK = 0xff162b3d, MUTED = 0xff526779, TEAL = 0xff087e83;
    private static final int BG = 0xffeff5f7, WHITE = 0xffffffff;
    private static final int[] PERIODS = {50,30,20};
    private static final int[] RATE_MARKERS = {300,200,100};
    private static final int[] TRAIN = {0x55,0xAA,0x00,0xFF};
    private CameraManager camera;
    private EditText input;
    private TextView counter, binary, status, elapsed, lcdPreview, estimate;
    private Spinner speed;
    private Button send, cancel;
    private CheckBox shield;
    private ProgressBar progress;
    private volatile Thread worker;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;
    }
    private GradientDrawable shape(int fill,int radius,int stroke){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(radius));
        if(stroke!=0)g.setStroke(dp(1),stroke);return g;
    }
    private LinearLayout card(LinearLayout root){
        LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18),dp(16),dp(18),dp(16));c.setBackground(shape(WHITE,18,0xffdbe6eb));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(14);root.addView(c,lp);return c;
    }
    private void heading(LinearLayout parent,String text){
        TextView t=label(text,18,INK);t.setTypeface(null,Typeface.BOLD);parent.addView(t);
    }
    private void caption(LinearLayout parent,String text){
        TextView t=label(text,13,MUTED);t.setPadding(0,dp(5),0,dp(8));parent.addView(t);
    }
    private Button button(String title,boolean primary){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(16);
        b.setMinHeight(dp(52));b.setTextColor(primary?WHITE:TEAL);
        b.setBackgroundTintList(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xffa9b9bf,primary?TEAL:0xffe5f1f2}));
        return b;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(0xff12374b);getWindow().setNavigationBarColor(0xff12374b);
        camera=(CameraManager)getSystemService(Context.CAMERA_SERVICE);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(BG);root.setPadding(dp(16),dp(18),dp(16),dp(24));scroll.addView(root);
        LinearLayout hero=new LinearLayout(this);hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(shape(0xff12374b,20,0));hero.setPadding(dp(20),dp(22),dp(20),dp(20));
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.bottomMargin=dp(14);root.addView(hero,hp);
        TextView badge=label("LIGHT MESSENGER  /  v0.3",12,0xff9ce5df);
        badge.setTextDirection(View.TEXT_DIRECTION_LTR);badge.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);hero.addView(badge);
        TextView title=label("المراسلة بالضوء",29,WHITE);title.setTypeface(null,Typeface.BOLD);hero.addView(title);
        TextView sub=label("أرسل نصاً عبر فلاش الهاتف إلى شاشة الأردوينو، دون إنترنت أو اتصال لاسلكي تقليدي.",15,0xffdcecf0);hero.addView(sub);

        LinearLayout compose=card(root);heading(compose,"01  |  رسالتك");
        caption(compose,"حتى 32 حرفاً إنجليزياً أو رقماً أو رمزاً قابلاً للطباعة.");
        input=new EditText(this);input.setSingleLine(true);input.setTextDirection(View.TEXT_DIRECTION_LTR);
        input.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);input.setHint("Hello World!");
        input.setTextSize(18);input.setTextColor(INK);input.setHintTextColor(MUTED);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_LEN)});
        input.setBackground(shape(0xfff6fafb,12,0xffbfd4dc));input.setPadding(dp(12),dp(12),dp(12),dp(12));
        compose.addView(input,new LinearLayout.LayoutParams(-1,-2));
        counter=label("0 / "+MAX_LEN,13,MUTED);counter.setGravity(Gravity.LEFT);compose.addView(counter);
        caption(compose,"معاينة شاشة LCD 16 × 2");
        lcdPreview=label("",16,0xffc6f8fa);
        lcdPreview.setTypeface(Typeface.MONOSPACE);lcdPreview.setTextDirection(View.TEXT_DIRECTION_LTR);
        lcdPreview.setGravity(Gravity.CENTER);lcdPreview.setPadding(dp(8),dp(14),dp(8),dp(14));
        lcdPreview.setBackground(shape(0xff123e76,8,0xff226644));compose.addView(lcdPreview,new LinearLayout.LayoutParams(-1,-2));
        caption(compose,"هذه معاينة محلية وليست تأكيداً على الاستلام.");

        LinearLayout settings=card(root);heading(settings,"02  |  سرعة النقل");
        speed=new Spinner(this);
        String[] modes={"آمن • 50 ms / 20 bps","عادي • 30 ms / 33.3 bps","سريع • 20 ms / 50 bps"};
        ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,modes);ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);speed.setAdapter(ad);speed.setSelection(1);
        speed.setMinimumHeight(dp(48));settings.addView(speed,new LinearLayout.LayoutParams(-1,-2));
        estimate=label("",13,MUTED);settings.addView(estimate);
        caption(settings,"العادي موصى به؛ السريع تجريبي وقد يتطلب إعادة الإرسال.");
        speed.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int pos,long id){updateEstimate();}
            public void onNothingSelected(AdapterView<?> p){}
        });

        LinearLayout transmitCard=card(root);heading(transmitCard,"03  |  الإرسال");
        shield=new CheckBox(this);shield.setText("الفلاش محجوب عن أعين الأشخاص");shield.setTextColor(INK);shield.setButtonTintList(ColorStateList.valueOf(TEAL));transmitCard.addView(shield);
        send=button("إرسال الرسالة",true);transmitCard.addView(send,new LinearLayout.LayoutParams(-1,-2));
        cancel=button("إلغاء الإرسال",false);cancel.setEnabled(false);transmitCard.addView(cancel,new LinearLayout.LayoutParams(-1,-2));
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgressTintList(ColorStateList.valueOf(TEAL));transmitCard.addView(progress,new LinearLayout.LayoutParams(-1,dp(10)));
        status=label("جاهز للإرسال",16,INK);status.setPadding(0,dp(10),0,0);transmitCard.addView(status);
        elapsed=label("",13,MUTED);transmitCard.addView(elapsed);

        LinearLayout learn=card(root);heading(learn,"كيف تنتقل الرسالة؟");
        caption(learn,"نص ASCII ← نبضات ضوئية ← مستشعر LDR ← تحقق CRC-8 ← شاشة LCD");
        Button toggle=button("عرض التمثيل الثنائي",false);learn.addView(toggle,new LinearLayout.LayoutParams(-1,-2));
        binary=label("—",13,INK);binary.setTypeface(Typeface.MONOSPACE);binary.setTextDirection(View.TEXT_DIRECTION_LTR);binary.setGravity(Gravity.LEFT);binary.setTextIsSelectable(true);binary.setVisibility(View.GONE);learn.addView(binary);
        toggle.setOnClickListener(v->{boolean show=binary.getVisibility()!=View.VISIBLE;binary.setVisibility(show?View.VISIBLE:View.GONE);toggle.setText(show?"إخفاء التمثيل الثنائي":"عرض التمثيل الثنائي");});
        caption(learn,"اتصال أحادي الاتجاه: الهاتف لا يتلقى تأكيد الاستلام. تحقق من شاشة المستقبل.");
        input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){preview();}public void afterTextChanged(Editable e){}});
        send.setOnClickListener(v->request());cancel.setOnClickListener(v->stop());
        setContentView(scroll);preview();
    }
    private static String padRow(String s){return String.format(Locale.US,"%-16s",s);}
    private void updateEstimate(){
        if(estimate==null||input==null||speed==null)return;
        int n=input.length(), m=speed.getSelectedItemPosition();
        if(n==0||m<0){estimate.setText("أدخل رسالة لحساب زمن الإرسال.");return;}
        double seconds=(1900+RATE_MARKERS[m]+(n+7)*11*PERIODS[m])/1000.0;
        estimate.setText(String.format(Locale.US,"الزمن النظري للحزمة: %.1f ثانية",seconds));
    }
    private void preview(){
        String s=input.getText().toString();counter.setText(s.length()+" / "+MAX_LEN);
        updateEstimate();
        StringBuilder out=new StringBuilder();
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c<32||c>126){binary.setText("يدعم الإصدار الحالي ASCII القابل للطباعة فقط.");lcdPreview.setText("ASCII ONLY\n");return;}
            if(i>0)out.append(i%4==0?"\n":" ");
            out.append(String.format(Locale.US,"%8s",Integer.toBinaryString(c)).replace(' ','0'));
        }
        int cut=Math.min(16,s.length());
        lcdPreview.setText(padRow(s.substring(0,cut))+"\n"+padRow(s.substring(cut)));
        binary.setText(out.length()==0?"—":out.toString());
    }
    private void request(){
        if(worker!=null)return;
        String s=input.getText().toString();
        if(s.length()<1||s.length()>MAX_LEN){status.setText("أدخل من 1 إلى 32 حرفاً.");return;}
        for(int i=0;i<s.length();i++)if(s.charAt(i)<32||s.charAt(i)>126){status.setText("النص يجب أن يحتوي على أحرف ASCII قابلة للطباعة فقط.");return;}
        if(!shield.isChecked()){status.setText("احجب ضوء الفلاش عن العين أولاً.");return;}
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.CAMERA},7);return;}
        final byte[] payload=s.getBytes(StandardCharsets.US_ASCII);
        final int mode=speed.getSelectedItemPosition();
        setBusy(true);progress.setProgress(0);elapsed.setText("");status.setText("جارٍ المعايرة والإرسال...");
        worker=new Thread(()->transmit(payload,mode),"optical-messenger");worker.start();
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==7)status.setText(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED?"تم منح الإذن. اضغط إرسال مرة أخرى.":"لم يتم منح إذن الكاميرا.");}
    private void setBusy(boolean busy){send.setEnabled(!busy);cancel.setEnabled(busy);speed.setEnabled(!busy);input.setEnabled(!busy);shield.setEnabled(!busy);}
    private void stop(){Thread t=worker;if(t!=null){t.interrupt();status.setText("جارٍ إلغاء الإرسال...");}}
    @Override protected void onPause(){stop();super.onPause();}
    private String findFlash()throws Exception{
        String fallback=null;for(String id:camera.getCameraIdList()){CameraCharacteristics c=camera.getCameraCharacteristics(id);if(!Boolean.TRUE.equals(c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE)))continue;if(fallback==null)fallback=id;if(Integer.valueOf(CameraCharacteristics.LENS_FACING_BACK).equals(c.get(CameraCharacteristics.LENS_FACING)))return id;}
        if(fallback!=null)return fallback;throw new IllegalStateException("No flashlight");
    }
    private static long now(){return SystemClock.elapsedRealtimeNanos();}
    private static void waitUntil(long deadline)throws InterruptedException{
        while(true){if(Thread.currentThread().isInterrupted())throw new InterruptedException();long left=deadline-now();if(left<=0)return;if(left>2_000_000L)TimeUnit.NANOSECONDS.sleep(left-1_000_000L);}
    }
    private static long ms(int v){return v*1_000_000L;}
    private void hold(String id,boolean on,int duration)throws Exception{
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        long start=now();camera.setTorchMode(id,on);waitUntil(start+ms(duration));
    }
    private void frame(String id,int value,long period)throws Exception{
        // Each frame starts from OFF. Repeated identical bits do not call the API.
        long start=now();boolean previous=false;
        for(int i=0;i<11;i++){
            long target=start+i*period;waitUntil(target);
            boolean on=i==0||(i>=1&&i<=8&&((value>>(i-1))&1)!=0);
            if(on!=previous){
                // Do not issue a severely late transition and silently corrupt a frame.
                if(now()-target>period*4/10)throw new IllegalStateException("Timing overrun; try slower mode");
                camera.setTorchMode(id,on);previous=on;
            }
        }
        waitUntil(start+11*period);
    }
    private static int crcByte(int crc,int v){crc^=v&255;for(int i=0;i<8;i++)crc=(crc&128)!=0?((crc<<1)^7)&255:(crc<<1)&255;return crc;}
    private void transmit(byte[] payload,int mode){
        String id=null,result="اكتمل الإرسال — تحقق من النص على الأردوينو.";long began=now();boolean complete=false;
        try{
            id=findFlash();long period=ms(PERIODS[mode]);
            hold(id,false,500);hold(id,true,500);hold(id,false,500);
            hold(id,true,RATE_MARKERS[mode]);hold(id,false,400);
            int[] packet=new int[7+payload.length];int pos=0;for(int x:TRAIN)packet[pos++]=x;packet[pos++]=0xA5;packet[pos++]=payload.length;
            int crc=crcByte(0,payload.length);
            for(byte b:payload){packet[pos++]=b&255;crc=crcByte(crc,b&255);}packet[pos]=crc;
            for(int i=0;i<packet.length;i++){
                frame(id,packet[i],period);
                final int percent=(i+1)*100/packet.length;
                runOnUiThread(()->progress.setProgress(percent));
            }
            complete=true;
        }catch(InterruptedException e){result="تم إلغاء الإرسال.";}
        catch(Exception e){result="خطأ في الإرسال: "+e.getMessage();}
        finally{if(id!=null)try{camera.setTorchMode(id,false);}catch(Exception e){result+=" — تحقق من إطفاء الفلاش يدوياً.";}}
        final String text=result;final boolean ok=complete;final double seconds=(now()-began)/1e9;
        runOnUiThread(()->{worker=null;setBusy(false);status.setText(text);elapsed.setText(String.format(Locale.US,"%.2f s",seconds));if(ok)progress.setProgress(100);});
    }
}
