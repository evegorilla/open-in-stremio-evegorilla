package open.in.stremio;

/** One gesture per physical press. Key event times and the drawing clock both use uptime. */
final class OkPress {
    enum Action { NONE, OPEN, SEARCH }
    private int key=-1;
    private long start;
    private int duration;

    void down(int code,long time,int timeout) {
        if(key!=-1)return;
        key=code;
        start=time;
        duration=Math.max(1,timeout);
    }
    void cancel(){key=-1;}
    boolean held(long time){return key!=-1 && time-start>=duration;}
    Action up(int code,long time) {
        if(key!=code || key==-1)return Action.NONE;
        boolean search=held(time);
        cancel();
        if(time<start)return Action.NONE;
        return search?Action.SEARCH:Action.OPEN;
    }
    float progress(long now) {
        if(key==-1)return -1;
        // Keep a quick tap free of animation.
        int delay=Math.min(140,duration/3);
        return Math.min(1f,Math.max(0f,(float)(now-start-delay)/(duration-delay)));
    }
}
