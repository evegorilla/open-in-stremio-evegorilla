package tv.bridge;

import android.Manifest;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Only Main owns this controller. It never runs from the accessibility overlay. */
final class Updater {
    private static final int INSTALL=102, NOTIFICATIONS=103;
    private final Main activity;
    private final SharedPreferences prefs;
    private final Button action;
    private final Switch daily,beta;
    private final TextView versions;
    private final String installed;
    private Release available;
    private Thread task;
    private boolean resumed,downloading,awaitingPermission,installing;

    Updater(Main activity,SharedPreferences prefs) {
        this.activity=activity;
        this.prefs=prefs;
        installed=UpdateProvider.version(activity);
        versions=activity.findViewById(R.id.versions);
        action=activity.findViewById(R.id.updates);
        action.setOnClickListener(v->{
            if(task!=null || installing || awaitingPermission)return;
            if(available==null)check();
            else showNotes(available);
        });
        daily=activity.findViewById(R.id.daily);
        daily.setChecked(prefs.getBoolean(UpdateJob.DAILY,false));
        daily.setOnClickListener(v->changeDaily());
        beta=activity.findViewById(R.id.beta);
        beta.setChecked(prefs.getBoolean(UpdateJob.BETA,false));
        beta.setOnClickListener(v->{
            prefs.edit().putBoolean(UpdateJob.BETA,beta.isChecked()).apply();
            UpdateJob.clearNotice(activity);
            check();
        });
    }

    void start(){
        if(task==null && !awaitingPermission && !installing)check();
    }
    void resume(){
        resumed=true;
        if(awaitingPermission){
            awaitingPermission=false;
            if(canInstall())download();
            else status(activity.getString(R.string.permission_denied));
        }
    }
    void pause(){resumed=false;}
    void close(){
        if(task!=null)task.interrupt();
        task=null;
    }
    private void status(String text){
        versions.setText(activity.getString(R.string.installed_status,installed,text));
    }
    private void label(){
        if(available==null)action.setText(R.string.check_updates);
        else action.setText(activity.getString(R.string.update_to,display(available)));
    }
    private String display(Release r){return r.beta?r.version+" (beta)":r.version;}
    private void post(Thread owner,Runnable update) {
        activity.runOnUiThread(()->{
            if(owner==task && !activity.isFinishing() && !activity.isDestroyed())update.run();
        });
    }
    private void check() {
        if(downloading)return;
        if(task!=null)task.interrupt();
        available=null;
        label();
        status(activity.getString(R.string.checking));
        boolean includeBetas=beta.isChecked();
        task=new Thread(()->{
            Thread owner=Thread.currentThread();
            try {
                Release found=UpdateClient.latest(includeBetas);
                boolean newer=found.newerThan(installed);
                post(owner,()->{
                    task=null;
                    available=newer?found:null;
                    label();
                    status(activity.getString(newer?R.string.update_available:R.string.current,display(found)));
                    if(!newer)UpdateJob.clearNotice(activity);
                });
            } catch(Exception failure) {
                post(owner,()->{
                    task=null;
                    status(activity.getString(R.string.check_failed));
                });
            }
        },"Check GitHub release");
        task.start();
    }

    private void showNotes(Release release) {
        String notes=release.notes.substring(0,Math.min(6000,release.notes.length())).trim().replaceAll("(?m)^#{1,6} +","")
            .replace("**","").replace("`","").replaceAll("\\[([^\\]]+)\\]\\(https?://[^)]+\\)","$1");
        new AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.update_available,display(release)))
            .setMessage(notes.isEmpty()?activity.getString(R.string.release_fallback):notes)
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(R.string.download,(dialog,which)->{
                if(canInstall())download();
                else explainPermission();
            }).show();
    }
    private boolean canInstall() {
        try {return activity.getPackageManager().canRequestPackageInstalls();}
        catch(SecurityException blocked){return false;}
    }
    private void explainPermission(){
        new AlertDialog.Builder(activity).setTitle(R.string.permission_title).setMessage(R.string.permission_help)
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(R.string.open_settings,(dialog,which)->{
                Intent[] routes={
                    new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName())),
                    new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES), new Intent(Settings.ACTION_SECURITY_SETTINGS)
                };
                for(Intent route:routes) {
                    try {
                        activity.startActivity(route);
                        awaitingPermission=true;
                        return;
                    } catch(ActivityNotFoundException | SecurityException unavailable){ /* Try the broader settings page. */ }
                }
                status(activity.getString(R.string.permission_missing));
            }).show();
    }
    void result(int request){
        if(request==INSTALL && installing) {
            installing=false;
            UpdateProvider.clear(activity);
            check();
        }
    }
    private void download(){
        if(available==null || task!=null)return;
        final Release release=available;
        Context context=activity.getApplicationContext();
        downloading=true;
        beta.setEnabled(false);
        status(activity.getString(R.string.downloading,0));
        task=new Thread(()->{
            Thread owner=Thread.currentThread();
            try {
                UpdateProvider.prepare(context,release,pct->post(owner,()->
                    status(pct==100?activity.getString(R.string.verifying):activity.getString(R.string.downloading,pct))));
                post(owner,()->finishDownload(0));
            } catch(Exception e) {
                post(owner,()->finishDownload(e instanceof SecurityException?R.string.update_rejected:R.string.download_failed));
            }
        },"Download and verify APK");
        task.start();
    }
    @SuppressWarnings("deprecation")
    private void finishDownload(int error) {
        task=null;
        downloading=false;
        beta.setEnabled(true);
        if(error!=0){status(activity.getString(error));return;}
        if(!resumed || !canInstall()){
            UpdateProvider.clear(activity);
            status(resumed?activity.getString(R.string.permission_denied):activity.getString(R.string.update_available,display(available)));
            return;
        }
        status(activity.getString(R.string.start_install));
        for(String route:new String[]{Intent.ACTION_INSTALL_PACKAGE,Intent.ACTION_VIEW}){
            try {
                installing=true;
                activity.startActivityForResult(UpdateProvider.installer(route),INSTALL);
                return;
            } catch(ActivityNotFoundException | SecurityException unsupported) { installing=false; }
        }
        UpdateProvider.clear(activity);
        status(activity.getString(R.string.install_unavailable));
    }

    private void changeDaily() {
        if(daily.isChecked() && Build.VERSION.SDK_INT>=33 &&
                activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFICATIONS);
        } else applyDaily();
    }
    void permissionResult(int request) {
        if(request==NOTIFICATIONS)applyDaily();
    }
    private void applyDaily(){
        boolean enable=daily.isChecked();
        if(enable && (!activity.getSystemService(NotificationManager.class).areNotificationsEnabled()
                || !UpdateJob.schedule(activity,true))) {
            enable=false;
            daily.setChecked(false);
            Toast.makeText(activity,R.string.daily_unavailable,Toast.LENGTH_LONG).show();
        }
        if(!enable)UpdateJob.schedule(activity,false);
        prefs.edit().putBoolean(UpdateJob.DAILY,enable).apply();
    }
}
