package ps.edu.lightmessenger;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.InputFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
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
    private static final String DEFAULT_MESSAGE = "Hello World!";
    private static final int INK = 0xff162b3d, MUTED = 0xff526779, TEAL = 0xff087e83;
    private static final int BG = 0xffeff5f7, WHITE = 0xffffffff;
    private static final int[] PERIODS = {50,30,20};
    private static final int[] RATE_MARKERS = {300,200,100};
    private static final int[] TRAIN = {0x55,0xAA,0x00,0xFF};
    private CameraManager camera;
    private EditText input;
    private TextView counter, binary, status, elapsed, estimate;
    private FrameLayout shell, drawer, detailPage;
    private LinearLayout page;
    private Button menu;
    private RadioGroup speed;
    private final RadioButton[] speedOptions = new RadioButton[3];
    private int selectedMode = 1;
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
    private GradientDrawable gradient(int first,int second,int radius){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{first,second});
        g.setCornerRadius(dp(radius));return g;
    }
    private void space(LinearLayout root,int height){
        root.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height)));
    }
    private void heading(LinearLayout parent,String text){
        TextView t=label(text,17,INK);t.setTypeface(null,Typeface.BOLD);parent.addView(t);
    }
    private Button button(String title,boolean primary){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(16);
        b.setTypeface(null,Typeface.BOLD);b.setMinWidth(0);b.setMinimumWidth(0);
        b.setMinHeight(dp(48));b.setPadding(dp(20),dp(9),dp(20),dp(9));
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xff526779,primary?WHITE:TEAL}));
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled},shape(0xffe0e8eb,26,0));
        states.addState(new int[]{},primary?gradient(0xff087e83,0xff126a9a,26):shape(0xffe5f3f3,26,0));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x18000000),states,null));
        b.setStateListAnimator(null);return b;
    }
    private Button cancelButton(){
        Button b=button("إلغاء الإرسال",false);
        StateListDrawable bg=new StateListDrawable();
        bg.addState(new int[]{-android.R.attr.state_enabled},shape(0xfff5e9e9,26,0));
        bg.addState(new int[]{},shape(0xfffce8e7,26,0xffe6b2b0));
        b.setTextColor(0xffb42332);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22b42332),bg,null));
        return b;
    }
    private Button iconButton(String symbol,String description){
        Button b=new Button(this);b.setText(symbol);b.setTextSize(25);b.setTextColor(INK);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(0,0,0,0);b.setAllCaps(false);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x18087e83),shape(0x00000000,24,0),shape(WHITE,24,0)));
        b.setContentDescription(description);b.setStateListAnimator(null);return b;
    }
    private void centeredButton(LinearLayout parent,Button b,int width,int height){
        int available=getResources().getDisplayMetrics().widthPixels-dp(48);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(Math.min(dp(width),Math.max(dp(100),available)),dp(height));
        p.gravity=Gravity.CENTER_HORIZONTAL;parent.addView(b,p);
    }
    private String version(){
        try{return "v"+getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(PackageManager.NameNotFoundException ignored){return "v0.6";}
    }
    private TextView versionLabel(){
        TextView v=label(version(),12,MUTED);v.setGravity(Gravity.CENTER);v.setTextDirection(View.TEXT_DIRECTION_LTR);
        v.setPadding(0,dp(5),0,dp(8));return v;
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        getWindow().setStatusBarColor(0xfff4fafb);getWindow().setNavigationBarColor(0xfff4fafb);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|(android.os.Build.VERSION.SDK_INT>=26?View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0));
        camera=(CameraManager)getSystemService(Context.CAMERA_SERVICE);
        shell=new FrameLayout(this);
        shell.setBackground(gradient(0xfff4fafb,0xffffffff,0));
        page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);
        page.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);shell.addView(page,new FrameLayout.LayoutParams(-1,-1));

        FrameLayout bar=new FrameLayout(this);page.addView(bar,new LinearLayout.LayoutParams(-1,dp(68)));
        TextView title=label("",25,INK);
        SpannableString brand=new SpannableString("Light Messenger");
        brand.setSpan(new ForegroundColorSpan(TEAL),0,5,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setText(brand);title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        title.setGravity(Gravity.CENTER);title.setTextDirection(View.TEXT_DIRECTION_LTR);
        title.setSingleLine(true);title.setTextSize(24);
        if(android.os.Build.VERSION.SDK_INT>=26)title.setAutoSizeTextTypeUniformWithConfiguration(15,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        FrameLayout.LayoutParams tp=new FrameLayout.LayoutParams(-1,-1);
        tp.leftMargin=dp(57);tp.rightMargin=dp(57);bar.addView(title,tp);
        menu=iconButton("☰","فتح القائمة الجانبية");
        FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        mp.rightMargin=dp(8);bar.addView(menu,mp);

        // Keep the composer heading and the character count outside the scroll
        // viewport: the keyboard cannot scroll either one out of sight.
        LinearLayout composerHeader=new LinearLayout(this);
        composerHeader.setOrientation(LinearLayout.HORIZONTAL);
        composerHeader.setGravity(Gravity.CENTER_VERTICAL);
        composerHeader.setPadding(dp(24),dp(8),dp(24),dp(10));
        TextView prompt=label("شو حابب ترسل بالضوء؟",17,INK);
        prompt.setTypeface(null,Typeface.BOLD);
        composerHeader.addView(prompt,new LinearLayout.LayoutParams(0,-2,1));
        counter=label("0 / "+MAX_LEN,13,MUTED);
        counter.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
        counter.setTextDirection(View.TEXT_DIRECTION_LTR);
        counter.setPadding(dp(8),0,0,0);
        composerHeader.addView(counter,new LinearLayout.LayoutParams(-2,-2));
        page.addView(composerHeader,new LinearLayout.LayoutParams(-1,-2));

        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);scroll.setClipToPadding(false);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24),0,dp(24),dp(16));
        scroll.addView(root,new ScrollView.LayoutParams(-1,-2));
        input=new EditText(this);input.setSingleLine(false);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setMaxLines(3);input.setHorizontallyScrolling(false);
        input.setTextDirection(View.TEXT_DIRECTION_LTR);input.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        input.setGravity(Gravity.LEFT|Gravity.TOP);input.setHint(DEFAULT_MESSAGE);input.setContentDescription("اكتب نص الرسالة بالإنجليزية");
        input.setTextSize(21);input.setTextColor(INK);input.setHintTextColor(0xff8398a3);
        input.setFilters(new InputFilter[]{(source,start,end,dest,dstart,dend)->{
            for(int i=start;i<end;i++)if(source.charAt(i)=='\n'||source.charAt(i)=='\r')return dest.subSequence(dstart,dend);
            return null;
        },new InputFilter.LengthFilter(MAX_LEN)});
        input.setBackground(shape(WHITE,18,0xffa8c7cc));input.setPadding(dp(17),dp(15),dp(17),dp(15));
        input.setMinHeight(dp(112));
        root.addView(input,new LinearLayout.LayoutParams(-1,-2));
        space(root,24);

        heading(root,"اختر سرعة الإرسال");space(root,12);
        speed=new RadioGroup(this);speed.setOrientation(LinearLayout.HORIZONTAL);speed.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        String[] titles={"آمن\n20 bps","عادي\n33.3 bps","سريع\n50 bps"};
        int[] colors={0xff227b58,0xff087e83,0xffa96a15};
        int[] tints={0xffe2f5e9,0xffe0f3f3,0xffffefd9};
        for(int i=0;i<3;i++){
            RadioButton rb=new RadioButton(this);rb.setId(View.generateViewId());rb.setText(titles[i]);
            rb.setButtonDrawable((android.graphics.drawable.Drawable)null);rb.setGravity(Gravity.CENTER);
            rb.setTextDirection(View.TEXT_DIRECTION_LTR);rb.setTextSize(14);rb.setTypeface(null,Typeface.BOLD);
            rb.setPadding(dp(3),dp(5),dp(3),dp(5));rb.setMinWidth(0);rb.setMinimumWidth(0);
            StateListDrawable bg=new StateListDrawable();
            bg.addState(new int[]{-android.R.attr.state_enabled},shape(0xffeef1f2,16,0xffd6e1e4));
            bg.addState(new int[]{android.R.attr.state_checked},shape(tints[i],16,colors[i]));
            bg.addState(new int[]{},shape(WHITE,16,0xffd5e2e5));
            rb.setBackground(new RippleDrawable(ColorStateList.valueOf(0x18000000),bg,null));
            rb.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{android.R.attr.state_checked},new int[]{}},new int[]{MUTED,colors[i],INK}));
            RadioGroup.LayoutParams rp=new RadioGroup.LayoutParams(0,dp(66),1);
            rp.setMargins(dp(3),0,dp(3),0);speed.addView(rb,rp);speedOptions[i]=rb;
        }
        root.addView(speed,new LinearLayout.LayoutParams(-1,-2));speed.check(speedOptions[1].getId());
        estimate=label("",13,MUTED);estimate.setGravity(Gravity.CENTER);estimate.setPadding(0,dp(8),0,0);root.addView(estimate);
        speed.setOnCheckedChangeListener((group,id)->{
            for(int i=0;i<speedOptions.length;i++)if(speedOptions[i].getId()==id){selectedMode=i;break;}
            updateEstimate();
        });
        space(root,18);
        Button toggle=button("عرض التمثيل الثنائي",false);centeredButton(root,toggle,218,45);
        binary=label("—",13,INK);binary.setTypeface(Typeface.MONOSPACE);
        binary.setTextDirection(View.TEXT_DIRECTION_LTR);binary.setGravity(Gravity.CENTER);
        binary.setTextIsSelectable(true);binary.setVisibility(View.GONE);binary.setPadding(0,dp(8),0,0);root.addView(binary);
        toggle.setOnClickListener(v->{boolean show=binary.getVisibility()!=View.VISIBLE;binary.setVisibility(show?View.VISIBLE:View.GONE);toggle.setText(show?"إخفاء التمثيل الثنائي":"عرض التمثيل الثنائي");});

        // On tall screens the spacer keeps send near the bottom; on short
        // screens/with IME it collapses and all controls remain scrollable.
        root.addView(new View(this),new LinearLayout.LayoutParams(1,0,1));
        space(root,24);
        LinearLayout footer=new LinearLayout(this);footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(0,dp(4),0,dp(2));root.addView(footer,new LinearLayout.LayoutParams(-1,-2));
        shield=new CheckBox(this);shield.setText("الفلاش محجوب عن أعين الأشخاص");shield.setTextSize(13);
        shield.setTextColor(INK);shield.setButtonTintList(ColorStateList.valueOf(TEAL));footer.addView(shield);
        send=button("إرسال",true);centeredButton(footer,send,252,54);
        cancel=cancelButton();cancel.setEnabled(false);cancel.setVisibility(View.GONE);
        centeredButton(footer,cancel,190,48);
        ((LinearLayout.LayoutParams)cancel.getLayoutParams()).topMargin=dp(14);
        space(footer,9);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);progress.setProgressTintList(ColorStateList.valueOf(TEAL));
        footer.addView(progress,new LinearLayout.LayoutParams(-1,dp(6)));
        status=label("جاهز للإرسال",14,INK);status.setGravity(Gravity.CENTER);status.setPadding(0,dp(5),0,0);footer.addView(status);
        elapsed=label("",12,MUTED);elapsed.setGravity(Gravity.CENTER);footer.addView(elapsed);
        input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){preview();}public void afterTextChanged(Editable e){}});
        send.setOnClickListener(v->request());cancel.setOnClickListener(v->stop());menu.setOnClickListener(v->openDrawer());
        page.setFocusableInTouchMode(true);setContentView(shell);page.requestFocus();preview();
    }
    private void hideKeyboard(){
        android.view.inputmethod.InputMethodManager imm=(android.view.inputmethod.InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE);
        if(imm!=null)imm.hideSoftInputFromWindow(input.getWindowToken(),0);
        input.clearFocus();
    }
    private void openDrawer(){
        if(drawer!=null||detailPage!=null||worker!=null)return;
        hideKeyboard();drawer=new FrameLayout(this);
        View scrim=new View(this);scrim.setBackgroundColor(0x80000000);
        scrim.setContentDescription("إغلاق القائمة");scrim.setOnClickListener(v->closeDrawer());
        drawer.addView(scrim,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);panel.setBackgroundColor(WHITE);
        panel.setPadding(dp(20),dp(15),dp(20),dp(8));panel.setClickable(true);
        int width=Math.min(dp(340),getResources().getDisplayMetrics().widthPixels-dp(38));
        drawer.addView(panel,new FrameLayout.LayoutParams(width,-1,Gravity.RIGHT));
        Button close=iconButton("×","إغلاق القائمة");panel.addView(close,new LinearLayout.LayoutParams(dp(48),dp(48)));
        ScrollView scroll=new ScrollView(this);panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);scroll.addView(body);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_light_messenger);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(76),dp(76));lp.gravity=Gravity.CENTER_HORIZONTAL;body.addView(logo,lp);
        TextView brand=label("Light Messenger",23,INK);brand.setGravity(Gravity.CENTER);brand.setTextDirection(View.TEXT_DIRECTION_LTR);brand.setTypeface(null,Typeface.BOLD);body.addView(brand);
        space(body,30);
        Button about=button("عن المشروع  ›",false);body.addView(about,new LinearLayout.LayoutParams(-1,dp(52)));
        space(body,12);
        Button student=button("دليل الطالب  ›",false);body.addView(student,new LinearLayout.LayoutParams(-1,dp(52)));
        space(body,20);
        Button github=button("GitHub  ↗",true);github.setTextDirection(View.TEXT_DIRECTION_LTR);
        body.addView(github,new LinearLayout.LayoutParams(-1,dp(52)));
        about.setOnClickListener(v->openDetail(false));student.setOnClickListener(v->openDetail(true));
        github.setOnClickListener(v->{
            try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/Mohammad-Dawoud/Light-Messenger")));}
            catch(ActivityNotFoundException e){Toast.makeText(this,"لا يوجد متصفح لفتح الرابط.",Toast.LENGTH_SHORT).show();}
        });
        close.setOnClickListener(v->closeDrawer());
        TextView credit=label("Made By M.S.D🇵🇸",20,TEAL);credit.setGravity(Gravity.CENTER);
        credit.setTextDirection(View.TEXT_DIRECTION_LTR);credit.setTypeface(null,Typeface.BOLD);
        credit.setPadding(0,dp(12),0,dp(6));panel.addView(credit);
        panel.addView(versionLabel());
        shell.addView(drawer,new FrameLayout.LayoutParams(-1,-1));
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        panel.setTranslationX(width);panel.animate().translationX(0).setDuration(200).start();close.requestFocus();
    }
    private void closeDrawer(){
        if(drawer==null)return;
        shell.removeView(drawer);drawer=null;page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        menu.requestFocus();
    }
    private void section(LinearLayout body,String title,String text){
        heading(body,title);space(body,7);
        TextView p=label(text,16,INK);p.setLineSpacing(dp(4),1.08f);body.addView(p);space(body,24);
    }
    private void openDetail(boolean student){
        closeDrawer();
        detailPage=new FrameLayout(this);detailPage.setBackground(gradient(0xfff4fafb,WHITE,0));
        LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        detailPage.addView(col,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(8),dp(8),dp(12),dp(8));
        Button back=iconButton("→","العودة للقائمة");header.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView title=label(student?"دليل الطالب":"عن المشروع",23,INK);title.setTypeface(null,Typeface.BOLD);
        header.addView(title,new LinearLayout.LayoutParams(0,-2,1));col.addView(header);
        ScrollView scroll=new ScrollView(this);col.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(24),dp(14),dp(24),dp(8));scroll.addView(body);
        if(student){
            section(body,"كيف تبدأ العرض؟","اسأل الزائر: هل يمكننا إرسال رسالة دون إنترنت أو بلوتوث، باستعمال الضوء فقط؟ ثم وضّح أن الهاتف هو المرسل والأردوينو هو المستقبل.");
            section(body,"تجربة مباشرة","1. تأكد من تغذية الأردوينو وظهور Waiting أو آخر رسالة صحيحة.\n2. اكتب HELLO أو اسم الزائر بالإنجليزية.\n3. اختر الوضع العادي، ووجّه الفلاش إلى المستشعر مع حجب الوميض عن العين.\n4. اضغط إرسال، واطلب من الزائر ملاحظة شاشة LCD. انتظر انتهاء الاستقبال قبل إرسال رسالة أخرى.");
            section(body,"ماذا أشرح أثناء الإرسال؟","الحاسوب يمثّل الحروف بأرقام ASCII، ثم ببتات 0 و1. الفلاش المضيء يمثل 1 والمطفأ يمثل 0. يقيس LDR شدة الضوء، ويحوّل الأردوينو القراءات إلى حروف. يتحقق CRC-8 من سلامة الرسالة قبل عرضها.");
            section(body,"أسئلة متوقعة","هل نستخدم الإنترنت؟ لا.\nلماذا ثلاث سرعات؟ السرعة الأعلى تختصر الوقت لكنها قد تزيد الأخطاء.\nلماذا 32 حرفاً؟ الشاشة فيها 16 خانة في كل واحد من سطرين.\nهل يمكن إرسال العربية؟ ليس في هذا الإصدار؛ يدعم ASCII القابل للطباعة فقط.\nهل يعرف الهاتف أن الرسالة وصلت؟ لا، لأن الاتصال أحادي الاتجاه.");
            section(body,"إذا لم تظهر الرسالة","تأكد من توجيه الفلاش، وثبّت المسافة والإضاءة، وانتظر جاهزية المستقبل ثم أعد الإرسال بالوضع الآمن. لا تعرض الضوء الوامض لأعين الأشخاص. لا تدّعِ أن كل إرسال مضمون النجاح.");
            section(body,"الفكرة التي نريد إيصالها","يمكن نقل المعلومات بوسائط متعددة؛ المهم الاتفاق على الترميز والتوقيت والمزامنة والتحقق من الأخطاء. هذا النموذج يوضح مبدأ الاتصال بالضوء المرئي، وليس شبكة Li-Fi كاملة.");
        }else{
            section(body,"الفكرة","Light Messenger نموذج تعليمي للاتصال بالضوء المرئي. ينقل نصاً من هاتف Android إلى Arduino Uno باستعمال فلاش الهاتف ومستشعر الضوء LDR، دون الحاجة إلى شبكة أو اتصال بلوتوث.");
            section(body,"1 · تحويل النص إلى بيانات","يُحوّل كل حرف إلى بايت ASCII من 8 بتات. مثلاً A تساوي 65، وتمثيلها الثنائي 01000001. تضاف معلومات المزامنة وطول الرسالة والتحقق من الأخطاء.");
            section(body,"2 · الإرسال عبر الفلاش","تستخدم طريقة OOK: الضوء يمثل 1 والظلام النسبي يمثل 0. لكل بايت بت بداية و8 بتات بيانات وبتا توقف. يرسل الهاتف إشارة معايرة وتدريب قبل النص.");
            section(body,"3 · استقبال الضوء","تتغير مقاومة LDR عند تغير الإضاءة. يشكل مع مقاومة 10kΩ مقسم جهد يقرأه الأردوينو من A0. تحدد المعايرة مستويات الإضاءة وتتعلم القيمة الفاصلة المناسبة تلقائياً.");
            section(body,"4 · فك الترميز والتحقق","يعيد الأردوينو المزامنة مع بداية كل بايت ويكوّن النص. يقارن CRC-8 المستقبلة بالقيمة المحسوبة؛ إذا اختلفتا يرفض الرسالة. تعرض شاشة LCD 16×2 حتى 32 حرفاً بعد التحقق.");
            section(body,"سرعات الإرسال","آمن: 50 ms لكل بت (20 bps).\nعادي: 30 ms (33.3 bps).\nسريع: 20 ms (50 bps).\nهذه سرعات خام قبل احتساب المعايرة والترويسة. الوضع السريع تجريبي.");
            section(body,"المكونات والقيود","هاتف Android، Arduino Uno، LDR، مقاومة 10kΩ وشاشة LCD I2C. تؤثر الإضاءة المحيطة والمسافة وتوقيت فلاش الهاتف في الموثوقية. لا توجد قناة عكسية أو تشفير؛ CRC للكشف عن الأخطاء فقط.");
        }
        shell.addView(detailPage,new FrameLayout.LayoutParams(-1,-1));
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        back.setOnClickListener(v->closeDetail(true));back.requestFocus();
    }
    private void closeDetail(boolean returnToDrawer){
        if(detailPage==null)return;
        shell.removeView(detailPage);detailPage=null;
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if(returnToDrawer)openDrawer();else menu.requestFocus();
    }
    @Override public void onBackPressed(){
        if(detailPage!=null)closeDetail(true);else if(drawer!=null)closeDrawer();else super.onBackPressed();
    }
    private void updateEstimate(){
        if(estimate==null||input==null)return;
        int n=input.length()==0?DEFAULT_MESSAGE.length():input.length(),m=selectedMode;
        double seconds=(1900+RATE_MARKERS[m]+(n+7)*11*PERIODS[m])/1000.0;
        estimate.setText(String.format(Locale.US,"المدة المتوقعة: %.1f ثانية",seconds));
    }
    private void preview(){
        String s=input.getText().toString();counter.setText(s.length()+" / "+MAX_LEN);updateEstimate();
        if(s.isEmpty())s=DEFAULT_MESSAGE;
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
        if(s.isEmpty())s=DEFAULT_MESSAGE;
        if(s.length()>MAX_LEN){status.setText("الحد الأقصى 32 حرفاً.");return;}
        for(int i=0;i<s.length();i++)if(s.charAt(i)<32||s.charAt(i)>126){status.setText("النص يجب أن يحتوي على أحرف ASCII قابلة للطباعة فقط.");return;}
        if(!shield.isChecked()){status.setText("احجب ضوء الفلاش عن العين أولاً.");return;}
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.CAMERA},7);return;}
        // Show the actual transmitted text once sending is authorized.
        if(input.length()==0)input.setText(s);
        final byte[] payload=s.getBytes(StandardCharsets.US_ASCII);
        final int mode=selectedMode;
        hideKeyboard();
        setBusy(true);progress.setProgress(0);elapsed.setText("");status.setText("جارٍ المعايرة والإرسال...");
        worker=new Thread(()->transmit(payload,mode),"optical-messenger");worker.start();
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==7)status.setText(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED?"تم منح الإذن. اضغط إرسال مرة أخرى.":"لم يتم منح إذن الكاميرا.");}
    private void setBusy(boolean busy){send.setEnabled(!busy);cancel.setEnabled(busy);cancel.setVisibility(busy?View.VISIBLE:View.GONE);for(RadioButton rb:speedOptions)rb.setEnabled(!busy);input.setEnabled(!busy);shield.setEnabled(!busy);menu.setEnabled(!busy);}
    private void stop(){Thread t=worker;if(t!=null){t.interrupt();status.setText("جارٍ إلغاء الإرسال...");}}
    @Override protected void onPause(){stop();super.onPause();}
    private String findFlash()throws Exception{
        String fallback=null;for(String id:camera.getCameraIdList()){CameraCharacteristics c=camera.getCameraCharacteristics(id);if(!Boolean.TRUE.equals(c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE)))continue;if(fallback==null)fallback=id;if(Integer.valueOf(CameraCharacteristics.LENS_FACING_BACK).equals(c.get(CameraCharacteristics.LENS_FACING)))return id;}
        if(fallback!=null)return fallback;throw new TransmissionException("لا يوجد فلاش متاح على هذا الهاتف.");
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
                if(now()-target>period*4/10)throw new TransmissionException("تعذّر الحفاظ على توقيت النبضات. جرّب سرعة أبطأ.");
                camera.setTorchMode(id,on);previous=on;
            }
        }
        waitUntil(start+11*period);
    }
    private static int crcByte(int crc,int v){crc^=v&255;for(int i=0;i<8;i++)crc=(crc&128)!=0?((crc<<1)^7)&255:(crc<<1)&255;return crc;}
    private static final class TransmissionException extends Exception {
        TransmissionException(String message){super(message);}
    }
    private String localizedError(Exception error){
        if(error instanceof TransmissionException)return error.getMessage();
        if(error instanceof SecurityException)return "تعذّر الوصول إلى الفلاش. تحقق من إذن الكاميرا.";
        if(error instanceof CameraAccessException){
            switch(((CameraAccessException)error).getReason()){
                case CameraAccessException.CAMERA_IN_USE:
                case CameraAccessException.MAX_CAMERAS_IN_USE:
                    return "الكاميرا أو الفلاش قيد الاستخدام. أغلق التطبيقات الأخرى وأعد المحاولة.";
                case CameraAccessException.CAMERA_DISABLED:
                    return "الوصول إلى الكاميرا معطّل في إعدادات الهاتف.";
                case CameraAccessException.CAMERA_DISCONNECTED:
                    return "انقطع الاتصال بالكاميرا. أعد المحاولة.";
                case CameraAccessException.CAMERA_ERROR:
                    return "حدث خلل في الكاميرا أو الفلاش. أعد المحاولة.";
                default:return "تعذّر الوصول إلى الكاميرا أو الفلاش.";
            }
        }
        if(error instanceof IllegalArgumentException)return "الفلاش غير متاح أو غير مدعوم على هذا الهاتف.";
        return "حدث خطأ غير متوقع أثناء الإرسال. أعد المحاولة.";
    }
    private void transmit(byte[] payload,int mode){
        String id=null,result="اكتمل الإرسال — تحقق من النص على الأردوينو.";long began=now();boolean complete=false;
        try{
            if(camera==null)throw new TransmissionException("خدمة الكاميرا غير متاحة على هذا الهاتف.");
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
        catch(Exception e){android.util.Log.e("LightMessenger","Transmission failed",e);result=localizedError(e);}
        finally{if(id!=null)try{camera.setTorchMode(id,false);}catch(Exception e){complete=false;android.util.Log.e("LightMessenger","Torch cleanup failed",e);result+=" — تعذّر إطفاء الفلاش؛ أطفئه يدوياً.";}}
        final String text=result;final boolean ok=complete;final double seconds=(now()-began)/1e9;
        runOnUiThread(()->{worker=null;setBusy(false);status.setText(text);elapsed.setText(String.format(Locale.US,"%.2f s",seconds));if(ok)progress.setProgress(100);});
    }
}
