package open.in.stremio;

/** Pixel geometry and color blending for Watchlist and its caption. */
final class CaptionBlend {
    static final int DARK=0xff141211;
    final int left,top,width,height,strip,diameter,buttonTop;
    CaptionBlend(int centerX,int buttonTop,int unit) {
        this.buttonTop=buttonTop;
        diameter=unit;
        int half=Math.round(.93f*unit);
        left=centerX-half;
        width=2*half;
        top=buttonTop+Math.round(1.06f*unit);
        height=Math.round(.66f*unit);
        strip=Math.max(1,Math.round(.06f*unit));
    }
    int right(){return left+width;}
    int bottom(){return top+height;}
    int edgePadding(){return Math.round(diameter*.125f);}
    int buttonSize(){return diameter+2*edgePadding();}
    int buttonLeft(){return left+(width-buttonSize())/2;}
    int maskTop(){return buttonTop-edgePadding();}
    int topSample(){return top+Math.max(1,Math.round(.035f*diameter));}
    int bottomSample(){return bottom()-strip-Math.max(1,Math.round(.045f*diameter));}
    boolean sameArea(CaptionBlend b) {
        return b!=null && left==b.left && top==b.top && diameter==b.diameter;
    }
    float labelSize(){return diameter*.325f;}
    float labelCenter(){return diameter*1.375f;}

    private static float clamp(float value){return Math.max(0f,Math.min(1f,value));}
    private static float smooth(float v){
        float t=clamp(v);
        return t*t*(3-2*t);
    }
    /**
     * Google TV paints the focus ring outside the accessibility bounds.
     * Keep the bookmark itself visible under a tint, replace the ring with the
     * nearest sampled background, then fade out beyond the ring.
     */
    int[] buttonPixels(int[] caption) {
        int side=buttonSize();
        int[] result=new int[side*side];
        for(int x=0;x<side;x++) {
            // The first caption row retains the upper strip's RGB before premultiplication.
            int bg=caption[buttonLeft()-left+x] & 0xffffff;
            float dx=x+.5f-side*.5f;
            for(int y=0;y<side;y++) {
                float dy=y+.5f-side*.5f;
                float distance=(float)Math.sqrt(dx*dx+dy*dy)/diameter;
                float rim=smooth((distance-.48f)/.02f);
                float fade=1f-smooth((distance-.565f)/.06f);
                int color=Math.round((140+115*rim)*fade)<<24;
                for(int shift=0;shift<=16;shift+=8)
                    color|=Math.round(((bg>>>shift)&255)*rim)<<shift;
                result[y*side+x]=color;
            }
        }
        return result;
    }
    private int sample(int[] rows,int off,int x) {
        if(rows==null) return DARK;
        int r=0,g=0,b=0,n=0;
        int radius=Math.max(1,Math.round(diameter*.065f));
        for(int y=0;y<strip;y++) {
            for(int i=Math.max(0,x-radius);i<=Math.min(width-1,x+radius);i++) {
                int rgb=rows[off+y*width+i];
                if((rgb>>>24)<240)continue;
                r+=(rgb>>>16)&255; g+=(rgb>>>8)&255; b+=rgb&255; n++;
            }
        }
        if(n==0)return DARK;
        return 0xff000000 | ((r/n)<<16) | ((g/n)<<8) | b/n;
    }

    /** Input is two narrow horizontal strips, with no pixels from the letters between them. */
    int[] pixels(int[] rows) {
        if(rows!=null && rows.length!=width*strip*2)throw new IllegalArgumentException("strip size");
        int[] result=new int[width*height];
        float y0=topSample()-top+(strip-1)*.5f;
        float span=bottomSample()-topSample();
        for(int x=0;x<width;x++){
            int high=sample(rows,0,x), low=sample(rows,width*strip,x);
            float alphaX=smooth(Math.min(x,width-x-1)/(.20f*diameter));
            for(int y=0;y<height;y++) {
                float alphaY=smooth(Math.min(y,height-y-1)/(.125f*diameter));
                int color=Math.round(255*alphaX*alphaY)<<24;
                float mix=clamp((y-y0)/span);
                for(int shift=0;shift<=16;shift+=8) {
                    int a=(high>>>shift)&255,b=(low>>>shift)&255;
                    color|=Math.round(a+(b-a)*mix)<<shift;
                }
                result[y*width+x]=color;
            }
        }
        return result;
    }
}
