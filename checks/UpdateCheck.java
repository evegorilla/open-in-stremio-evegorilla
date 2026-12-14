package open.in.stremio;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

final class UpdateCheck {
    private static void check(boolean value,String message){
        if(!value)throw new AssertionError(message);
    }
    private static Release release(String version) throws IOException {
        return new Release(version,"",version.contains("-beta."),3,"");
    }
    private interface Attempt {void run() throws IOException;}
    private static void reject(Attempt attempt) throws IOException {
        try {attempt.run();throw new AssertionError("Accepted invalid update");}
        catch(IOException expected){/* fail closed */}
    }
    public static void main(String[] args)throws Exception {
        Release r=release("0.12");
        check(r.newerThan("0.9") && r.newerThan("0.11"),"numeric versions");
        check(!r.newerThan("0.12.0") && !r.newerThan("0.13") && !r.newerThan("1.0"),"no rollback");
        check(r.newerThan("0.12-beta.7") && !release("0.12-beta.9").newerThan("0.12"),"stable upgrade");
        check(release("0.13-beta.10").newerThan("0.13-beta.2"),"numeric beta");
        check(release("1.0.1").newerThan("1.0"),"patch");
        reject(()->release("../latest"));
        reject(()->new Release("1.0-beta.1","",false,1,""));
        reject(()->new Release("1.0","",false,Release.MAX_BYTES+1,""));
        check(r.url().equals("https://github.com/kushs5497/open-in-stremio/releases/download/v0.12/OpenInStremio.apk"),"version-specific URL");
        check(r.allowsArchive("open.in.stremio","0.11",11,"open.in.stremio","0.12",12,true),"valid archive");
        check(!r.allowsArchive("open.in.stremio","0.11",11,"other","0.12",12,true),"wrong app");
        check(!r.allowsArchive("open.in.stremio","0.11",11,"open.in.stremio","0.12",12,false),"wrong key");
        check(!r.allowsArchive("open.in.stremio","0.11",11,"open.in.stremio","0.12",11,true),"old version code");
        check(!r.allowsArchive("open.in.stremio","0.11",11,"open.in.stremio","0.13",13,true),"mismatched tag");
        Release first=release("1.0");
        check(first.newerThan("0.16"),"release ordering");
        check(!first.allowsArchive("tv.bridge","0.16",16,"open.in.stremio","1.0",17,true),"cross-package update");
        check(release("1.1").allowsArchive("open.in.stremio","1.0",17,"open.in.stremio","1.1",18,true),"next update");
        String hash="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        String checksum=hash+"  OpenInStremio.apk\n";
        byte[] bytes=MessageDigest.getInstance("SHA-256").digest("abc".getBytes(StandardCharsets.UTF_8));
        r.checkBytes(checksum,3,bytes);
        new Release("0.12","",false,3,"sha256:"+hash).checkBytes(checksum,3,bytes);
        reject(()->r.checkBytes(checksum,2,bytes));
        reject(()->r.checkBytes(checksum,3,new byte[32]));
        reject(()->r.checkBytes(hash+"  other.apk",3,bytes));
        reject(()->r.checkBytes("not a checksum",3,bytes));
        reject(()->new Release("0.12","",false,3,"sha256:0"+hash.substring(1)).checkBytes(checksum,3,bytes));
        System.out.println("Update version, stable/beta, file integrity and package identity checks passed");
    }
}
