package ps.edu.lightmessenger;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.net.Uri;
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
    private TextView counter, binary, status, elapsed, estimate;
    private FrameLayout shell, drawer;
    private LinearLayout page;
    private Button menu;
    private Spinner speed;
    private Button send, cancel;
    private CheckBox shield;
    private ProgressBar progress;
    private volatile Thread worker;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String text,int size,int color){
        TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);return t;
    }
    private GradientDrawable shape(int fill,int radius,int stroke){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(radius));
        if(stroke!=0)g.setStroke(dp(1),stroke);return g;
    }
    private void space(LinearLayout root,int height){
        root.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height)));
    }
    private void heading(LinearLayout parent,String text){
        TextView t=label(text,17,INK);t.setTypeface(null,Typeface.BOLD);parent.addView(t);
    }
    private Button button(String title,boolean primary){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(16);
        b.setMinHeight(dp(50));b.setTextColor(primary?WHITE:TEAL);
        b.setBackgroundTintList(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xffb8c5cb,primary?TEAL:0xffe5f1f2}));
        return b;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(0xff12374b);getWindow().setNavigationBarColor(0xff12374b);
        camera=(CameraManager)getSystemService(Context.CAMERA_SERVICE);
        shell=new FrameLayout(this);
        shell.setBackgroundColor(WHITE);
        page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);
        page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        shell.addView(page,new FrameLayout.LayoutParams(-1,-1));

        LinearLayout bar=new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(8),dp(6),dp(18),dp(6));
        menu=new Button(this);menu.setText("☰");menu.setTextSize(24);menu.setTextColor(INK);
        menu.setBackgroundColor(Color.TRANSPARENT);menu.setMinWidth(0);menu.setMinimumWidth(0);
        menu.setContentDescription("فتح القائمة الجانبية");
        bar.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(52)));
        TextView title=label("المراسلة بالضوء",23,INK);title.setTypeface(null,Typeface.BOLD);
        bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        page.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        View line=new View(this);line.setBackgroundColor(0xffdbe6eb);page.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));

        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(24),dp(25),dp(24),dp(24));scroll.addView(root);
        heading(root,"الرسالة");
        space(root,8);
        input=new EditText(this);input.setSingleLine(true);input.setTextDirection(View.TEXT_DIRECTION_LTR);
        input.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);input.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
        input.setHint("Hello World!");input.setContentDescription("نص الرسالة");
        input.setTextSize(19);input.setTextColor(INK);input.setHintTextColor(MUTED);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_LEN)});
        input.setBackground(shape(0xfff6fafb,10,0xffbfd4dc));input.setPadding(dp(12),dp(12),dp(12),dp(12));
        root.addView(input,new LinearLayout.LayoutParams(-1,-2));
        counter=label("0 / "+MAX_LEN,13,MUTED);counter.setGravity(Gravity.LEFT);
        counter.setTextDirection(View.TEXT_DIRECTION_LTR);root.addView(counter);
        space(root,24);

        heading(root,"سرعة الإرسال");
        speed=new Spinner(this);
        String[] modes={"آمن — 20 bps","عادي — 33.3 bps","سريع — 50 bps"};
        ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,modes);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);speed.setAdapter(ad);speed.setSelection(1);
        speed.setMinimumHeight(dp(48));root.addView(speed,new LinearLayout.LayoutParams(-1,-2));
        estimate=label("",13,MUTED);root.addView(estimate);
        speed.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int pos,long id){updateEstimate();}
            public void onNothingSelected(AdapterView<?> p){}
        });
        space(root,18);
        shield=new CheckBox(this);shield.setText("الفلاش محجوب عن أعين الأشخاص");
        shield.setTextColor(INK);shield.setButtonTintList(ColorStateList.valueOf(TEAL));root.addView(shield);
        send=button("إرسال الرسالة",true);root.addView(send,new LinearLayout.LayoutParams(-1,-2));
        cancel=button("إلغاء الإرسال",false);cancel.setEnabled(false);cancel.setVisibility(View.GONE);
        root.addView(cancel,new LinearLayout.LayoutParams(-1,-2));
        space(root,12);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);progress.setProgressTintList(ColorStateList.valueOf(TEAL));
        root.addView(progress,new LinearLayout.LayoutParams(-1,dp(8)));
        status=label("جاهز للإرسال",15,INK);status.setPadding(0,dp(10),0,0);root.addView(status);
        elapsed=label("",13,MUTED);root.addView(elapsed);
        space(root,20);
        Button toggle=button("عرض التمثيل الثنائي",false);
        root.addView(toggle,new LinearLayout.LayoutParams(-1,-2));
        binary=label("—",13,INK);binary.setTypeface(Typeface.MONOSPACE);
        binary.setTextDirection(View.TEXT_DIRECTION_LTR);binary.setGravity(Gravity.LEFT);
        binary.setTextIsSelectable(true);binary.setVisibility(View.GONE);root.addView(binary);
        toggle.setOnClickListener(v->{boolean show=binary.getVisibility()!=View.VISIBLE;binary.setVisibility(show?View.VISIBLE:View.GONE);toggle.setText(show?"إخفاء التمثيل الثنائي":"عرض التمثيل الثنائي");});
        input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){preview();}public void afterTextChanged(Editable e){}});
        send.setOnClickListener(v->request());cancel.setOnClickListener(v->stop());
        menu.setOnClickListener(v->openDrawer());
        setContentView(shell);preview();
    }
    private void openDrawer(){
        if(drawer!=null||worker!=null)return;
        android.view.inputmethod.InputMethodManager imm=(android.view.inputmethod.InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE);
        if(imm!=null)imm.hideSoftInputFromWindow(input.getWindowToken(),0);
        input.clearFocus();
        drawer=new FrameLayout(this);
        View scrim=new View(this);scrim.setBackgroundColor(0x80000000);
        scrim.setContentDescription("إغلاق القائمة");scrim.setOnClickListener(v->closeDrawer());
        drawer.addView(scrim,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);panel.setBackgroundColor(WHITE);
        panel.setPadding(dp(22),dp(20),dp(22),dp(20));panel.setClickable(true);
        int width=Math.min(dp(340),getResources().getDisplayMetrics().widthPixels-dp(44));
        drawer.addView(panel,new FrameLayout.LayoutParams(width,-1,Gravity.RIGHT));
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_light_messenger);
        header.addView(logo,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView heading=label("Light Messenger",20,INK);heading.setTypeface(null,Typeface.BOLD);
        heading.setTextDirection(View.TEXT_DIRECTION_LTR);heading.setPadding(dp(6),0,dp(6),0);
        header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        Button close=new Button(this);close.setText("×");close.setTextSize(24);close.setTextColor(INK);
        close.setBackgroundColor(Color.TRANSPARENT);close.setMinWidth(0);close.setMinimumWidth(0);
        close.setContentDescription("إغلاق القائمة");close.setOnClickListener(v->closeDrawer());
        header.addView(close,new LinearLayout.LayoutParams(dp(44),dp(48)));panel.addView(header);
        space(panel,18);
        ScrollView details=new ScrollView(this);panel.addView(details,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);details.addView(body);
        heading(body,"عن المشروع");space(body,8);
        body.addView(label("مشروع تعليمي لنقل النصوص بالضوء دون إنترنت أو بلوتوث. يحوّل الهاتف النص إلى نبضات ضوئية، ويستقبلها الأردوينو عبر مستشعر LDR ثم يعرضها على شاشة LCD.",16,INK));
        space(body,22);heading(body,"المواصفات");space(body,8);
        body.addView(label("32 حرفاً من ASCII\nثلاث سرعات للإرسال\nمعايرة تلقائية وتحقق CRC-8",15,INK));
        space(body,16);
        body.addView(label("الوضع العادي موصى به. السريع تجريبي. الهاتف يؤكد اكتمال الإرسال فقط؛ تحقق من شاشة المستقبل.",14,INK));
        space(body,22);heading(body,"إصدار التطبيق");space(body,6);
        String version="0.4";
        try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(PackageManager.NameNotFoundException ignored){}
        TextView ver=label("v"+version,16,INK);ver.setTextDirection(View.TEXT_DIRECTION_LTR);body.addView(ver);
        space(body,20);
        Button repo=button("مستودع المشروع • GitHub",false);body.addView(repo,new LinearLayout.LayoutParams(-1,-2));
        repo.setOnClickListener(v->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/Mohammad-Dawoud/Flash-Speed-Tester")));}
            catch(ActivityNotFoundException e){Toast.makeText(this,"لا يوجد متصفح لفتح الرابط.",Toast.LENGTH_SHORT).show();}
        });
        space(panel,14);
        TextView credit=label("Made By M.S.D🇵🇸",15,INK);
        credit.setGravity(Gravity.CENTER);credit.setTextDirection(View.TEXT_DIRECTION_LTR);credit.setTypeface(null,Typeface.BOLD);
        panel.addView(credit,new LinearLayout.LayoutParams(-1,-2));
        shell.addView(drawer,new FrameLayout.LayoutParams(-1,-1));
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        close.requestFocus();
    }
    private void closeDrawer(){
        if(drawer==null)return;
        shell.removeView(drawer);drawer=null;
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        menu.requestFocus();
    }
    @Override public void onBackPressed(){if(drawer!=null)closeDrawer();else super.onBackPressed();}
    private void updateEstimate(){
        if(estimate==null||input==null||speed==null)return;
        int n=input.length(),m=speed.getSelectedItemPosition();
        if(n==0||m<0){estimate.setText("");return;}
        double seconds=(1900+RATE_MARKERS[m]+(n+7)*11*PERIODS[m])/1000.0;
        estimate.setText(String.format(Locale.US,"المدة المتوقعة: %.1f ثانية",seconds));
    }
    private void preview(){
        String s=input.getText().toString();counter.setText(s.length()+" / "+MAX_LEN);updateEstimate();
        StringBuilder out=new StringBuilder();
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c<32||c>126){binary.setText("ASCII فقط");return;}
            if(i>0)out.append(i%3==0?"\n":" ");
            out.append(String.format(Locale.US,"%8s",Integer.toBinaryString(c)).replace(' ','0'));
        }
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
    private void setBusy(boolean busy){send.setEnabled(!busy);cancel.setEnabled(busy);cancel.setVisibility(busy?View.VISIBLE:View.GONE);speed.setEnabled(!busy);input.setEnabled(!busy);shield.setEnabled(!busy);menu.setEnabled(!busy);}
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
