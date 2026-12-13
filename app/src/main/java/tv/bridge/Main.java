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
        bind(R.id.animate,ANIMATE,R.string.animate_help);
        if(Build.VERSION.SDK_INT>=34) bind(R.id.sample,SAMPLE,R.string.sample_help);
        else findViewById(R.id.sample).setVisibility(View.GONE);
        View access=findViewById(R.id.access);
        explain(access,R.string.instructions);
        access.setOnClickListener(v->{
            try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
            catch(ActivityNotFoundException e){status.setText(R.string.unavailable);}
        });
    }
    private void bind(int id,String key,int description) {
        Switch item=findViewById(id);
        item.setChecked(prefs.getBoolean(key,true));
        item.setOnCheckedChangeListener((v,checked)->prefs.edit().putBoolean(key,checked).apply());
        explain(item,description);
    }
    private void explain(View item,int description) {
        item.setOnFocusChangeListener((v,focused)->{ if(focused)help.setText(description); });
        if(item.hasFocus())help.setText(description);
    }
    @Override protected void onResume() {
        super.onResume();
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
        if(!enabled)findViewById(R.id.access).requestFocus();
    }
}
