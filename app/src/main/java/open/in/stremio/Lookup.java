package open.in.stremio;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Only the current visible title can own a lookup. All state changes run on the UI thread. */
final class Lookup {
    interface Backend {
        // Both operations return cancellation handles. Callbacks are always posted asynchronously.
        Runnable delay(int ms,Runnable action);
        Runnable fetch(String type,String title,Consumer<List<String[]>> reply);
    }
    static final int SETTLE_MS=300, TIMEOUT_MS=4500;
    private final Backend backend;
    private final TitleCache cache;
    private Request current;

    Lookup(Backend backend,TitleCache cache) {
        this.backend=backend;
        this.cache=cache;
    }

    void observe(String title,String year,boolean direct,boolean prefetch,boolean remember) {
        if(title.isEmpty() || !Match.shouldLookUp(direct,year)) { reset(); return; }
        if(current!=null && current.title.equals(title) && current.year.equals(year)
                && current.prefetch==prefetch && current.remember==remember) return;
        reset();
        current=new Request(title,year,prefetch,remember);
    }

    void open(Consumer<String[]> launch) {
        if(current==null) { launch.accept(null); return; }
        if(current.ready) { launch.accept(current.match); return; }
        if(current.launch!=null)return;
        current.launch=launch;
        current.start();
    }
    boolean opening(){ return current!=null && current.launch!=null; }
    void cancelOpen(){ if(current!=null)current.launch=null; }
    void reset() {
        if(current!=null)current.stop();
        current=null;
    }

    private final class Request {
        final String title,year,key;
        final boolean prefetch,remember;
        final List<String[]> hits=new ArrayList<>();
        boolean ready,running;
        int replies;
        String[] match;
        Consumer<String[]> launch;
        Runnable scheduled,timeout,movie,series;

        Request(String title,String year,boolean prefetch,boolean remember) {
            this.title=title;
            this.year=year;
            this.prefetch=prefetch;
            this.remember=remember;
            key=remember?TitleCache.key(title,year):null;
            if(remember)match=cache.get(key,System.currentTimeMillis());
            ready=match!=null;
            if(!ready && prefetch)scheduled=backend.delay(SETTLE_MS,this::start);
        }

        void start() {
            if(current!=this || ready || running)return;
            if(scheduled!=null) { scheduled.run(); scheduled=null; }
            running=true;
            timeout=backend.delay(TIMEOUT_MS,()->finish(null));
            movie=backend.fetch("movie",title,this::receive);
            series=backend.fetch("series",title,this::receive);
        }
        void receive(List<String[]> result) {
            if(current!=this || !running)return;
            if(result==null) { finish(null); return; }
            hits.addAll(result);
            if(++replies==2)finish(Match.unique(hits,title,year));
        }
        void finish(String[] result) {
            if(current!=this || !running)return;
            stop();
            // A miss is reusable on this page only. Never persist a partial or ambiguous result.
            ready=true;
            match=result;
            if(remember && match!=null)cache.put(key,match,System.currentTimeMillis());
            Consumer<String[]> callback=launch;
            launch=null;
            if(callback!=null)callback.accept(match);
        }
        void stop() {
            running=false;
            if(scheduled!=null)scheduled.run();
            if(timeout!=null)timeout.run();
            if(movie!=null)movie.run();
            if(series!=null)series.run();
            scheduled=timeout=movie=series=null;
            hits.clear();
        }
    }
}
