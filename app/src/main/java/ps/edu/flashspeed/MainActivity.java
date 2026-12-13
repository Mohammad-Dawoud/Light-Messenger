package ps.edu.flashspeed;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class MainActivity extends Activity {
    private static final int[] DURATIONS = {200,100,50,25,20,15,10,5,2};
    private static final int[] COUNTS = {10,20,30,50};
    private CameraManager camera;
    private Spinner interval, count;
    private TextView status, report;
    private Button start, stop, copy;
    private CheckBox shield;
    private volatile Thread worker;

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView label(String value, int size) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); return t;
    }
    private Spinner spinner(int[] values) {
        String[] strings = new String[values.length];
        for (int i=0; i<values.length; i++) strings[i] = String.valueOf(values[i]);
        Spinner s = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, strings);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(adapter); return s;
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        camera = (CameraManager)getSystemService(Context.CAMERA_SERVICE);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20),dp(24),dp(20),dp(24)); scroll.addView(root);
        root.addView(label("Flash Speed Tester",26));
        root.addView(label("Arduino / LDR optical link • diagnostic test",15));
        root.addView(label("ON and OFF duration (ms each)",17));
        interval=spinner(DURATIONS); interval.setSelection(1); root.addView(interval);
        root.addView(label("Number of full pulses",17));
        count=spinner(COUNTS); count.setSelection(2); root.addView(count);
        root.addView(label("Sequence: OFF 2 s → ON 1 s → OFF 2 s → pulse train → OFF. Start PC capture first. Close other camera apps.",15));
        shield = new CheckBox(this); shield.setText("Flash is shielded from eyes; no one will look at the rapid flashes."); root.addView(shield);
        start=new Button(this); start.setText("START TEST"); root.addView(start);
        stop=new Button(this); stop.setText("STOP"); stop.setEnabled(false); root.addView(stop);
        status=label("Ready",17); root.addView(status);
        report=label("Command timing will appear here.",14); report.setTextIsSelectable(true); root.addView(report);
        copy=new Button(this); copy.setText("COPY REPORT"); copy.setEnabled(false); root.addView(copy);
        start.setOnClickListener(v -> requestTest());
        stop.setOnClickListener(v -> cancel());
        copy.setOnClickListener(v -> ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Flash report",report.getText())));
        setContentView(scroll);
    }
    private void requestTest() {
        if (!shield.isChecked()) { status.setText("Shield the flash before starting."); return; }
        if (checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA},7); return;
        }
        begin();
    }
    @Override public void onRequestPermissionsResult(int req,String[] p,int[] g) {
        super.onRequestPermissionsResult(req,p,g);
        if (req==7 && g.length>0 && g[0]==PackageManager.PERMISSION_GRANTED) status.setText("Permission granted. Press START TEST again.");
        else status.setText("Camera permission denied.");
    }
    private String findFlash() throws Exception {
        String fallback=null;
        for (String id:camera.getCameraIdList()) {
            CameraCharacteristics c=camera.getCameraCharacteristics(id);
            if (!Boolean.TRUE.equals(c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) continue;
            if (fallback==null) fallback=id;
            if (Integer.valueOf(CameraCharacteristics.LENS_FACING_BACK).equals(c.get(CameraCharacteristics.LENS_FACING))) return id;
        }
        if(fallback!=null) return fallback;
        throw new IllegalStateException("No torch-capable camera found");
    }
    private static long now(){ return SystemClock.elapsedRealtimeNanos(); }
    // No compressed catch-up intervals: wait from actual dispatch time.
    private static void waitUntil(long deadline) throws InterruptedException {
        while(true){
            if(Thread.currentThread().isInterrupted()) throw new InterruptedException();
            long remaining=deadline-now(); if(remaining<=0) return;
            if(remaining>2_000_000L) TimeUnit.NANOSECONDS.sleep(remaining-1_000_000L);
        }
    }
    private long set(String id, boolean on) throws Exception {
        if(Thread.currentThread().isInterrupted()) throw new InterruptedException();
        long t=now(); camera.setTorchMode(id,on); return t;
    }
    private static String fmt(double d) { return String.format(Locale.US,"%.3f",d); }
    private void begin(){
        if(worker!=null || !shield.isChecked())return;
        int ms=DURATIONS[interval.getSelectedItemPosition()], pulses=COUNTS[count.getSelectedItemPosition()];
        start.setEnabled(false); stop.setEnabled(true); copy.setEnabled(false); interval.setEnabled(false); count.setEnabled(false); shield.setEnabled(false);
        status.setText("Running • keep phone still"); report.setText("");
        worker=new Thread(() -> execute(ms,pulses),"torch-benchmark"); worker.start();
    }
    private void cancel(){ Thread t=worker; if(t!=null){t.interrupt(); status.setText("Stopping...");} }
    @Override protected void onPause(){ cancel(); super.onPause(); }
    private void execute(int ms,int pulses){
        String id=null; String outcome="COMPLETE"; String cleanup="";
        long[] issued=new long[2*pulses]; long[] elapsed=new long[2*pulses]; int done=0;
        long period=ms*1_000_000L;
        try{
            id=findFlash();
            set(id,false); waitUntil(now()+2_000_000_000L);
            set(id,true); waitUntil(now()+1_000_000_000L);
            set(id,false); waitUntil(now()+2_000_000_000L);
            for(int i=0;i<issued.length;i++){
                if(i>0) waitUntil(issued[i-1]+period);
                issued[i]=set(id,(i%2)==0);
                elapsed[i]=now()-issued[i]; done++;
            }
            waitUntil(issued[done-1]+period);
        } catch(InterruptedException e){ outcome="STOPPED"; }
        catch(Exception e){ outcome="ERROR: "+e.getClass().getSimpleName()+": "+e.getMessage(); }
        finally{
            if(id!=null)try{camera.setTorchMode(id,false);}catch(Exception e){cleanup="\nWARNING: could not switch torch off; check phone flashlight manually.";}
        }
        StringBuilder b=new StringBuilder();
        b.append("Status: ").append(outcome).append(cleanup).append("\nDevice: ").append(android.os.Build.MANUFACTURER).append(" ").append(android.os.Build.MODEL).append("\nAndroid API: ").append(android.os.Build.VERSION.SDK_INT).append("\nCamera: ").append(id).append("\nTarget half-period (ms): ").append(ms).append("\nTarget pulses: ").append(pulses).append("\nCommands completed: ").append(done).append(" / ").append(issued.length).append("\n");
        for(int state=0;state<2;state++){
            double sum=0,max=0,intervalSum=0,intervalMax=0; int n=0,m=0,late=0;
            for(int i=state;i<done;i+=2){double call=elapsed[i]/1e6;sum+=call;max=Math.max(max,call);n++;
                if(i+1<done){double gap=(issued[i+1]-issued[i])/1e6;intervalSum+=gap;intervalMax=Math.max(intervalMax,gap);m++;if(gap>ms*1.1)late++;}}
            b.append(state==0?"ON":"OFF").append(" API mean/max (ms): ").append(n==0?"n/a":fmt(sum/n)+" / "+fmt(max)).append("\n");
            b.append(state==0?"ON":"OFF").append(" dispatch interval mean/max (ms): ").append(m==0?"n/a":fmt(intervalSum/m)+" / "+fmt(intervalMax)).append("; >110% target: ").append(late).append(" / ").append(m).append("\n");
        }
        if(done>0){ b.append("\nindex,state,dispatch_ms,API_ms\n"); for(int i=0;i<done;i++)b.append(i+1).append(',').append(i%2==0?"ON":"OFF").append(',').append(fmt((issued[i]-issued[0])/1e6)).append(',').append(fmt(elapsed[i]/1e6)).append('\n'); }
        String result=b.toString(), finalOutcome=outcome;
        runOnUiThread(()->{worker=null;status.setText(finalOutcome);report.setText(result);start.setEnabled(true);stop.setEnabled(false);copy.setEnabled(true);interval.setEnabled(true);count.setEnabled(true);shield.setEnabled(true);});
    }
}
