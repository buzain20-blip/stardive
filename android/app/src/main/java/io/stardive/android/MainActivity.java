package io.stardive.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.IOException;

public class MainActivity extends Activity {
    private static final int INK=0xfff0f6ff, MUTED=0xffa5b6ca, TEAL=0xff71e4cf, PANEL=0xff182638, BG=0xff101a28;
    private static final int VOICE=5;
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private EditText input;
    private TextView status, details;
    private Button run, route;
    private Switch ar, speak;
    private Commands.Plan pending;
    private TextToSpeech tts;
    private boolean voiceReady;
    private int generation;

    private int dp(int p){return (int)(getResources().getDisplayMetrics().density*p+.5f);}
    private GradientDrawable rounded(int color,int radius){
        GradientDrawable b=new GradientDrawable(); b.setColor(color); b.setCornerRadius(dp(radius)); return b;
    }
    private TextView line(String text,int size,int color){
        TextView t=new TextView(this); t.setText(text); t.setTextColor(color); t.setTextSize(size); return t;
    }
    private Button button(String label,Runnable f){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false); b.setOnClickListener(v->f.run()); return b;
    }
    private LinearLayout column(){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;
    }
    private void add(LinearLayout l,View v,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);l.addView(v,p);
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        scroll.setClipToPadding(false);
        scroll.setOnApplyWindowInsetsListener((v,inset)->{
            android.graphics.Insets bars=inset.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            return inset;
        });
        LinearLayout wrap=column();wrap.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);wrap.setPadding(dp(20),dp(25),dp(20),dp(22));
        scroll.addView(wrap,new ScrollView.LayoutParams(-1,-2));
        LinearLayout page=column(); int width=getResources().getConfiguration().screenWidthDp;
        wrap.addView(page,new LinearLayout.LayoutParams(width>680?dp(630):-1,-2));
        TextView brand=line("✦   S T A R D I V E   /   A N D R O I D",14,TEAL);brand.setTypeface(null,Typeface.BOLD);add(page,brand,0);
        TextView title=line("Tell it what to do",34,INK);title.setTypeface(null,Typeface.BOLD);add(page,title,10);
        add(page,line("Say it or type it. Preview the action before it runs.",16,MUTED),4);
        LinearLayout card=column();card.setBackground(rounded(PANEL,22));card.setPadding(dp(18),dp(16),dp(18),dp(16));add(page,card,22);
        status=line("READY",14,TEAL);status.setTypeface(null,Typeface.BOLD);add(card,status,0);
        details=line("Try “calculate 5 times 5” or “افتح الإعدادات”.",16,INK);details.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);add(card,details,5);
        input=new EditText(this);input.setId(R.id.command_input);input.setTextColor(INK);input.setHintTextColor(MUTED);input.setHint("Type a command / اكتب طلبك");
        input.setSingleLine(false); input.setMaxLines(4);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(600)});
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setImeOptions(EditorInfo.IME_ACTION_GO); add(page,input,16);
        input.setOnEditorActionListener((v,id,e)->{if(id==EditorInfo.IME_ACTION_GO){preview();return true;}return false;});
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                generation++;pending=null;if(run!=null)run.setEnabled(false);if(route!=null)route.setEnabled(true);
            }
            public void afterTextChanged(Editable e){}
        });
        LinearLayout pair=new LinearLayout(this);
        Button mic=button("🎙  Speak",this::listen), pv=button("Preview",this::preview);
        pair.addView(mic,new LinearLayout.LayoutParams(0,-2,1));pair.addView(pv,new LinearLayout.LayoutParams(0,-2,1));add(page,pair,8);
        run=button("Run approved action",this::execute);run.setEnabled(false);add(page,run,4);
        route=button("Interpret with OpenRouter",this::cloud);add(page,route,0);
        add(page,button("Stop / Clear action",this::stop),0);
        ar=new Switch(this);ar.setText("Arabic voice input • عربي");ar.setChecked(getPreferences(0).getBoolean("ar",true));
        ar.setOnCheckedChangeListener((v,x)->getPreferences(0).edit().putBoolean("ar",x).apply());add(page,ar,10);
        speak=new Switch(this);speak.setText("Read result aloud");speak.setChecked(getPreferences(0).getBoolean("tts",false));
        speak.setOnCheckedChangeListener((v,x)->{getPreferences(0).edit().putBoolean("tts",x).apply(); if(!x&&tts!=null)tts.stop();});add(page,speak,4);
        add(page,button("Provider & privacy",this::provider),10);
        add(page,line("No account or API key for built-in actions. Speech uses your Android speech provider.",13,MUTED),8);
        if(saved!=null){input.setText(saved.getString("input",""));details.setText(saved.getString("details",""));status.setText(saved.getString("status","READY"));}
        scroll.setFocusableInTouchMode(true);setContentView(scroll);scroll.requestFocus();
        tts=new TextToSpeech(this,s->voiceReady=s==TextToSpeech.SUCCESS);
    }
    @Override protected void onSaveInstanceState(Bundle b){
        b.putString("input",input.getText().toString());b.putString("details",details.getText().toString());b.putString("status",status.getText().toString());super.onSaveInstanceState(b);
    }
    private void show(String mode,String message){status.setText(mode);details.setText(message);}
    private void stop(){
        generation++;pending=null;run.setEnabled(false);route.setEnabled(true);
        if(tts!=null)tts.stop();show("STOPPED","No pending action.");
    }
    private void listen(){
        stop();
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
          .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
          .putExtra(RecognizerIntent.EXTRA_LANGUAGE,ar.isChecked()?"ar-EG":"en-US")
          .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1).putExtra(RecognizerIntent.EXTRA_PROMPT,ar.isChecked()?"قول طلبك":"Say your command");
        try{show("LISTENING","Android voice input is open.");startActivityForResult(i,VOICE);}
        catch(ActivityNotFoundException e){show("VOICE UNAVAILABLE","No Android speech provider is installed. You can type the command.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=VOICE)return;
        ArrayList<String> found=data!=null?data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS):null;
        if(result==RESULT_OK&&found!=null&&!found.isEmpty()){input.setText(found.get(0));preview();}
        else show("READY","No speech result. Retry or type your command.");
    }
    private void preview(){
        generation++;route.setEnabled(true);
        String s=input.getText().toString();
        Commands.Plan p=Commands.parse(s);
        if(p!=null&&p.action().equals("stop")) {stop();return;}
        setPlan(p);
    }
    private void setPlan(Commands.Plan p){
        pending=p;run.setEnabled(p!=null);
        if(p==null){show("NO ACTION","Try a calculation, open an app, open Settings, search, find a place, or draft text.");return;}
        show("REVIEW",switch(p.action()){
            case "open" -> "Open installed app: "+p.argument();
            case "settings" -> "Open Android Settings.";
            case "search" -> "Open browser with search: "+p.argument();
            case "maps" -> "Open map search: "+p.argument();
            case "draft" -> "Keep this as a draft (nothing gets sent):\n"+p.argument();
            case "calculate" -> "Calculate: "+p.argument();
            default -> "Unsupported";
        });
    }
    private void execute(){
        Commands.Plan p=pending;pending=null;run.setEnabled(false);
        if(p==null)return;
        try{
            String response=switch(p.action()){
                case "settings" -> {startActivity(new Intent(Settings.ACTION_SETTINGS));yield "Opened Android Settings.";}
                case "open" -> openApp(p.argument());
                case "search" -> {view("https://www.google.com/search?q="+Uri.encode(p.argument()));yield "Opened browser search.";}
                case "maps" -> {view("https://www.google.com/maps/search/?api=1&query="+Uri.encode(p.argument()));yield "Opened map search.";}
                case "draft" -> {draft(p.argument());yield "Draft ready. Nothing sent.";}
                case "calculate" -> "Result: "+Commands.calculate(p.argument());
                default -> throw new IllegalArgumentException();
            };
            show("DONE",response);
            if(voiceReady&&speak.isChecked()){
                Locale language=Commands.arabic(input.getText().toString())?Locale.forLanguageTag("ar-EG"):Locale.US;
                if(tts.setLanguage(language)>=TextToSpeech.LANG_AVAILABLE){
                    String spoken=response;
                    if(Commands.arabic(input.getText().toString())){
                        spoken=p.action().equals("calculate")?"الناتج "+response.substring(8):switch(p.action()){
                            case "settings" -> "فتحت الإعدادات."; case "open" -> "فتحت التطبيق.";
                            case "search" -> "فتحت البحث."; case "maps" -> "فتحت الخريطة.";
                            case "draft" -> "المسودة جاهزة. مفيش حاجة اتبعتت."; default -> response;
                        };
                    }
                    tts.speak(spoken,TextToSpeech.QUEUE_FLUSH,null,"stardive-result");
                }
            }
        }catch(ArithmeticException e){show("ERROR","Cannot divide by zero.");}
        catch(ActivityNotFoundException e){show("ACTION UNAVAILABLE","No matching app is installed, or no browser is available.");}
        catch(SecurityException|IllegalArgumentException e){show("ACTION BLOCKED","Android did not allow this action.");}
    }
    private void view(String url){startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
    private String openApp(String label){
        String exact=Commands.label(label); String alias=switch(exact){
            case "الحاسبة","الالة الحاسبة","اله حاسبه","calc" -> "calculator";
            case "الساعة" -> "clock"; case "الكاميرا" -> "camera"; case "الخرائط" -> "maps";
            default -> exact;
        };
        Intent q=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        LinkedHashMap<String,ResolveInfo> hits=new LinkedHashMap<>();
        for(ResolveInfo r:getPackageManager().queryIntentActivities(q,0)){
            String found=Commands.label(r.loadLabel(getPackageManager()).toString());
            if(found.equals(exact)||found.equals(alias))hits.put(r.activityInfo.packageName,r);
        }
        if(hits.isEmpty())throw new ActivityNotFoundException();
        if(hits.size()!=1) throw new IllegalArgumentException();
        ResolveInfo r=hits.values().iterator().next();
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(r.activityInfo.packageName,r.activityInfo.name));
        return "Opened "+r.loadLabel(getPackageManager())+".";
    }
    private void draft(String x){
        new AlertDialog.Builder(this).setTitle("Draft • not sent").setMessage(x).setNegativeButton("Close",null)
            .setNeutralButton("Copy",(d,w)->((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Stardive draft",x))).show();
    }
    private void provider(){
        LinearLayout panel=column();panel.setPadding(dp(24),dp(6),dp(24),0);
        add(panel,line("Optional. The key is encrypted on this phone. Only text you explicitly send is shared with OpenRouter; usage may cost money.",15,INK),0);
        EditText model=new EditText(this);model.setHint("Model ID from OpenRouter");model.setSingleLine(true);
        model.setText(getSharedPreferences("provider",0).getString("model",""));add(panel,model,8);
        EditText key=new EditText(this);key.setHint("OpenRouter API key");key.setInputType(129);key.setSaveEnabled(false);add(panel,key,8);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("OpenRouter").setView(panel).setNegativeButton("Cancel",null)
            .setNeutralButton("Remove key",(z,w)->{try{Router.clear(this);show("READY","Provider key removed.");}catch(Exception e){show("ERROR","Could not remove key.");}})
            .setPositiveButton("Save",null).create();
        d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{
            String m=model.getText().toString().strip(),k=key.getText().toString().strip();
            if(!m.matches("[A-Za-z0-9][A-Za-z0-9._:/-]{2,120}")||!k.matches("[A-Za-z0-9_.-]{12,512}")){key.setError("Enter a valid model ID and API key.");return;}
            try{Router.save(this,m,k);key.setText("");d.dismiss();show("READY","Provider saved locally.");}catch(Exception e){key.setError("Android Keystore could not save the key.");}
        }));
        d.show();
    }
    private void cloud(){
        String text=input.getText().toString().strip();
        if(text.isBlank()){show("READY","Enter or dictate a request first.");return;}
        if(!getSharedPreferences("provider",0).contains("cipher")){provider();return;}
        new AlertDialog.Builder(this).setTitle("Send this text to OpenRouter?").setMessage(text+"\n\nThis may use paid tokens. Any proposed action still needs your approval.")
            .setNegativeButton("Cancel",null).setPositiveButton("Send",(a,b)->{
                final int current=++generation;pending=null;run.setEnabled(false);route.setEnabled(false);show("INTERPRETING","Waiting for a proposal. Nothing has run.");
                executor.submit(()->{
                    try{Commands.Plan p=Router.route(this,text);runOnUiThread(()->{if(current==generation&&!isDestroyed()){route.setEnabled(true);setPlan(p);}});}
                    catch(Exception e){runOnUiThread(()->{if(current==generation&&!isDestroyed()){
                        route.setEnabled(true);
                        String message=e.getMessage();
                        show("PROVIDER ERROR",message!=null&&message.matches("OpenRouter HTTP [0-9]{3}")?message:"No usable reply. Check network, key or model; built-in actions still work.");
                    }});}
                });
            }).show();
    }
    @Override protected void onDestroy(){generation++;executor.shutdownNow();if(tts!=null){tts.stop();tts.shutdown();}super.onDestroy();}
}
