package open.in.stremio;

/** Artwork bounds in the unscaled 670 x 195 Stremio logo. */
final class PillLogo {
    static final int X=247, Y=69, WIDTH=423, HEIGHT=55;
    private static final int SYMBOL=185, GAP=57;
    float iconLeft,iconSize,wordLeft,wordWidth,wordHeight;
    int alpha;

    void layout(float diameter,float width,float height,float progress) {
        iconSize=diameter*.55f;
        iconLeft=(diameter-iconSize)/2;
        alpha=0;
        if(width<=diameter || progress<=0) return;

        // Keep the artwork centered with room for the curved ends on narrow offers.
        float scale=Math.min(height*.70f/SYMBOL,(width-height*.62f)/(SYMBOL+GAP+WIDTH));
        if(scale<=0) return;
        float left=(width-(SYMBOL+GAP+WIDTH)*scale)/2;
        iconLeft+=(left-iconLeft)*progress;
        iconSize+=(SYMBOL*scale-iconSize)*progress;
        wordLeft=iconLeft+iconSize+GAP*scale;
        wordWidth=WIDTH*scale;
        wordHeight=HEIGHT*scale;

        // Fade the whole name in only once it fits inside the moving right edge.
        float visible=diameter+(width-diameter)*progress;
        float spare=visible-wordLeft-wordWidth;
        float opacity=(spare-height*.08f)/(height*.18f);
        alpha=Math.round(255*Math.min(1f,Math.max(0f,opacity)));
    }
}
