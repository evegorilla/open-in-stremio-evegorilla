package open.in.stremio;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;

/** A bounded private index. Keep the title and year out of the stored keys. */
final class TitleCache {
    static final long TTL=30L*24*60*60*1000;
    static final int LIMIT=128;

    interface Store {
        String get(String key);
        Map<String,?> all();
        void replace(Map<String,String> entries);
    }
    private final Store store;
    TitleCache(Store store){ this.store=store; }

    static String key(String title,String year) {
        try {
            byte[] data=(year+"\n"+Match.key(title)).getBytes(StandardCharsets.UTF_8);
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder out=new StringBuilder();
            for(byte b:digest)out.append(Integer.toHexString(256+(b&255)),1,3);
            return out.toString();
        } catch(NoSuchAlgorithmException impossible){ throw new AssertionError(impossible); }
    }

    private static long validSince(String value,long now) {
        if(value==null || !value.matches("[0-9]{1,16}:(movie|series):tt[0-9]+"))return -1;
        long stamp=Long.parseLong(value.substring(0,value.indexOf(':')));
        return stamp<=now && now-stamp<TTL ? stamp : -1;
    }

    String[] get(String key,long now) {
        String entry=store.get(key);
        if(validSince(entry,now)<0)return null;
        String[] parts=entry.split(":");
        return new String[]{parts[1],parts[2]};
    }
    void put(String key,String[] match,long now) {
        Map<String,String> keep=new HashMap<>();
        String oldest=null;
        long first=Long.MAX_VALUE;
        for(Map.Entry<String,?> e:store.all().entrySet()) {
            if(key.equals(e.getKey()) || !(e.getValue() instanceof String))continue;
            String value=(String)e.getValue();
            long stamp=validSince(value,now);
            if(stamp<0)continue;
            keep.put(e.getKey(),value);
            if(stamp<first) { first=stamp; oldest=e.getKey(); }
        }
        if(keep.size()>=LIMIT)keep.remove(oldest);
        keep.put(key,now+":"+match[0]+":"+match[1]);
        store.replace(keep);
    }
}
