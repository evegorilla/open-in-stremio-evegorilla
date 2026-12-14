package open.in.stremio;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.util.function.IntConsumer;

/** Private, explicit callback for the self-update session. Only a resumed screen may show a prompt. */
public final class UpdateInstaller extends BroadcastReceiver {
    private static final String SESSION="session", FINISHING="finishing", TARGET="target", RESULT="result";
    private static Updater foreground;

    static void attach(Updater screen){foreground=screen;}
    static void detach(Updater screen){if(foreground==screen)foreground=null;}

    private static SharedPreferences state(Context c){
        return c.getSharedPreferences("install",Context.MODE_PRIVATE);
    }
    private static PackageInstaller installer(Context c){return c.getPackageManager().getPackageInstaller();}

    private static PackageInfo installed(Context c,int flags) {
        try {return c.getPackageManager().getPackageInfo(c.getPackageName(),flags);}
        catch(PackageManager.NameNotFoundException e){throw new IllegalStateException(e);}
    }
    static String version(Context c){return installed(c,0).versionName;}
    @SuppressWarnings("deprecation")
    private static long code(PackageInfo info){
        return Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
    }
    @SuppressWarnings("deprecation")
    private static Signature singleSigner(PackageInfo info) {
        Signature[] signers;
        if(Build.VERSION.SDK_INT>=28) {
            if(info.signingInfo==null)return null;
            signers=info.signingInfo.getApkContentsSigners();
        } else signers=info.signatures;
        return signers!=null && signers.length==1?signers[0]:null;
    }
    @SuppressWarnings("deprecation")
    static int prepare(Context context,Release release,IntConsumer progress,Runnable verified) throws IOException {
        File temp=File.createTempFile("update-", ".apk",context.getCacheDir());
        try {
            UpdateClient.download(release,temp,progress);
            int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
            PackageInfo own=installed(context,flags);
            PackageInfo next=context.getPackageManager().getPackageArchiveInfo(temp.getAbsolutePath(),flags);
            Signature signer=singleSigner(own);
            if(next==null || !release.allowsArchive(own.packageName,own.versionName,code(own),
                    next.packageName,next.versionName,code(next),signer!=null && signer.equals(singleSigner(next))))
                throw new SecurityException("Unexpected package, version or signing certificate");
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            verified.run();
            return stage(context,temp);
        } finally {temp.delete();}
    }

    private static int stage(Context c,File file) throws IOException {
        PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(c.getPackageName());
        params.setSize(file.length());
        if(Build.VERSION.SDK_INT>=31)
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
        if(Build.VERSION.SDK_INT>=33)
            params.setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE);
        PackageInstaller pi=installer(c);
        int id=pi.createSession(params);
        try(PackageInstaller.Session session=pi.openSession(id);
            FileInputStream in=new FileInputStream(file);
            OutputStream out=session.openWrite("base.apk",0,file.length())) {
            byte[] buffer=new byte[16384];
            for(int n;(n=in.read(buffer))!=-1;) {
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                out.write(buffer,0,n);
            }
            session.fsync(out);
            return id;
        } catch(IOException | RuntimeException failure) {
            abandon(c,id);
            throw failure;
        }
    }

    static void abandon(Context c,int id){
        try {installer(c).abandonSession(id);}
        catch(RuntimeException ignored){ /* Already finished or inaccessible. */ }
    }

    static boolean commit(Context c,int id,String version) {
        SharedPreferences pending=state(c);
        try(PackageInstaller.Session session=installer(c).openSession(id)) {
            // PackageInstaller fills in the session ID, status and Android confirmation intent.
            int flags=PendingIntent.FLAG_CANCEL_CURRENT;
            if(Build.VERSION.SDK_INT>=31)flags|=PendingIntent.FLAG_MUTABLE;
            PendingIntent reply=PendingIntent.getBroadcast(c,id,
                    new Intent(c,UpdateInstaller.class).setAction(action(id)),flags);
            pending.edit().clear().putInt(SESSION,id).putString(TARGET,version).apply();
            session.commit(reply.getIntentSender());
            return true;
        } catch(IOException | RuntimeException failure) {
            pending.edit().clear().apply();
            abandon(c,id);
            return false;
        }
    }
    private static String action(int id){return "open.in.stremio.INSTALL."+id;}

    @SuppressWarnings("deprecation")
    @Override public void onReceive(Context context,Intent intent) {
        int id=intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID,-1);
        SharedPreferences pending=state(context);
        if(id<0 || !action(id).equals(intent.getAction()))return;
        int status=intent.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
        // Android may remove the session just before delivering its terminal broadcast.
        if(id!=pending.getInt(SESSION,-1) &&
                (id!=pending.getInt(FINISHING,-1) || status==PackageInstaller.STATUS_PENDING_USER_ACTION))return;
        if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
            Intent prompt=intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if(foreground!=null && prompt!=null && foreground.confirm(prompt))return;
            // The user left settings or this TV has no installer UI. Never launch from the background.
            abandon(context,id);
            status=foreground==null?PackageInstaller.STATUS_FAILURE_ABORTED:PackageInstaller.STATUS_FAILURE;
        }
        pending.edit().clear().putInt(RESULT,status).apply();
        if(foreground!=null)foreground.installStatus();
    }

    // Consume a terminal result once, including after Android replaced the app process.
    static int status(Context context,String installed) {
        SharedPreferences pending=state(context);
        int id=pending.getInt(SESSION,-1);
        if(id>=0){
            if(installed.equals(pending.getString(TARGET,""))){
                pending.edit().clear().apply();
                return R.string.install_done;
            }
            try {
                if(installer(context).getSessionInfo(id)!=null)return R.string.start_install;
            } catch(RuntimeException ignored){ /* Let the user retry if Android lost the session. */ }
            pending.edit().clear().putInt(FINISHING,id).apply();
            return R.string.install_unavailable;
        }
        if(!pending.contains(RESULT))return 0;
        int status=pending.getInt(RESULT,PackageInstaller.STATUS_FAILURE);
        pending.edit().clear().apply();
        switch(status){
            case PackageInstaller.STATUS_SUCCESS:return R.string.install_done;
            case PackageInstaller.STATUS_FAILURE_ABORTED:return R.string.install_cancelled;
            case PackageInstaller.STATUS_FAILURE_STORAGE:return R.string.install_storage;
            case PackageInstaller.STATUS_FAILURE_BLOCKED:return R.string.install_blocked;
            case PackageInstaller.STATUS_FAILURE_CONFLICT:
            case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE:
            case PackageInstaller.STATUS_FAILURE_INVALID:return R.string.install_incompatible;
            default:return R.string.install_unavailable;
        }
    }
}
