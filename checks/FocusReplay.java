package open.in.stremio;

import java.io.File;
import java.util.regex.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

public class FocusReplay {
    static void check(boolean ok,String message) {
        if(!ok) throw new AssertionError(message);
    }
    static ActionRow.Position replay(String path,String focused, boolean focusFirst)throws Exception{
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
        NodeList nodes=f.newDocumentBuilder().parse(new File(path)).getElementsByTagName("node");
        Detector detector=new Detector();
        ActionRow row=new ActionRow();
        for(int i=0;i<nodes.getLength();i++){
            Element e=(Element)nodes.item(i);
            Matcher m=Pattern.compile("-?[0-9]+").matcher(e.getAttribute("bounds"));
            int[] b=new int[4];
            for(int j=0;j<4;j++){check(m.find(),"bounds");b[j]=Integer.parseInt(m.group());}
            String s=e.getAttribute("text");
            if(s.isEmpty()) s=e.getAttribute("content-desc");
            String cls=e.getAttribute("class");
            if(!s.isEmpty()) detector.add(e.getAttribute("resource-id"),cls,s,b[1],b[3]);
            boolean focus=e.getAttribute("focused").equals("true");
            if(focus) check(s.equals(focused),"wrong capture "+s);
            if(focusFirst) {
                if(focus) b[3]=b[1]+80;
                focus=cls.endsWith("Button") && b[0]==116 && b[1]==616;
            }
            if(e.getAttribute("clickable").equals("true") ||
              (e.getAttribute("focusable").equals("true") && cls.endsWith("Button"))) {
                row.add(cls,s,b[0],b[1],b[2],b[3],focus);
            }
        }
        check(detector.result().equals("Spider-Man: Brand New Day") && detector.year.equals("2026"), "heading");
        return row.locate(1920,1080);
    }
    public static void main(String[] args)throws Exception{
        ActionRow.Position watch=replay(args[0],"Watchlist",false);
        ActionRow.Position like=replay(args[1],"More like this",false);
        ActionRow.Position first=replay(args[0],"Watchlist",true);
        check(first!=null && first.firstFocused && !first.otherFocused,"Rent has input focus");
        check(first.windowWidth==350,"Rent button coverage");
        for(ActionRow.Position p:new ActionRow.Position[]{watch,like}) {
            check(p!=null && p.rowFocused,"icon missing");
            check(p.anchorX==116 && p.x==12 && p.y==616 && p.windowWidth==80,"wrong compact window");
            check(!p.firstFocused && p.otherFocused,"missed captioned button focus");
            Navigation nav=new Navigation();
            String title="Spider-Man: Brand New Day";
            nav.observe(title,first,0,true);
            nav.observe(title,first,170,true);
            check(nav.mode()==Navigation.Mode.ICON,"default focus");
            nav.handOff();
            nav.observe(title,p,400,true);
            nav.observe("",null,550,true);     // scroll away from the heading
            nav.observe(title,p,2000,true);   // restore the focused toggle on Up
            nav.observe(title,p,2400,true);
            nav.backToIcon(p);
            check(nav.mode()==Navigation.Mode.LAUNCHER && !nav.canReturn(p),"Down Up must not expand");
            nav.observe(title,first,2600,true);
            nav.observe(title,first,3100,true);
            check(nav.mode()==Navigation.Mode.LAUNCHER,"wait for Left");
            nav.backToIcon(first);
            check(nav.mode()==Navigation.Mode.ICON,"Left at first provider");
            nav.exit();
            nav.observe(title,p,3400,true);   // open a page with saved focus on another action
            nav.observe(title,p,3700,true);
            check(nav.mode()==Navigation.Mode.LAUNCHER,"restored native control must win");
            System.out.println("Compact icon at "+p.x+","+p.y+" width="+p.windowWidth+" otherFocused="+p.otherFocused);
        }
        System.out.println("Both Spider-Man captures and focus transitions passed");
    }
}
