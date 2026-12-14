package open.in.stremio;
import javax.xml.parsers.*;
import org.w3c.dom.*;
import java.io.File;
import java.util.regex.*;

public class RowTest {
    static void check(boolean ok,String note) {
        if(!ok) throw new AssertionError(note);
    }
    static void checkArtwork(ActionRow.Position p) {
        PillLogo logo=new PillLogo();
        int d=p.size,w=p.windowWidth,h=p.windowHeight;
        int previous=0;
        for(int i=0;i<=20;i++) {
            float progress=i/20f;
            logo.layout(d,w,h,progress);
            if(i==0 || w==d) {
                check(logo.alpha==0 && logo.iconSize==.55f*d,"compact symbol");
                check(Math.abs(2*logo.iconLeft+logo.iconSize-d)<.001f,"compact alignment");
                continue;
            }
            check(logo.alpha>=previous,"wordmark flicker");
            previous=logo.alpha;
            if(logo.alpha>0) {
                check(logo.wordLeft>logo.iconLeft+logo.iconSize,"logo overlap");
                float right=logo.wordLeft+logo.wordWidth;
                check(right<d+(w-d)*progress,"wordmark clipped during opening");
                check(Math.abs(logo.wordWidth/logo.wordHeight-423f/55)<.001f,"lettering distorted");
                if(i==20) check(Math.abs(w-right-logo.iconLeft)<.001f,"logo off center");
            }
        }
        if(w>d) check(logo.alpha==255 && logo.iconSize<h,"expanded logo");
        logo.layout(d,w,h,0);
        check(logo.alpha==0,"wordmark visible after focus loss");
    }
    static void replay(String path,String name,String year,int y)throws Exception {
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
        NodeList ns=f.newDocumentBuilder().parse(new File(path)).getElementsByTagName("node");
        Detector detector=new Detector();
        ActionRow row=new ActionRow();
        for(int i=0;i<ns.getLength();i++){
            Element e=(Element)ns.item(i);
            Matcher m=Pattern.compile("-?[0-9]+").matcher(e.getAttribute("bounds"));
            int[] b=new int[4];
            for(int j=0;j<4;j++) { check(m.find(),"bounds"); b[j]=Integer.parseInt(m.group()); }
            String s=e.getAttribute("text");
            String cls=e.getAttribute("class");
            if(s.isEmpty()) s=e.getAttribute("content-desc");
            if(!s.isEmpty())detector.add(e.getAttribute("resource-id"),cls,s,b[1],b[3]);
            if(Boolean.parseBoolean(e.getAttribute("clickable")) ||
              (Boolean.parseBoolean(e.getAttribute("focusable")) && cls.endsWith("Button")))
                row.add(cls,s,b[0],b[1],b[2],b[3],Boolean.parseBoolean(e.getAttribute("focused")));
        }
        check(name.equals(detector.result()) && year.equals(detector.year),detector.result());
        ActionRow.Position p=row.locate(1920,1080);
        check(p!=null && p.x==12 && p.y==y && p.size==80 && p.firstFocused,"margin");
        check(p.anchorX-p.x-p.size==24,"gap");
        check(p.atFirst(116,y,332,y+80) && !p.atFirst(348,y,642,y+80),"anchor");
        int edge=name.equals("Interstellar") ? 332 : 324;
        check(p.windowWidth==edge+5-p.x && p.windowTop==y-3 && p.windowHeight==86,"full coverage");
        checkArtwork(p);
        System.out.println(name+" "+year+" at "+p.x+","+p.windowTop+" expanded "+p.windowWidth+"x"+p.windowHeight);
        Navigation n=new Navigation();
        n.observe(name,null,0,true);
        n.observe(name,p,10,true);
        check(n.mode()==Navigation.Mode.LAUNCHER && n.waiting(),"settling");
        n.observe(name,p,200,true);
        check(n.mode()==Navigation.Mode.ICON && !n.canReturn(p),"initial");
        n.handOff(); n.observe(name,p,200,true);
        check(n.mode()==Navigation.Mode.LAUNCHER && n.canReturn(p),"right");
        ActionRow next=sample(116,y,false);
        n.backToIcon(next.locate(1920,1080));
        check(n.mode()==Navigation.Mode.LAUNCHER,"Left must pass through from second button");
        n.backToIcon(p);
        check(n.mode()==Navigation.Mode.ICON,"left");
        n.handOff(); n.observe(name,p,200,true);
        check(n.mode()==Navigation.Mode.LAUNCHER,"do not immediately reselect");
        n.exit(); n.observe(name,p,0,true); n.observe(name,p,200,true);
        check(n.mode()==Navigation.Mode.ICON,"reopen");
        n.exit();
        check(!n.visible(p) && !n.canReturn(p),"home");
    }
    static void focusCases() {
        ActionRow.Position first=sample(116,616,true).locate(1920,1080);
        ActionRow watch=row();
        watch.add("android.widget.ToggleButton","Watchlist",770,616,850,696,true);
        watch.add("android.widget.ToggleButton","",770,616,850,696,false);
        ActionRow.Position mark=watch.locate(1920,1080);
        check(mark!=null && mark.x==12 && mark.y==616 && mark.windowWidth==80 && mark.otherFocused,"visible Watchlist circle");
        ActionRow help=new ActionRow();
        help.add("android.widget.Button","",116,616,332,696,false);
        help.add("android.widget.ToggleButton","",770,616,850,696,true);
        ActionRow.Position noLabel=help.locate(1920,1080,mark);
        check(noLabel!=null && noLabel.otherFocused && noLabel.windowWidth==80,"temporarily missing watch label");
        check(help.locate(1920,1080,null)==null,"never guess row on new page");
        ActionRow.Position noFocus=row().locate(1920,1080);
        ActionRow below=row();
        below.focused(116,760,652,976);
        ActionRow.Position card=below.locate(1920,1080);
        check(card.otherFocused,"detect below row");
        for(int x:new int[]{770,874,978,1082,1186}) {
            ActionRow other=row();
            other.add("android.widget.ToggleButton","",x,616,x+80,696,false);
            other.focused(x+15,631,x+65,681);
            ActionRow.Position right=other.locate(1920,1080);
            Navigation nav=new Navigation();
            nav.observe("movie",first,0,true);
            nav.observe("movie",first,170,true);
            check(nav.mode()==Navigation.Mode.ICON,"initial expansion");
            nav.handOff();
            nav.observe("movie",mark,300,true);
            nav.observe("movie",noLabel,400,true);
            nav.observe("movie",right,500,true);
            nav.backToIcon(right);
            check(!nav.canReturn(right) && nav.mode()==Navigation.Mode.LAUNCHER,"Left from another control");
            nav.observe("movie",card,600,true);
            nav.observe("",null,800,true);
            nav.observe("",null,5000,true);
            nav.observe("movie",noFocus,5200,true);
            nav.observe("movie",right,5500,true);
            check(nav.mode()==Navigation.Mode.LAUNCHER,"Down Up on "+x);
            nav.observe("movie",first,5800,true);
            nav.observe("movie",first,6200,true);
            check(nav.mode()==Navigation.Mode.LAUNCHER && nav.canReturn(first),"returning to first does not select");
            nav.backToIcon(first);
            check(nav.mode()==Navigation.Mode.ICON,"Left from first");
            nav.observe("movie",right,6400,true);
            check(nav.mode()==Navigation.Mode.LAUNCHER,"immediate yield to restored native focus");
            nav.observe("new title",first,6500,true);
            nav.observe("new title",first,6700,true);
            check(nav.mode()==Navigation.Mode.ICON,"new title");
        }
        Navigation late=new Navigation();
        late.observe("slow",noFocus,0,true);
        late.observe("slow",noFocus,1200,true);
        late.observe("slow",first,1500,true);
        late.observe("slow",first,1700,true);
        check(late.mode()==Navigation.Mode.LAUNCHER,"late focus does not auto-expand");
        late.observe("other",first,1800,true);
        late.observe("other",mark,1850,true);
        late.observe("other",first,1950,true);
        late.observe("other",first,2200,true);
        check(late.mode()==Navigation.Mode.LAUNCHER,"movement during settling cancels expansion");
        late.exit();
        late.observe("other",first,2800,false);
        late.observe("other",first,3100,false);
        check(late.visible(first) && late.canReturn(first) && !late.waiting(),"auto-select disabled");
        late.backToIcon(first);
        check(late.mode()==Navigation.Mode.ICON,"manual selection still works");
        System.out.println("Native navigation, Watchlist and Down/Up checks passed");
    }
    static ActionRow row() {
        ActionRow r=new ActionRow();
        r.add("android.widget.Button","Apple TV, Watch now",116,616,332,696,false);
        r.add("android.widget.Button","",356,616,642,696,false);
        return r;
    }
    static ActionRow sample(int left,int y,boolean first) {
        ActionRow r=new ActionRow();
        r.add("android.widget.Button","Provider, Watch now",left,y,left+216,y+80,first);
        r.add("android.widget.Button","",left+240,y,left+526,y+80,!first);
        return r;
    }
    public static void main(String[] args)throws Exception {
        focusCases();
        if(args.length==2) {
            replay(args[0],"Interstellar","2014",616);
            replay(args[1],"Baahubali: The Beginning","2015",630);
        }
        check(sample(42,600,true).locate(1920,1080)==null,"not enough space");
        check(sample(100,600,true).locate(1920,1080).size==64,"shrunken");
        check(sample(116,-30,true).locate(1920,1080)==null,"off screen");
        ActionRow r=sample(116,600,true);
        r.add("android.widget.ImageView","",6,610,85,672,false);
        check(r.locate(1920,1080)==null,"occupied margin");
        check(new ActionRow().locate(1920,1080)==null,"empty");
        ActionRow scaled=new ActionRow();
        scaled.add("android.widget.Button","Hulu, Watch now",232,1260,648,1420,true);
        ActionRow.Position p=scaled.locate(3840,2160);
        check(p.size==160 && p.x==24 && p.y==1260,"scaled");
        check(p.windowWidth==634 && p.windowHeight==172,"scaled pill");
        checkArtwork(p);
        ActionRow buy=new ActionRow();
        buy.add("android.widget.Button","Buy $19.99",113,629,360,711,true);
        buy.add("android.widget.Button","Trailer",381,630,461,710,false);
        p=buy.locate(1920,1080);
        check(p.x+p.windowWidth==365 && p.windowTop==626 && p.windowHeight==88,"purchase");
        checkArtwork(p);
        System.out.println("Purchase simulation at "+p.x+","+p.windowTop+" expanded "+p.windowWidth+"x"+p.windowHeight);
        ActionRow narrow=new ActionRow();
        narrow.add("android.widget.Button","Watch now",116,600,196,680,true);
        p=narrow.locate(1920,1080);
        check(p.size==p.windowWidth,"circle fallback on square button");
        ActionRow overlap=sample(116,600,true);
        overlap.add("android.widget.Button","Extra",290,600,378,680,false);
        p=overlap.locate(1920,1080);
        check(p.size==p.windowWidth,"avoid overlaps");
        for(int width=120;width<=660;width+=3) {
            for(int gap=0;gap<=40;gap++) {
                ActionRow changing=new ActionRow();
                changing.add("android.widget.Button","Provider, Watch now",116,600,116+width,680,true);
                changing.add("android.widget.Button","Trailer",116+width+gap,600,196+width+gap,680,false);
                p=changing.locate(1920,1080);
                checkArtwork(p);
                check(p.x+p.windowWidth<116+width+gap,"next button covered");
                if(gap>=6) check(p.x+p.windowWidth>=116+width+3,"incomplete coverage");
                else check(p.windowWidth==p.size,"too close, fallback");
            }
        }
        System.out.println("All row checks passed");
    }
}
