package tv.bridge;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.Switch;
import android.widget.TextView;

/** The launcher activity is only for preferences. The overlay never creates this UI. */
public final class Main extends Activity {
    static final String PREFS="appearance", AUTO="auto", DIRECT="direct", ANIMATE="animate", SAMPLE="sample";
    static final String PREFETCH="prefetch", CACHE="cache";
    private Updater updater;
    private SharedPreferences prefs;
    private TextView status,help;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.settings);
        prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        status=findViewById(R.id.status);
        help=findViewById(R.id.help);
        bind(R.id.automatic,AUTO,R.string.auto_help);
        bind(R.id.direct,DIRECT,R.string.direct_help);
        bind(R.id.prefetch,PREFETCH,R.string.prefetch_help);
        bind(R.id.cache,CACHE,R.string.cache_help);
        findViewById(R.id.prefetch).setEnabled(prefs.getBoolean(DIRECT,true));
        bind(R.id.animate,ANIMATE,R.string.animate_help);
        if(Build.VERSION.SDK_INT>=34) bind(R.id.sample,SAMPLE,R.string.sample_help);
        else findViewById(R.id.sample).setVisibility(View.GONE);
        explain(findViewById(R.id.updates),R.string.updates_help);
        explain(findViewById(R.id.daily),R.string.daily_help);
        explain(findViewById(R.id.beta),R.string.beta_help);
        updater=new Updater(this,prefs);
        View access=findViewById(R.id.access);
        explain(access,R.string.instructions);
        access.setOnClickListener(v->{
            try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
            catch(ActivityNotFoundException e){status.setText(R.string.unavailable);}
        });
    }
    private void bind(int id,String key,int description) {
        Switch item=findViewById(id);
        item.setChecked(prefs.getBoolean(key,!PREFETCH.equals(key)));
        item.setOnCheckedChangeListener((v,checked)->{
            prefs.edit().putBoolean(key,checked).apply();
            if(DIRECT.equals(key))findViewById(R.id.prefetch).setEnabled(checked);
            if(CACHE.equals(key) && !checked)
                getSharedPreferences(Resolve.STORE,MODE_PRIVATE).edit().clear().apply();
        });
        explain(item,description);
    }
    private void explain(View item,int description) {
        item.setOnFocusChangeListener((v,focused)->{ if(focused)help.setText(description); });
        if(item.hasFocus())help.setText(description);
    }
    @Override protected void onStart() {
        super.onStart();
        updater.start();
    }
    @Override protected void onResume() {
        super.onResume();
        updater.resume();
        AccessibilityManager manager=getSystemService(AccessibilityManager.class);
        boolean enabled=false;
        for(AccessibilityServiceInfo info:manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            ServiceInfo service=info.getResolveInfo().serviceInfo;
            if(getPackageName().equals(service.packageName) && Reader.class.getName().equals(service.name)) {
                enabled=true;
                break;
            }
        }
        status.setText(enabled?R.string.enabled:R.string.disabled);
        if(!enabled && getCurrentFocus()==null)findViewById(R.id.access).requestFocus();
    }
    @Override protected void onPause(){
        updater.pause();
        super.onPause();
    }
    @Override protected void onDestroy(){
        updater.close();
        super.onDestroy();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        updater.result(request);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        updater.permissionResult(request);
    }
}
