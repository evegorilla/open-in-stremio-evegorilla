package open.in.stremio;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Switch;
import android.widget.TextView;

/** The launcher activity is only for preferences. The overlay never creates this UI. */
public final class Main extends Activity {
    static final String PREFS="appearance", AUTO="auto", DIRECT="direct", ANIMATE="animate", SAMPLE="sample";
    static final String PREFETCH="prefetch", CACHE="cache";
    private static final String EXPANDED="advancedExpanded";
    private View advanced,options;
    private Updater updater;
    private SharedPreferences prefs;
    private TextView status,help;
    private AlertDialog accessHelp;
    private static final String REVIEWED="reviewedUpdate";
    private long updatedAt;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.settings);
        prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        status=findViewById(R.id.status);
        help=findViewById(R.id.help);
        advanced=findViewById(R.id.advanced);
        options=findViewById(R.id.advanced_options);
        advanced.setOnClickListener(v->showAdvanced(!advanced.isActivated()));
        // Reveal the switches after layout without moving focus away from the header.
        findViewById(R.id.advanced_section).addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(advanced.isActivated() && advanced.hasFocus() && b-t>ob-ot)
                v.requestRectangleOnScreen(new Rect(0,0,r-l,b-t),true);
        });
        showAdvanced(state!=null && state.getBoolean(EXPANDED,false));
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
        access.setOnClickListener(v->openAccessibility());
        if(Build.VERSION.SDK_INT>=33) {
            try {
                PackageInfo app=getPackageManager().getPackageInfo(getPackageName(),0);
                if(app.lastUpdateTime>app.firstInstallTime &&
                        app.lastUpdateTime!=prefs.getLong(REVIEWED,0))updatedAt=app.lastUpdateTime;
            } catch(PackageManager.NameNotFoundException ignored){ /* No update to review. */ }
        }
    }
    void openAccessibility() {
        try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        catch(ActivityNotFoundException e){status.setText(R.string.unavailable);}
    }
    // Allow Android to reconnect the service. Only suggest recovery once per installed update.
    private final Runnable reviewUpdate=()->{
        if(updatedAt==0 || !hasWindowFocus() || isFinishing() || isDestroyed())return;
        prefs.edit().putLong(REVIEWED,updatedAt).apply();
        updatedAt=0;
        if(showHealth()!=ServiceHealth.State.RUNNING)accessHelp=UpdateHelp.accessibility(this);
    };
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if(status==null || updatedAt==0)return;
        status.removeCallbacks(reviewUpdate);
        if(focused)status.postDelayed(reviewUpdate,1500);
    }
    private void showAdvanced(boolean open) {
        advanced.setActivated(open);
        advanced.setContentDescription(getString(open?R.string.advanced_open:R.string.advanced_closed));
        explain(advanced,open?R.string.advanced_open_help:R.string.advanced_help);
        if(!open && options.hasFocus())advanced.requestFocus();
        options.setVisibility(open?View.VISIBLE:View.GONE);
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean(EXPANDED,advanced.isActivated());
        super.onSaveInstanceState(out);
    }
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if(advanced.isActivated())showAdvanced(false);
        else super.onBackPressed();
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
    private final Runnable refreshHealth=this::showHealth;
    private boolean observing;
    private final ContentObserver changes=new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override public void onChange(boolean selfChange){ if(observing)showHealth(); }
    };
    private ServiceHealth.State showHealth() {
        String services=null;
        boolean readable=true;
        try {
            services=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        } catch(SecurityException blocked){readable=false;}
        ServiceHealth.State state=Reader.health.state(services,getPackageName(),Reader.class.getName(),readable);
        int message;
        switch(state) {
            case RUNNING: message=R.string.enabled; break;
            case OFF: message=R.string.disabled; break;
            case DISCONNECTED: message=R.string.disconnected; break;
            default: message=R.string.not_running;
        }
        if(state==ServiceHealth.State.RUNNING && accessHelp!=null)accessHelp.dismiss();
        if(!getString(message).contentEquals(status.getText()))status.setText(message);
        return state;
    }
    @Override protected void onResume() {
        super.onResume();
        updater.resume();
        Reader.health.watch(refreshHealth);
        try {
            getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),false,changes);
            observing=true;
        } catch(SecurityException ignored){ /* Service callbacks still report connection changes. */ }
        if(showHealth()!=ServiceHealth.State.RUNNING && getCurrentFocus()==null)
            findViewById(R.id.access).requestFocus();
    }
    @Override protected void onPause(){
        status.removeCallbacks(reviewUpdate);
        Reader.health.unwatch(refreshHealth);
        if(observing) {
            observing=false;
            getContentResolver().unregisterContentObserver(changes);
        }
        updater.pause();
        super.onPause();
    }
    @Override protected void onDestroy(){
        if(accessHelp!=null)accessHelp.dismiss();
        updater.close();
        super.onDestroy();
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        updater.permissionResult(request);
    }
}
