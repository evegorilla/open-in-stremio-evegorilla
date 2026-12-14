package open.in.stremio;

/** Coalesce tree reads. A burst of scroll events postpones the read until motion stops. */
final class RefreshGate {
    private long next=Long.MAX_VALUE, quietUntil;
    long schedule(long now, int delay) {
        long target=Math.max(quietUntil,Math.min(next,now+delay));
        if(target==next)return -1;
        return next=target;
    }
    long scroll(long now) {
        quietUntil=now+80;
        return schedule(now,0);
    }
    void fired(){ next=Long.MAX_VALUE; }
    void reset(){ fired(); quietUntil=0; }
}
