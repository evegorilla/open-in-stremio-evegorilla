package open.in.stremio;

import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Pattern;

/** Screen coordinates come from the launcher, including its current scroll offset. */
final class ActionRow {
    private static final Pattern OFFER=Pattern.compile(
        "watch now|watch on |watch with |watch episode|start watching|play episode|subscribe to watch|rent or buy|ways to watch|resume");
    private static final class Item {
        final int left, top, right, bottom;
        final boolean provider, marker, watchlist;
        Item(String label,int left,int top,int right,int bottom) {
            this.left=left; this.top=top; this.right=right; this.bottom=bottom;
            String name=label.toLowerCase(Locale.ROOT).trim();
            provider=OFFER.matcher(name).find()
                || name.startsWith("buy ") || name.startsWith("rent ");
            watchlist=name.contains("watchlist") || name.contains("watch list");
            marker=provider || watchlist || name.contains("more ways");
        }
        boolean sameControl(Item other) {
            // The focused node may be the child of a button, or a scaled copy.
            int pad=Math.max(2,height()/5);
            return other.left>=left-pad && other.right<=right+pad
                && other.top>=top-pad && other.bottom<=bottom+pad;
        }
        // For an icon with a caption, the input target is taller than the round graphic.
        int visualHeight() { return Math.min(height(),right-left); }
        int center(){ return (top+bottom)/2; }
        int height(){ return bottom-top; }
        boolean aligned(Item other) {
            // A focused toggle includes a caption below the icon. The 80px row
            // becomes a 128px accessibility node, but its top edge stays put.
            int unit=Math.min(height(),other.height());
            return Math.abs(top-other.top)<=Math.max(2,unit/10)
                || Math.abs(center()-other.center())<=unit/4;
        }
    }
    static final class Position {
        final int x,y,size,anchorX,anchorY,anchorRight,anchorHeight;
        final int windowTop,windowWidth,windowHeight;
        final boolean firstFocused,otherFocused,rowFocused,actionFirst;
        final int shadeRight,captionHeight;
        final CaptionBlend blend;
        Position(int x,int y,int size,Item first,boolean firstFocused,boolean otherFocused,boolean rowFocused,int right,int bleed,boolean actionFirst,int screenHeight) {
            this.x=x; this.y=y; this.size=size;
            anchorX=first.left; anchorY=first.center();
            anchorRight=first.right; anchorHeight=first.height();
            this.firstFocused=firstFocused; this.otherFocused=otherFocused;
            this.rowFocused=rowFocused; this.actionFirst=actionFirst;
            // Keep the logo in the margin. When selected, soften only the native
            // toggle's highlight and allow space beneath the logo for its caption.
            shadeRight=actionFirst && firstFocused && !otherFocused ? first.right-x : size;
            CaptionBlend mask=first.watchlist && actionFirst && !otherFocused
                ? new CaptionBlend((first.left+first.right)/2,first.top,first.visualHeight()) : null;
            blend=mask!=null && mask.bottom()<=screenHeight && mask.left>=0 ? mask : null;
            captionHeight=actionFirst && y+size+Math.round(.61f*size)<=screenHeight
                ? Math.round(.61f*size) : 0;
            boolean expand=right>x+size;
            windowTop=expand?first.top-bleed:y;
            windowWidth=right-x;
            windowHeight=expand?first.height()+2*bleed:size;
        }
        int viewLeft(boolean own){return own && actionFirst?Math.max(0,x-Math.round(size*.15f)):x;}
        int viewTop(boolean own){
            if(!own)return y;
            return blend==null?windowTop:Math.max(0, Math.min(windowTop,blend.maskTop()));
        }
        int viewWidth(boolean own){
            if(!own)return size;
            int right=x+Math.max(windowWidth,shadeRight);
            if(blend!=null)right=Math.max(right,blend.right());
            return right-viewLeft(true);
        }
        int viewHeight(boolean own){
            if(!own)return size;
            int bottom=Math.max(windowTop+windowHeight+captionHeight,blend==null?0:blend.bottom());
            return bottom-viewTop(true);
        }
        boolean nearRow(int top,int bottom) {
            int middle=y+size/2;
            return top<middle+size/2 && bottom>middle-size/2 && bottom-top<=2*size;
        }
        boolean atFirst(int left,int top,int right,int bottom) {
            int pad=Math.max(2,anchorHeight/5);
            int maxBottom=anchorY+anchorHeight/2+pad;
            if(actionFirst) maxBottom=Math.max(maxBottom,y+Math.round(1.8f*size));
            return left>=anchorX-pad && right<=anchorRight+pad && right>left && bottom>top
                && top>=anchorY-anchorHeight/2-pad && bottom<=maxBottom;
        }
    }

