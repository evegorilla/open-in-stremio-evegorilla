package tv.bridge;

import android.content.ClipData;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.function.IntConsumer;

/** Only the installer receives temporary read access to the verified APK in private cache. */
public final class UpdateProvider extends ContentProvider {
    private static final Uri URI=Uri.parse("content://tv.bridge.updates/"+Release.APK);
    private static final String MIME="application/vnd.android.package-archive";

    private static File file(Context c){return new File(c.getCacheDir(),Release.APK);}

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
    static void prepare(Context context,Release release,IntConsumer progress) throws IOException {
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
            if(Thread.currentThread().isInterrupted() || !temp.setReadOnly() || !temp.renameTo(file(context)))
                throw new IOException("Cannot stage update");
        } finally {temp.delete();}
    }
    static Intent installer(String action) {
        Intent intent=new Intent(action).setDataAndType(URI,MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .putExtra(Intent.EXTRA_RETURN_RESULT,true);
        intent.setClipData(ClipData.newRawUri("Update",URI));
        return intent;
    }
    static void clear(Context context) {file(context).delete();}
    @Override public boolean onCreate(){return true;}
    @Override public String getType(Uri uri){return URI.equals(uri)?MIME:null;}
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
        if(!URI.equals(uri) || !"r".equals(mode))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(getContext()),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order) {
        if(!URI.equals(uri))return null;
        String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
        MatrixCursor cursor=new MatrixCursor(cols);
        MatrixCursor.RowBuilder row=cursor.newRow();
        for(String col:cols) {
            if(OpenableColumns.DISPLAY_NAME.equals(col))row.add(Release.APK);
            else if(OpenableColumns.SIZE.equals(col))row.add(file(getContext()).length());
            else row.add(null);
        }
        return cursor;
    }
    @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
    @Override public int delete(Uri uri,String where,String[] args){throw new UnsupportedOperationException();}
    @Override public int update(Uri uri,ContentValues values,String where,String[] args){throw new UnsupportedOperationException();}
}
