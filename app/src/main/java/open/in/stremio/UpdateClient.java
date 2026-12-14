package open.in.stremio;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.function.IntConsumer;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Unauthenticated, bounded HTTPS reads. No title data is included in these requests. */
final class UpdateClient {
    private static final String API="https://api.github.com/repos/"+Release.REPO+"/releases";
    static Release latest(boolean includeBetas) throws IOException,JSONException {
        String json=text(API+(includeBetas?"?per_page=20":"/latest"),1024*1024);
        return parse(json,includeBetas);
    }
    static Release parse(String json,boolean includeBetas) throws JSONException,IOException {
        JSONArray releases=includeBetas?new JSONArray(json):new JSONArray().put(new JSONObject(json));
        Release best=null;
        for(int i=0;i<releases.length();i++){
            JSONObject item=releases.getJSONObject(i);
            boolean beta=item.getBoolean("prerelease");
            String tag=item.getString("tag_name");
            if(item.getBoolean("draft") || (beta && !includeBetas) || !tag.startsWith("v")
                    || !Release.valid(tag.substring(1)))continue;
            JSONObject apk=null;
            boolean checksum=false;
            JSONArray files=item.getJSONArray("assets");
            for(int j=0;j<files.length();j++){
                JSONObject asset=files.getJSONObject(j);
                if(!"uploaded".equals(asset.getString("state")))continue;
                String name=asset.getString("name");
                if(Release.APK.equals(name))apk=asset;
                if((Release.APK+".sha256").equals(name))checksum=true;
            }
            if(apk==null || !checksum)continue;
            long size=apk.getLong("size");
            if(size<=0 || size>Release.MAX_BYTES)continue;
            Release r=new Release(tag.substring(1),item.isNull("body")?"":item.optString("body"),beta,
                (int)size,apk.isNull("digest")?"":apk.getString("digest"));
            if(best==null || r.newerThan(best.version))best=r;
        }
        if(best==null)throw new IOException("No matching release");
        return best;
    }

    static void download(Release r,File file,IntConsumer progress) throws IOException {
        String checksum=text(r.url()+".sha256",512);
        MessageDigest digest;
        try { digest=MessageDigest.getInstance("SHA-256"); }
        catch(NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
        int bytes;
        try(OutputStream out=new FileOutputStream(file)){
            bytes=read(r.url(),r.size,out,digest,progress);
        }
        r.checkBytes(checksum,bytes,digest.digest());
    }
    private static String text(String url,int limit) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        read(url,limit,out,null,null);
        return new String(out.toByteArray(),StandardCharsets.UTF_8);
    }
    static boolean allowed(URL url) {
        String host=url.getHost();
        return "https".equals(url.getProtocol()) && url.getUserInfo()==null &&
            (url.getPort()==-1 || url.getPort()==443) &&
            ("api.github.com".equals(host) || "github.com".equals(host)
            || "release-assets.githubusercontent.com".equals(host) || "objects.githubusercontent.com".equals(host));
    }
    private static int read(String source,int limit,OutputStream out,MessageDigest digest,IntConsumer progress)
            throws IOException {
        URL url=new URL(source);
        for(int hop=0;hop<5;hop++) {
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            if(!allowed(url))throw new IOException("Untrusted download location");
            HttpURLConnection c=(HttpURLConnection)url.openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            c.setUseCaches(false);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent","Open-in-Stremio-Android-TV");
            c.setRequestProperty("Accept-Encoding","identity");
            try {
                int status=c.getResponseCode();
                if(status==301 || status==302 || status==303 || status==307 || status==308) {
                    String location=c.getHeaderField("Location");
                    if(location==null)throw new IOException("Missing redirect");
                    url=new URL(url,location);
                    continue;
                }
                if(status!=200 || c.getContentLengthLong()>limit)throw new IOException("Invalid response");
                int total=0,last=-1;
                try(InputStream in=c.getInputStream()) {
                    byte[] buffer=new byte[16384];
                    for(int n;(n=in.read(buffer))!=-1;){
                        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                        total+=n;
                        if(total>limit)throw new IOException("Asset too large");
                        out.write(buffer,0,n);
                        if(digest!=null)digest.update(buffer,0,n);
                        int pct=(int)(total*100L/limit);
                        if(progress!=null && last!=pct){last=pct;progress.accept(pct);}
                    }
                }
                return total;
            } finally {c.disconnect();}
        }
        throw new IOException("Too many redirects");
    }
}
