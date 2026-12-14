package open.in.stremio;

import java.io.File;
import java.util.regex.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

public class NoOffersReplay {
    static void check(boolean ok,String message) {
        if(!ok) throw new AssertionError(message);
    }

    // The first XML has More like this selected. The second has Watchlist selected.
    // Also check the focus variant where Android reports the inner toggle.
    static ActionRow.Position parse(NodeList nodes,boolean innerFocus) {
        ActionRow row=new ActionRow();
        Detector detector=new Detector();
        for(int i=0;i<nodes.getLength();i++) {
            Element e=(Element)nodes.item(i);
            Matcher m=Pattern.compile("-?[0-9]+").matcher(e.getAttribute("bounds"));
            int[] b=new int[4];
            for(int j=0;j<4;j++){check(m.find(),"bounds");b[j]=Integer.parseInt(m.group());}
            String label=e.getAttribute("text");
            if(label.isEmpty())label=e.getAttribute("content-desc");
            String cls=e.getAttribute("class");
            boolean focus=e.getAttribute("focused").equals("true");
            if(innerFocus && cls.endsWith("ToggleButton") && b[0]==116) focus=label.isEmpty();
            if(!label.isEmpty())detector.add(e.getAttribute("resource-id"),cls,label,b[1],b[3]);
            if(e.getAttribute("clickable").equals("true") ||
              (e.getAttribute("focusable").equals("true") && cls.endsWith("Button"))) {
                row.add(cls,label,b[0],b[1],b[2],b[3],focus);
            } else if(focus) row.focused(b[0],b[1],b[2],b[3]);
        }
        check(detector.result().equals("3 Idiots") && detector.year.equals("2009"), "title and year");
        return row.locate(1920,1080);
    }
    public static void main(String[] args)throws Exception{
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
        NodeList nodes=f.newDocumentBuilder().parse(new File(args[0])).getElementsByTagName("node");
        NodeList watched=f.newDocumentBuilder().parse(new File(args[1])).getElementsByTagName("node");
        ActionRow.Position like=parse(nodes,false);
        check(like!=null && like.rowFocused && like.otherFocused && !like.firstFocused,"exact capture focus");
        check(like.x==12 && like.y==630 && like.size==80 && like.windowWidth==80,"exact capture icon");
        System.out.println("Capture: More like this has focus, 3 Idiots (2009), icon 12,630 size 80");
        for(boolean inner:new boolean[]{false,true}) {
            ActionRow.Position watch=parse(watched,inner);
            check(watch!=null,"Watchlist with caption dropped the icon");
            check(watch.rowFocused && watch.firstFocused && !watch.otherFocused,"Watchlist focus");
            check(watch.x==like.x && watch.y==like.y && watch.size==80,"icon must not jump");
            check(watch.blend!=null && watch.viewTop(true)==620 && watch.viewTop(false)==630,"space above Watchlist");
            check(watch.blend.maskTop()<=627 && watch.viewTop(true)+watch.viewHeight(true)<774,"cover upper ring and avoid cast");
            check(watch.atFirst(116,630,196,758) && watch.atFirst(116,630,196,713),"outer and inner focus");
            check(!watch.atFirst(220,630,300,758),"other control does not qualify");
            Navigation nav=new Navigation();
            nav.observe("3 Idiots",watch,0,true);
            nav.observe("3 Idiots",watch,180,true);
            check(nav.mode()==Navigation.Mode.ICON,"default on fresh entry");
            nav.handOff();
            nav.observe("3 Idiots",watch,500,true);
            check(nav.canReturn(watch) && nav.mode()==Navigation.Mode.LAUNCHER,"Right from Stremio");
            nav.observe("3 Idiots",like,650,true);
            nav.handOff();
            nav.observe("3 Idiots",like,2500,true);
            nav.backToIcon(like);
            check(nav.mode()==Navigation.Mode.LAUNCHER,"Down/Up and Left on More like this");
            nav.observe("3 Idiots",watch,2700,true);
            nav.observe("3 Idiots",watch,2900,true);
            check(nav.mode()==Navigation.Mode.LAUNCHER,"arriving at Watchlist cannot expand");
            nav.backToIcon(watch);
            check(nav.mode()==Navigation.Mode.ICON,"explicit Left from Watchlist");
            nav.exit();
            nav.observe("3 Idiots",like,3100,true);
            nav.observe("3 Idiots",like,3400,true);
            check(nav.mode()==Navigation.Mode.LAUNCHER,"restore focus from capture");
        }
        System.out.println("Both 3 Idiots captures, focus transitions and inner toggle replay passed");
    }
}
