package open.in.stremio;

/** Reader and Main run in the same process on the main thread. Never persist a live connection. */
final class ServiceHealth {
    enum State { RUNNING, DISCONNECTED, OFF, UNKNOWN }
    private Object owner;
    private Runnable observer;

    void connected(Object service) {
        owner=service;
        if(observer!=null)observer.run();
    }
    void disconnected(Object service) {
        if(owner!=service)return;
        owner=null;
        if(observer!=null)observer.run();
    }
    void watch(Runnable callback){ observer=callback; }
    void unwatch(Runnable callback){ if(observer==callback)observer=null; }

    State state(String configured,String pkg,String service,boolean readable) {
        if(owner!=null)return State.RUNNING;
        if(!readable)return State.UNKNOWN;
        if(configured!=null) {
            String full=pkg+"/"+service;
            String shortName=pkg+"/"+service.substring(pkg.length());
            for(String entry:configured.split(":"))
                if(entry.equals(full) || entry.equals(shortName))return State.DISCONNECTED;
        }
        return State.OFF;
    }
}
