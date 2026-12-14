package open.in.stremio;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.TimeUnit;

/** Optional network-only version check. No APK downloads or installations in the background. */
public final class UpdateJob extends JobService {
    static final String DAILY="dailyUpdates", BETA="includePrereleases";
    private static final String NOTIFIED="notifiedVersion", CHANNEL="app_updates";
    private static final int ID=201;
    private final Handler main=new Handler(Looper.getMainLooper());
    private Thread worker;

    static boolean schedule(Context context,boolean enable) {
        JobScheduler scheduler=context.getSystemService(JobScheduler.class);
        if(!enable) {
            scheduler.cancel(ID);
            clearNotice(context);
            return true;
        }
        JobInfo info=new JobInfo.Builder(ID,new ComponentName(context,UpdateJob.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(TimeUnit.DAYS.toMillis(1))
            .setPersisted(true).build();
        try {return scheduler.schedule(info)==JobScheduler.RESULT_SUCCESS;}
        catch(IllegalStateException | SecurityException blocked){return false;}
    }
    static void clearNotice(Context c) {
        c.getSystemService(NotificationManager.class).cancel(ID);
        c.getSharedPreferences(Main.PREFS,MODE_PRIVATE).edit().remove(NOTIFIED).apply();
    }
    @Override public boolean onStartJob(JobParameters params) {
        SharedPreferences prefs=getSharedPreferences(Main.PREFS,MODE_PRIVATE);
        if(!prefs.getBoolean(DAILY,false))return false;
        boolean beta=prefs.getBoolean(BETA,false);
        worker=new Thread(()->{
            Thread task=Thread.currentThread();
            Release found=null;
            try {found=UpdateClient.latest(beta);}
            catch(Exception ignored){ /* A periodic job will run again with connectivity. */ }
            Release release=found;
            main.post(()->{
                if(worker!=task)return;
                worker=null;
                try {
                    if(release!=null && prefs.getBoolean(DAILY,false) && prefs.getBoolean(BETA,false)==beta)
                        notifyIfNew(prefs,release);
                } finally {jobFinished(params,false);}
            });
        },"Update check");
        worker.start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters params) {
        if(worker!=null)worker.interrupt();
        worker=null;
        return false;
    }
    private void notifyIfNew(SharedPreferences prefs,Release r) {
        String installed=UpdateInstaller.version(this);
        if(!Release.valid(installed) || !r.newerThan(installed)){clearNotice(this);return;}
        if(r.version.equals(prefs.getString(NOTIFIED,"")))return;
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                !=PackageManager.PERMISSION_GRANTED)return;
        NotificationManager manager=getSystemService(NotificationManager.class);
        if(!manager.areNotificationsEnabled())return;
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,"App updates",NotificationManager.IMPORTANCE_LOW));
        Intent launch=new Intent(this,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent open=PendingIntent.getActivity(this,ID,launch,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification notice=new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(getString(R.string.update_available,r.version))
            .setContentText(getString(R.string.update_notification))
            .setContentIntent(open).setOnlyAlertOnce(true).setAutoCancel(true).build();
        manager.notify(ID,notice);
        prefs.edit().putString(NOTIFIED,r.version).apply();
    }
}