    private final ArrayList<Item> focus=new ArrayList<>();
    // Include non-button nodes (a child icon, the synopsis or a card below the row).
    void focused(int l,int t,int r,int b) {
        if(r>l && b>t) focus.add(new Item("",l,t,r,b));
    }
    private final ArrayList<Item> buttons=new ArrayList<>();
    private final ArrayList<Item> targets=new ArrayList<>();
    void add(String cls,String label,int l,int t,int r,int b,boolean focused) {
        if(r<=l || b<=t) return;
        Item item=new Item(label,l,t,r,b);
        targets.add(item);
        if(focused) focus.add(item);
        if(cls.endsWith("Button") || item.provider) buttons.add(item);
    }
    Position locate(int width,int height) { return locate(width,height,null); }
    Position locate(int width,int height,Position previous) {
        Item marker=null;
        for(Item item:buttons) {
            if(item.marker && (marker==null || (!marker.provider && item.provider))) marker=item;
        }
        // Some versions drop the watch label while showing the Watchlist tooltip.
        // Require the previous first button and a visible sibling before reusing that row.
        if(marker==null && previous!=null) {
            for(Item item:buttons) {
                if(Math.abs(item.left-previous.anchorX)>4 || Math.abs(item.right-previous.anchorRight)>4
                    || Math.abs(item.center()-previous.anchorY)>previous.size/2) continue;
                for(Item sibling:buttons) {
                    if(sibling.left>=item.right && item.aligned(sibling)) { marker=item; break; }
                }
                if(marker!=null) break;
            }
        }
        if(marker==null) return null;
        Item first=marker;
        for(Item item:buttons) if(marker.aligned(item) && item.left<first.left) first=item;
        int h=first.visualHeight();
        boolean actionFirst=first.watchlist || (!first.provider && first.right-first.left<=1.2f*h);
        if(h<16 || h>height/4 || first.top<0 || first.top+h>height || first.left>=width/2) return null;
        int gap=Math.round(h*.30f), next=width;
        boolean other=false, onFirst=false, onRow=false;
        for(Item f:focus) {
            if(first.sameControl(f)) onFirst=true;
            else {
                other=true;
                for(Item button:buttons) {
                    if(first.aligned(button) && button.sameControl(f)) { onRow=true; break; }
                }
            }
        }
        for(Item item:buttons) {
            if(!first.aligned(item)) continue;
            if(item.left>=first.right) next=Math.min(next,item.left);
        }
        int space=next-first.right;
        if(next<width && space>=h*.12f && space<=h*.5f) gap=space;
        int margin=Math.round(h*.15f);
        int size=Math.min(h,first.left-gap-margin);
        if(size<h*.65f) return null;
        int x=first.left-gap-size, y=first.top+(h-size)/2;
        // Match the provider's height, allowing for the launcher focus scale and antialiasing.
        int bleed=Math.max(1,Math.round(h*.0375f));
        boolean safe=!actionFirst && !other && first.right-first.left>=1.45f*h && first.right<=width
            && first.top>=bleed && first.bottom+bleed<=height;
        for(Item item:targets) {
            if(item.left<x+size && item.right>x && item.top<y+size && item.bottom>y) return null;
            if(item==first || item.bottom<=first.top-bleed || item.top>=first.bottom+bleed) continue;
            if(item.left>=first.right) next=Math.min(next,item.left);
            else if(item.right>x && (item.left!=first.left || item.right!=first.right)) safe=false;
        }
        // Never cover a neighboring control. If the bounds cannot be trusted, keep the circle.
        int extra=Math.min(Math.round(.0625f*h), (next-first.right)/2);
        if(extra<bleed) safe=false;
        return new Position(x,y,size,first,onFirst,other,onFirst || onRow,safe?first.right+extra:x+size,bleed,actionFirst,height);
    }
}
