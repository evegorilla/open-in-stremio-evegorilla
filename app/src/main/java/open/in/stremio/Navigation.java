package open.in.stremio;

/** A title can lose its heading and change window IDs while it scrolls. */
final class Navigation {
    enum Mode { ICON, LAUNCHER }
    private String page="";
    private Mode mode=Mode.LAUNCHER;
    private boolean pending;
    private long seenAt, firstSince;
    private static final long SETTLE_MS=140, ENTRY_MS=1000;
    Mode mode(){ return mode; }
    boolean waiting(){return pending;}
    boolean visiting(){return !page.isEmpty();}

    void exit() {
        page="";
        handOff();
    }
    void handOff() {
        pending=false;
        mode=Mode.LAUNCHER;
    }
    boolean visible(ActionRow.Position p) {
        // A focused overlay can temporarily leave the native window with no focus.
        return visiting() && p!=null && (p.rowFocused || (mode==Mode.ICON && !p.otherFocused));
    }
    void observe(String current, ActionRow.Position p,long now,boolean autoSelect) {
        if(current.isEmpty() || p==null) { handOff(); return; }
        if(!page.equals(current)) {
            page=current;
            mode=Mode.LAUNCHER;
            pending=autoSelect;
            seenAt=now;
            firstSince=-1;
        }
        if(p.otherFocused || !autoSelect && pending) { handOff(); return; }
        if(!pending) return;
        if(now-seenAt>ENTRY_MS) { handOff(); return; }
        if(!p.firstFocused) { firstSince=-1; return; }
        if(firstSince<0) firstSince=now;
        if(now-firstSince>=SETTLE_MS) {
            pending=false;
            mode=Mode.ICON;
        }
    }
    boolean canReturn(ActionRow.Position p) {
        return visiting() && mode==Mode.LAUNCHER && p!=null && p.firstFocused && !p.otherFocused;
    }
    void backToIcon(ActionRow.Position position) {
        if(canReturn(position)) {
            pending=false;
            mode=Mode.ICON;
        }
    }
}
