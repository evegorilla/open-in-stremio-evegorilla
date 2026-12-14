package open.in.stremio;
import static open.in.stremio.OkPress.Action.*;

final class OkPressCheck {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args) {
        OkPress press=new OkPress();
        check(press.up(23,40)==NONE && press.progress(40)<0,"unpaired up");
        press.down(23,100,500);
        check(press.progress(180)==0 && press.up(23,190)==OPEN,"tap");
        check(press.up(23,900)==NONE,"extra up");
        press.down(23,1000,500);
        press.down(23,1300,500);
        check(press.progress(1300)>0 && press.progress(1300)<1,"ring");
        check(press.up(66,1400)==NONE && press.progress(1500)==1,"different key or repeat");
        check(press.up(23,1500)==SEARCH && press.up(23,1501)==NONE,"threshold and duplicate");
        press.down(66,2000,1000);
        check(press.up(66,2999)==OPEN,"TV timeout");
        press.down(66,3100,1000);
        check(press.progress(5200)==1 && press.up(66,5200)==SEARCH,"extended press");
        press.down(23,5300,500);
        press.cancel();
        check(press.up(23,6100)==NONE && press.progress(6100)<0,"canceled hold");
        System.out.println("OK tap, hold, repeat, progress, custom timing and cancellation passed");
    }
}
