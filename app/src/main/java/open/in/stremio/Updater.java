package open.in.stremio;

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
    private static final int NOTIFICATIONS=103;
    private final Main activity;
    private final SharedPreferences prefs;
    private final Button action;
    private final Switch daily,beta;
    private final TextView versions;
    private final String installed;
    private Release available;
    private Thread task;
    private int pendingFailure;
    private boolean resumed,downloading,awaitingPermission,installing;

    Updater(Main activity,SharedPreferences prefs) {
        this.activity=activity;
        this.prefs=prefs;
        installed=UpdateInstaller.version(activity);
        versions=activity.findViewById(R.id.versions);
        action=activity.findViewById(R.id.updates);
        action.setOnClickListener(v->{
            if(task!=null || installing || awaitingPermission)return;
            if(available==null)check(true);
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
            check(true);
        });
    }

    void resume(){
        resumed=true;
        UpdateInstaller.attach(this);
        if(installStatus())return;
        if(pendingFailure!=0){
            int message=pendingFailure;
            pendingFailure=0;
            failure(message);
            return;
        }
        if(awaitingPermission){
            awaitingPermission=false;
            if(canInstall())download();
            else failure(R.string.permission_denied);
        } else if(task==null)check(false);
    }
    void pause(){
        resumed=false;
        UpdateInstaller.detach(this);
    }
    boolean confirm(Intent prompt) {
        if(!resumed || activity.isFinishing() || activity.isDestroyed())return false;
        try {
            activity.startActivity(prompt);
            return true;
        } catch(ActivityNotFoundException | SecurityException unsupported){return false;}
    }
    boolean installStatus(){
        int message=UpdateInstaller.status(activity,installed);
        installing=message==R.string.start_install;
        if(message==0)return false;
        beta.setEnabled(!installing);
        if(!installing && message!=R.string.install_done && message!=R.string.install_cancelled)
            failure(message);
        else status(activity.getString(message));
        if(message==R.string.install_done){
            available=null;
            label();
            UpdateJob.clearNotice(activity);
        }
        return true;
    }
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
    private void failure(int message) {
        status(activity.getString(message));
        if(resumed && !activity.isFinishing() && !activity.isDestroyed())UpdateHelp.failure(activity,message);
        else pendingFailure=message;
    }
    private void check(boolean requested) {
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
                    if(requested)failure(R.string.check_failed);
                    else status(activity.getString(R.string.check_failed));
                });
            }
        },"Check GitHub release");
        task.start();
    }

    private void showNotes(Release release) {
        String notes=release.notes.substring(0,Math.min(6000,release.notes.length())).trim().replaceAll("(?m)^#{1,6} +","")
            .replace("**","").replaceAll("\\[([^\\]]+)\\]\\(https?://[^)]+\\)","$1");
        int gap=Math.round(8*activity.getResources().getDisplayMetrics().density);
        new AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.update_available,display(release)))
            .setMessage(notes.isEmpty()?activity.getString(R.string.release_fallback):UpdateHelp.releaseNotes(notes,gap))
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
        new AlertDialog.Builder(activity).setTitle(R.string.permission_title).setMessage(UpdateHelp.format(activity.getString(R.string.permission_help)))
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
                failure(R.string.permission_missing);
            }).show();
    }
    private void download(){
        if(available==null || task!=null || installing)return;
        final Release release=available;
        Context context=activity.getApplicationContext();
        downloading=true;
        beta.setEnabled(false);
        status(activity.getString(R.string.downloading,0));
        task=new Thread(()->{
            Thread owner=Thread.currentThread();
            boolean[] verified={false};
            try {
                int id=UpdateInstaller.prepare(context,release,
                    pct->post(owner,()->status(pct==100?activity.getString(R.string.verifying):
                        activity.getString(R.string.downloading,pct))),
                    ()->{
                        verified[0]=true;
                        post(owner,()->status(activity.getString(R.string.preparing_install)));
                    });
                activity.runOnUiThread(()->{
                    if(task!=owner || activity.isFinishing() || activity.isDestroyed()){
                        UpdateInstaller.abandon(context,id);
                        return;
                    }
                    task=null;
                    downloading=false;
                    if(!resumed || !canInstall()){
                        UpdateInstaller.abandon(context,id);
                        if(resumed)failure(R.string.permission_denied);
                        else status(activity.getString(R.string.install_cancelled));
                    } else {
                        installing=UpdateInstaller.commit(context,id,release.version);
                        if(installing)status(activity.getString(R.string.start_install));
                        else failure(R.string.install_unavailable);
                    }
                    beta.setEnabled(!installing);
                });
            } catch(Exception e) {
                int error=verified[0]?R.string.install_unavailable:
                    e instanceof SecurityException?R.string.update_rejected:R.string.download_failed;
                post(owner,()->{
                    task=null;
                    downloading=false;
                    beta.setEnabled(true);
                    failure(error);
                });
            }
        },"Prepare verified update");
        task.start();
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
