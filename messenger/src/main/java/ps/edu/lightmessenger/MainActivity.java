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
import android.view.View;
import android.view.WindowManager;
import android.view.Gravity;
import android.widget.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {
    private static final int[] PERIODS = {50,30,20};
    private static final int[] RATE_MARKERS = {300,200,100};
    private static final int[] TRAIN = {0x55,0xAA,0x00,0xFF};
    private CameraManager camera;
    private EditText input;
    private TextView counter, binary, status, elapsed;
    private Spinner speed;
    private Button send, cancel;
    private CheckBox shield;
    private ProgressBar progress;
    private volatile Thread worker;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.rgb(25,38,51));return t;}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        camera=(CameraManager)getSystemService(Context.CAMERA_SERVICE);
        ScrollView scroll=new ScrollView(this);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(Color.rgb(245,248,251));root.setPadding(dp(22),dp(28),dp(22),dp(28));scroll.addView(root);
        TextView title=label("المراسلة بالضوء",29);title.setGravity(Gravity.CENTER);root.addView(title);
        TextView sub=label("LIGHT MESSENGER • Arduino + LDR",15);sub.setGravity(Gravity.CENTER);root.addView(sub);
        root.addView(label("\nالنص المراد إرساله",18));
        input=new EditText(this);input.setSingleLine(true);input.setTextDirection(View.TEXT_DIRECTION_LTR);input.setGravity(Gravity.LEFT);input.setHint("HELLO");input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(20)});root.addView(input);
        counter=label("0/20",14);root.addView(counter);
        root.addView(label("سرعة الإرسال",18));
        speed=new Spinner(this);
        String[] modes={"آمن — 50 ms / 20 bps","عادي — 30 ms / 33.3 bps","سريع — 20 ms / 50 bps"};
        ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,modes);ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);speed.setAdapter(ad);speed.setSelection(1);root.addView(speed);
        root.addView(label("\nالتمثيل الثنائي (ASCII)",17));
        binary=label("—",14);binary.setTextDirection(View.TEXT_DIRECTION_LTR);binary.setGravity(Gravity.LEFT);binary.setTextIsSelectable(true);root.addView(binary);
        shield=new CheckBox(this);shield.setText("الفلاش محجوب عن العين ولا يوجد شخص ينظر إلى الوميض");root.addView(shield);
        send=new Button(this);send.setText("إرسال الرسالة");root.addView(send);
        cancel=new Button(this);cancel.setText("إلغاء الإرسال");cancel.setEnabled(false);root.addView(cancel);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);root.addView(progress);
        status=label("جاهز للإرسال",17);root.addView(status);
        elapsed=label("",14);root.addView(elapsed);
        input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){preview();}public void afterTextChanged(Editable e){}});
        send.setOnClickListener(v->request());cancel.setOnClickListener(v->stop());
        setContentView(scroll);preview();
    }
    private void preview(){
        String s=input.getText().toString();counter.setText(s.length()+"/20");
        StringBuilder out=new StringBuilder();
        for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c<32||c>126){binary.setText("يدعم الإصدار الحالي الأحرف الإنجليزية والأرقام والرموز ASCII فقط.");return;}if(i>0)out.append(" ");out.append(String.format(Locale.US,"%8s",Integer.toBinaryString(c)).replace(' ','0'));}
        binary.setText(out.length()==0?"—":out.toString());
    }
    private void request(){
        if(worker!=null)return;
        String s=input.getText().toString();
        if(s.length()<1||s.length()>20){status.setText("أدخل من 1 إلى 20 حرفاً.");return;}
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
