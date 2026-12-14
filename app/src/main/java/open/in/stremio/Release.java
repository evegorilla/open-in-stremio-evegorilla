package open.in.stremio;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Rules shared by the settings screen, the daily job and the installer. */
final class Release {
    static final String REPO="kushs5497/open-in-stremio";
    static final String APK="OpenInStremio.apk";
    static final int MAX_BYTES=32*1024*1024;
    private static final Pattern VERSION=Pattern.compile(
        "([0-9]{1,8})\\.([0-9]{1,8})(?:\\.([0-9]{1,8}))?(?:-beta\\.([0-9]{1,8}))?");
    private static final Pattern CHECKSUM=Pattern.compile("([a-fA-F0-9]{64})[ \\t]+\\*?OpenInStremio\\.apk");
    final String version,notes,digest;
    final int size;
    final boolean beta;

    Release(String version,String notes,boolean beta,int size,String digest) throws IOException {
        if(!valid(version) || (!beta && version.contains("-beta.")) || size<1 || size>MAX_BYTES)
            throw new IOException("Invalid release metadata");
        if(!digest.isEmpty() && !digest.matches("sha256:[0-9a-f]{64}"))
            throw new IOException("Invalid asset digest");
        this.version=version;
        this.notes=notes;
        this.beta=beta;
        this.size=size;
        this.digest=digest;
    }
    String url(){
        return "https://github.com/"+REPO+"/releases/download/v"+version+"/"+APK;
    }
    static boolean valid(String version) { return version!=null && VERSION.matcher(version).matches(); }
    private static int[] parts(String value) {
        Matcher m=VERSION.matcher(value);
        if(!m.matches()) throw new IllegalArgumentException("Unsupported version");
        int[] result={0,0,0,Integer.MAX_VALUE};
        for(int i=0;i<4;i++)if(m.group(i+1)!=null)result[i]=Integer.parseInt(m.group(i+1));
        return result;
    }
    boolean newerThan(String installed) {
        int[] a=parts(version),b=parts(installed);
        for(int i=0;i<4;i++)if(a[i]!=b[i])return a[i]>b[i];
        return false;
    }
    boolean allowsArchive(String currentName,String currentVersion,long currentCode,
                          String name,String archiveVersion,long code,boolean sameSigner) {
        return sameSigner && currentName.equals(name) && version.equals(archiveVersion) &&
                code>currentCode && newerThan(currentVersion);
    }
    void checkBytes(String checksum,int length,byte[] actual) throws IOException {
        Matcher m=CHECKSUM.matcher(checksum.trim());
        if(!m.matches() || length!=size) throw new IOException("Incomplete release");
        String expected=m.group(1);
        byte[] hash=new byte[32];
        for(int i=0;i<hash.length;i++)hash[i]=(byte)Integer.parseInt(expected.substring(i*2,i*2+2),16);
        if(!MessageDigest.isEqual(hash,actual) || (!digest.isEmpty() && !digest.equalsIgnoreCase("sha256:"+expected)))
            throw new IOException("Checksum mismatch");
    }
}
