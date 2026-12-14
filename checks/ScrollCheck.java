package open.in.stremio;

import java.util.Arrays;

final class ScrollCheck {
    static void check(boolean v,String why){ if(!v)throw new AssertionError(why); }
    static ActionRow.Position scene(int y,int focus,boolean offers) {
        ActionRow row=new ActionRow();
        row.add(offers?"Button":"ToggleButton",offers?"Apple TV, Watch now":"Watchlist",
            116,y,offers?332:196,y+(!offers && focus==0?128:80),focus==0);
        int next=offers?356:220;
        row.add("ToggleButton","More like this",next,y,next+80,y+(focus==1?128:80),focus==1);
        row.add("ViewGroup","Cast",116,y+144,652,y+360,focus==2);
        row.add("ViewGroup","Reviews",692,y+144,1228,y+360,focus==3);
        if(focus==4)row.focused(116,y-248,944,y-130);
        return row.locate(1920,1080);
    }
    public static void main(String[] args) {
        for(boolean offers:new boolean[]{true,false}) {
            for(int start=0;start<=1;start++) {
                Navigation nav=new Navigation();
                ActionRow.Position initial=scene(630,start,offers);
                nav.observe("Test",initial,0,true);
                nav.observe("Test",initial,180,true);
                check(nav.visible(initial),"icon on button row");
                check((nav.mode()==Navigation.Mode.ICON)==(start==0),"auto selection at first only");
                check(initial.nearRow(630,758) && !initial.nearRow(774,990),"fast focus test");
                for(int target:new int[]{2,3,4}){
                    for(int y=630;y>=30;y-=20) {
                        ActionRow.Position p=scene(y,target,offers);
                        nav.observe("Test",p,1000-y,true);
                        check(p!=null && !p.rowFocused && !nav.visible(p) && !nav.canReturn(p),"icon follows scroll");
                    }
                    ActionRow.Position transientPage=scene(630,-1,offers);
                    nav.observe("Test",transientPage,1100,true);
                    check(!nav.visible(transientPage),"no stale icon during refocus");
                    nav.observe("Test",initial,1200,true);
                    nav.observe("Test",initial,1500,true);
                    check(nav.visible(initial) && nav.mode()==Navigation.Mode.LAUNCHER,"restore compact");
                    nav.backToIcon(initial);
                    check((nav.mode()==Navigation.Mode.ICON)==(start==0),"manual Left");
                }
            }
        }
        RefreshGate gate=new RefreshGate();
        check(gate.schedule(0,64)==64,"content");
        check(gate.schedule(10,64)==-1,"coalesce content");
        check(gate.schedule(12,0)==12,"focus outranks content");
        gate.fired();
        check(gate.scroll(20)==100,"defer scans only after removal");
        for(int t=30;t<=400;t+=10) {
            check(gate.scroll(t)==t+80,"postpone until settled");
            check(gate.schedule(t,0)==-1,"no scan during scrolling");
        }
        gate.fired();
        check(gate.schedule(481,0)==481,"next focus immediate");
        gate.reset();
        check(gate.schedule(0,0)==0,"restart");
        check(!Match.shouldLookUp(false,"2014") && !Match.shouldLookUp(true,null)
            && !Match.shouldLookUp(true,"") && Match.shouldLookUp(true,"2014"),"lookup setting");
        String[] movie={"movie","tt0816692","Interstellar","2014"};
        String[] show={"series","tt0000001","Interstellar","2014–"};
        check(Match.unique(Arrays.asList(movie,show),"Interstellar","2014")==null,"ambiguous results");
        System.out.println("Scroll, focus return, event scheduling and lookup preference passed");
    }
}
