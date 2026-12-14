package open.in.stremio;
import java.util.*;
final class Match {
    static String key(String name) {
        return name.trim().toLowerCase(Locale.ROOT).replace('’','\'').replaceAll("\\s+"," ");
    }
    static boolean shouldLookUp(boolean direct,String year) {
        return direct && year!=null && year.matches("(19|20)[0-9]{2}");
    }
    static String[] unique(List<String[]> hits,String title,String year) {
        if(!shouldLookUp(true,year)) return null;
        String query=key(title);
        String[] result=null;
        for(String[] h:hits) {
            if(!query.equals(key(h[2]))) continue;
            if(!h[3].matches("[0-9]{4}.*")) return null;
            if(!h[3].startsWith(year)) continue;
            if(result!=null && (!result[1].equals(h[1]) || !result[0].equals(h[0]))) return null;
            result=h;
        }
        return result;
    }
}
