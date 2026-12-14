package open.in.stremio;

import java.util.Locale;
import java.util.regex.Pattern;

final class Detector {
    private static final Pattern SPACES=Pattern.compile("\\s+");
    private static final Pattern YEAR=Pattern.compile("^(19|20)[0-9]{2}");
    private static final Pattern ACTION=Pattern.compile(
        "ways to watch|more ways|how to watch|watch now|watch episode|start watching|play episode|subscribe to watch|watch on |watch with |watchlist|watch list|rent or buy|where to watch|^buy |^rent ");
    private static final Pattern META=Pattern.compile(
        " on imdb|rotten tomatoes|content rating:|[0-9]+ seasons?|season [0-9]+");
    private static final Pattern TITLE=Pattern.compile(".*/(.*_)?title(_text|_view)?");
    private String heading="", named="";
    private boolean action, meta, home;
    private int height;
    String year="";

    void add(String id, String cls, String value, int top, int bottom) {
        if(home || value.isEmpty())return;
        String s=value.trim();
        if(s.equalsIgnoreCase("For you") || s.equalsIgnoreCase("Your apps")) { home=true; return; }
        // Below the first action only home markers can change this result.
        if((action && meta) || s.isEmpty())return;
        s=SPACES.matcher(s).replaceAll(" ");
        String lower=s.toLowerCase(Locale.ROOT);
        boolean date=YEAR.matcher(s).find();
        if(!action && date && height>0 && year.isEmpty())year=s.substring(0,4);
        action=action || ACTION.matcher(lower).find();
        meta=meta || date || META.matcher(lower).find();
        if(!meta && !action && s.length()<=140) {
            if(named.isEmpty() && TITLE.matcher(id).matches()) named=s;
            if((cls.endsWith("TextView") || cls.endsWith("ImageView") || cls.endsWith("FrameLayout")) && top>=0 && bottom-top>height) {
                heading=s;
                height=bottom-top;
            }
        }
    }
    boolean isHome(){return home;}
    String result() {
        if(home || !action) return "";
        if(!named.isEmpty()) return named;
        return meta ? heading : "";
    }
}
