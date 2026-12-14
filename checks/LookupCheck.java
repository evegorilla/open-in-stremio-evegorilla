package open.in.stremio;

import java.util.*;
import java.util.function.Consumer;

final class LookupCheck implements Lookup.Backend,TitleCache.Store {
    static void check(boolean ok,String reason){ if(!ok)throw new AssertionError(reason); }
    final Map<String,String> disk=new HashMap<>();
    final Map<Integer,Runnable> times=new HashMap<>();
    final Map<String,Consumer<List<String[]>>> work=new HashMap<>();
    final List<String> launches=new ArrayList<>();
    int calls;
    final Lookup lookup=new Lookup(this,new TitleCache(this));
    final Consumer<String[]> launch=m->launches.add(m==null?"search":m[0]+"/"+m[1]);
    public String get(String key){return disk.get(key);}
    public Map<String,?> all(){return disk;}
    public void replace(Map<String,String> saved){disk.clear();disk.putAll(saved);}
    public Runnable delay(int ms,Runnable action){
        check(times.put(ms,action)==null,"duplicate timer");
        return ()->times.remove(ms,action);
    }
    void tick(int ms){times.remove(ms).run();}
    public Runnable fetch(String type,String title,Consumer<List<String[]>> callback){
        calls++;
        check(work.put(type,callback)==null,"duplicate request");
        return ()->work.remove(type,callback);
    }
    void reply(String type,String[]... data){
        work.remove(type).accept(Arrays.asList(data));
    }
    void page(){lookup.observe("Interstellar","2014",true,true,true);}
    static final String[] film={"movie","tt0816692","Interstellar","2014"};
    static final String[] show={"series","tt0903747","Breaking Bad","2008–2013"};

    void warm(){
        page();
        Runnable late=times.get(Lookup.SETTLE_MS);
        lookup.reset();
        late.run();
        check(calls==0,"transient page sent");
        page();page();tick(Lookup.SETTLE_MS);page();
        reply("movie",film);
        check(disk.isEmpty(),"partial movie");
        reply("series");
        check(launches.isEmpty() && calls==2 && disk.size()==1,"prefetch launched");
        lookup.open(launch);
        check(launches.equals(Arrays.asList("movie/tt0816692")) && calls==2,"warm launch");
        check(!disk.toString().toLowerCase(Locale.ROOT).contains("interstellar"),"raw title persisted");
        Lookup restart=new Lookup(this,new TitleCache(this));
        restart.observe(" INTERSTELLAR ","2014",true,false,true);
        restart.open(launch);
        check(calls==2 && launches.size()==2 && times.isEmpty(),"cache miss after restart");
        restart.observe("Interstellar","2015",true,true,true);
        restart.open(launch);
        check(calls==4 && restart.opening(),"wrong year reused");
        restart.reset();
        restart.observe("Interstellar","2014",true,true,false);
        restart.open(launch);
        check(calls==6,"ignored disabled cache");
        restart.reset();
        restart.observe("Interstellar","2014",false,true,true);
        restart.open(launch);
        restart.observe("Interstellar","",true,true,true);
        restart.open(launch);
        check(launches.subList(2,4).equals(Arrays.asList("search","search")) && calls==6,"search only");
    }
    void pending(){
        page();tick(Lookup.SETTLE_MS);
        lookup.open(launch);lookup.open(launch);
        check(calls==2 && lookup.opening(),"OK duplicated lookup");
        Consumer<List<String[]>> stale=work.get("series");
        Runnable oldDeadline=times.get(Lookup.TIMEOUT_MS);
        lookup.observe("Breaking Bad","2008",true,true,true);
        lookup.open(launch); // OK before debounce
        oldDeadline.run();stale.accept(Collections.emptyList());
        reply("series",show);
        check(launches.isEmpty() && calls==4 && disk.isEmpty(),"late callback acted on new title");
        reply("movie");
        check(launches.equals(Arrays.asList("series/tt0903747")) && times.isEmpty(),"series routing");
        page();lookup.open(launch);lookup.cancelOpen();
        reply("movie",film);reply("series");
        check(launches.size()==1,"opened after Right");
        lookup.reset();lookup.observe("Another","2015",true,false,true);
        check(times.isEmpty() && work.isEmpty(),"prefetch disabled");
        lookup.open(launch);
        Consumer<List<String[]>> abandoned=work.get("movie");
        lookup.reset();abandoned.accept(Collections.emptyList());
        check(launches.size()==1 && times.isEmpty() && work.isEmpty(),"opened after Home");
    }
    void misses(){
        page();tick(Lookup.SETTLE_MS);
        reply("series",new String[]{"series","tt123","Interstellar","2014–"});
        reply("movie",film);
        check(launches.isEmpty(),"auto search after ambiguity");
        lookup.open(launch);
        check(calls==2,"unnecessary repeat on miss");
        lookup.reset();page();lookup.open(launch);
        reply("movie",film);work.get("series").accept(null);
        lookup.reset();page();lookup.open(launch);
        Consumer<List<String[]>> late=work.get("movie");
        tick(Lookup.TIMEOUT_MS);late.accept(Collections.singletonList(film));
        check(disk.isEmpty() && work.isEmpty() && times.isEmpty(),"cached a failure");
        check(launches.equals(Arrays.asList("search","search","search")),"ambiguous, partial or timeout");
    }
    void expiry(){
        TitleCache cache=new TitleCache(this);
        cache.put("k",film,100);
        check(cache.get("k",99)==null && cache.get("k",100+TitleCache.TTL)==null,"expiry or clock change");
        disk.put("invalid","100:movie:../../bad");
        check(cache.get("invalid",101)==null,"invalid ID reused");
        for(int i=0;i<TitleCache.LIMIT;i++)cache.put("k"+i,show,200+i);
        check(disk.size()==TitleCache.LIMIT && !disk.containsKey("k") && !disk.containsKey("invalid"),"eviction");
    }
    public static void main(String[] args) {
        new LookupCheck().warm();
        new LookupCheck().pending();
        new LookupCheck().misses();
        new LookupCheck().expiry();
        System.out.println("Background lookups, cache, cancellation, timeouts and fallback passed");
    }
}
