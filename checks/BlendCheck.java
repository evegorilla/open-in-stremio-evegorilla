package open.in.stremio;

import java.util.Arrays;
final class BlendCheck {
    static void check(boolean v,String why) {
        if(!v) throw new AssertionError(why);
    }
    public static void main(String[] args) {
        for(int scale:new int[]{1,2}){
            ActionRow row=new ActionRow();
            row.add("ToggleButton","Watchlist",116*scale,630*scale,196*scale,758*scale,true);
            row.add("ToggleButton","More like this",220*scale,630*scale,300*scale,710*scale,false);
            ActionRow.Position p=row.locate(1920*scale,1080*scale);
            CaptionBlend a=p.blend;
            check(a!=null && p.viewLeft(true)==0,"caption margin");
            check(a.labelSize()==26*scale && a.labelCenter()==110*scale,"caption size and center");
            check(a.top>713*scale && a.bottom()<774*scale,"avoid controls");
            check(a.topSample()+a.strip<730*scale && a.bottomSample()>750*scale,"clean sample bands");
            check(a.right()<=p.viewLeft(true)+p.viewWidth(true) && a.bottom()==p.viewTop(true)+p.viewHeight(true),"bounds");
            check(p.viewTop(true)==620*scale && p.windowTop==630*scale,"include ring without moving icon");
            check(a.maskTop()==p.viewTop(true) && a.buttonLeft()==106*scale && a.buttonSize()==100*scale,"full ring in view");
            check(a.buttonLeft()+a.buttonSize()<220*scale && a.buttonLeft()>p.x+p.size,"avoid adjacent icons");
            check(p.viewTop(false)==630*scale && p.viewLeft(false)==12*scale && p.viewWidth(false)==80*scale && p.viewHeight(false)==80*scale,"release focus");
            int[] samples=new int[a.width*a.strip*2];
            Arrays.fill(samples,0,samples.length/2,0xff101012);
            Arrays.fill(samples,samples.length/2,samples.length,0xff30201a);
            int[] pixels=a.pixels(samples);
            for(int y=729*scale;y<=751*scale;y++)
                for(int x=103*scale;x<=211*scale;x++)
                    check((pixels[(y-a.top)*a.width+x-a.left]>>>24)==255,"opaque over text");
            int mid=a.height/2*a.width;
            check((pixels[mid]>>>24)==0 && (pixels[mid+a.width-1]>>>24)==0,"horizontal edge");
            check((pixels[a.width/2]>>>24)==0 && (pixels[pixels.length-a.width/2]>>>24)==0,"vertical edge");
            check((pixels[mid+6*scale]>>>24)>0 && (pixels[mid+6*scale]>>>24)<255,"soft falloff");
            int color=pixels[mid+a.width/2];
            check(((color>>16)&255)>16 && ((color>>16)&255)<48,"vertical interpolation");
            check(a.pixels(null)[mid+a.width/2]==CaptionBlend.DARK,"fallback color");
            int side=a.buttonSize();
            int[] mask=a.buttonPixels(pixels),fallback=a.buttonPixels(a.pixels(null));
            for(int y=0;y<side;y++) for(int x=0;x<side;x++) {
                int i=y*side+x;
                double radius=Math.hypot(x+.5-side*.5,y+.5-side*.5)/scale;
                if(radius<=38) check(mask[i]==0x8c000000,"retain native bookmark tint");
                if(radius>=40 && radius<=45) {
                    check(mask[i]==0xff101012,"ring must be fully covered at every angle");
                    check(fallback[i]==CaptionBlend.DARK,"ring coverage without capture");
                }
                if(radius>46 && radius<49)
                    check((mask[i]>>>24)>0 && (mask[i]>>>24)<255,"soft button edge");
                if(radius>=50) check((mask[i]>>>24)==0,"outside button");
            }
            for(int y=627*scale;y<630*scale;y++)
                check(mask[(y-a.maskTop())*side+156*scale-a.buttonLeft()]==0xff101012,"top sliver");
            for(int y=0;y<a.strip;y++) for(int x=a.width/2;x<a.width;x++)
                samples[y*a.width+x]=0xff654321;
            int[] gradient=a.buttonPixels(a.pixels(samples));
            check(gradient[side/2*side+8*scale]==0xff101012 && gradient[side/2*side+92*scale]==0xff654321,"ring follows background");
            ActionRow commercial=new ActionRow();
            commercial.add("Button","Apple TV, Watch now",116,616,332,696,true);
            ActionRow.Position provider=commercial.locate(1920,1080);
            check(provider.blend==null && provider.viewTop(true)==613 && provider.viewHeight(true)==86,"provider unchanged");
            System.out.println("Caption, focus ring and gradient geometry passed at "+scale+"x");
        }
    }
}
