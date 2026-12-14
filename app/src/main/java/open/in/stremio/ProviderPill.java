package open.in.stremio;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.animation.PathInterpolator;
import android.widget.ImageButton;
import android.view.MotionEvent;

/** Keep the window fixed during the animation so D-pad focus stays on one view. */
final class ProviderPill extends ImageButton {
    private final Drawable symbol;
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final PillLogo logo=new PillLogo();
    private final RectF wordBounds=new RectF();
    private final Paint ink=new Paint(Paint.FILTER_BITMAP_FLAG);
    // All pills are configured on the UI thread. Keep only the lettering between views.
    private static Bitmap wordmark;
    private final ArgbEvaluator colors=new ArgbEvaluator();
    private final PathInterpolator easing=new PathInterpolator(.2f,0,0,1);
    private int diameter;
    private float progress;
    private ValueAnimator motion;
    private final Paint spinner=new Paint(Paint.ANTI_ALIAS_FLAG);
    final OkPress ok=new OkPress();
    private long busySince;
    private Runnable focusLost;

    ProviderPill(Context context) {
        super(context,null,0);
        symbol=context.getDrawable(R.drawable.stremio_symbol).mutate();
        setBackground(null);
        setPadding(0,0,0,0);
        setStateListAnimator(null);
        setDefaultFocusHighlightEnabled(false);
        setFocusableInTouchMode(true);
        setFocusable(true);
        caption.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        ink.setColorFilter(new PorterDuffColorFilter(0xff0d0d0d,PorterDuff.Mode.SRC_IN));
        spinner.setStyle(Paint.Style.STROKE);
        spinner.setStrokeCap(Paint.Cap.ROUND);
        spinner.setColor(0xff5133ce);
    }

    private int shadeStart,shadeEnd,pad,topPad,maskX,maskY;
    private boolean standalone;
    private final Paint caption=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cover=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dim=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap patch,buttonMask;
    private CaptionBlend area;
    private int colorRequest;
    private String page;
    private int pageWindow=-1;

    boolean matches(ActionRow.Position p) {
        return diameter==p.size && standalone==p.actionFirst && pad==p.x-p.viewLeft(true)
            && topPad==p.windowTop-p.viewTop(true) && shadeStart==p.anchorX-p.x
            && shadeEnd==p.shadeRight && (p.blend==null?area==null:p.blend.sameArea(area));
    }
    void configure(ActionRow.Position p,boolean own) {
        diameter=p.size;
        standalone=p.actionFirst;
        if(own && !standalone && p.windowWidth>diameter && wordmark==null) {
            Bitmap artwork=BitmapFactory.decodeResource(getResources(),R.drawable.stremio_logo);
            wordmark=Bitmap.createBitmap(artwork,PillLogo.X,PillLogo.Y,PillLogo.WIDTH,PillLogo.HEIGHT);
            wordmark.setHasMipMap(true);
        }
        pad=p.x-p.viewLeft(own);
        topPad=own?p.windowTop-p.viewTop(true):0;
        shadeStart=p.anchorX-p.x;
        int oldEnd=shadeEnd;
        shadeEnd=own?p.shadeRight:0;
        if(standalone && own && p.blend==null && shadeEnd>shadeStart) {
            if(oldEnd!=shadeEnd || dim.getShader()==null) {
                float radius=diameter*.59f;
                dim.setShader(new RadialGradient((shadeStart+shadeEnd)/2f,diameter/2f,radius,
                    new int[]{0x8c000000,0x8c000000,0xe4000000,0},new float[]{0,.82f,.90f,1},Shader.TileMode.CLAMP));
            }
        }
        if(!own || p.blend==null) clearColors();
        else {
            maskX=p.blend.left-p.x;
            maskY=p.blend.top-p.windowTop;
        }
        invalidate();
    }
    private void clearColors() {
        if(area!=null)colorRequest++;
        area=null;
        page=null;
        patch=null;
        buttonMask=null;
    }
    void prepareColors(Reader service,int window,String title,CaptionBlend region,boolean sample) {
        if(region.sameArea(area) && window==pageWindow && title.equals(page))return;
        final int request=++colorRequest;
        area=region;
        pageWindow=window; page=title;
        setPatch(region,region.pixels(null));
        if(android.os.Build.VERSION.SDK_INT<34 || !sample)return;
        android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
        WindowColors.sample(service,window,region,metrics.widthPixels,metrics.heightPixels,
            colors->service.getMainExecutor().execute(()->{
                if(request==colorRequest && isAttachedToWindow())setPatch(region,colors);
            }));
    }
    private void setPatch(CaptionBlend region,int[] pixels) {
        int side=region.buttonSize();
        buttonMask=Bitmap.createBitmap(region.buttonPixels(pixels),side,side,Bitmap.Config.ARGB_8888);
        buttonMask.setDensity(Bitmap.DENSITY_NONE);
        patch=Bitmap.createBitmap(pixels,region.width,region.height,Bitmap.Config.ARGB_8888);
        patch.setDensity(Bitmap.DENSITY_NONE);
        invalidate();
    }
    @Override protected void onDetachedFromWindow(){
        ok.cancel();
        clearColors();
        super.onDetachedFromWindow();
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        // A click anywhere on the dimmed control must not launch Stremio.
        if(standalone && (e.getX()<pad || e.getX()>diameter+pad || e.getY()<topPad)) {
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN) return false;
            setPressed(false);
            return true;
        }
        return super.onTouchEvent(e);
    }
    private void drawStandalone(Canvas c,float t) {
        float r=diameter/2f;
        int saved=c.save();
        c.translate(pad,topPad);
        if(t>0 && patch!=null){
            cover.setAlpha(Math.round(t*255));
            c.drawBitmap(patch,maskX,maskY,cover);
        }
        if(t>0 && shadeEnd>shadeStart) {
            if(buttonMask!=null) {
                c.drawBitmap(buttonMask,maskX+area.buttonLeft()-area.left,
                    maskY+area.maskTop()-area.top,cover);
            } else if(dim.getShader()!=null) {
                dim.setAlpha(Math.round(255*t));
                c.drawCircle((shadeStart+shadeEnd)/2f,r,diameter*.59f,dim);
            }
        }
        fill.setColor((Integer)colors.evaluate(t,0xcb29292b,0xffe3f2fd));
        c.drawCircle(r,r,r,fill);
        int in=Math.round(diameter*(.225f-.04f*t));
        symbol.setBounds(in,in,diameter-in,diameter-in);
        symbol.draw(c);
        if(t>0 && getHeight()>diameter) {
            caption.setTextSize(area!=null?area.labelSize():diameter*.325f);
            float maxWidth=(r+pad)*2-4;
            float measured=caption.measureText("Stremio");
            if(measured>maxWidth)caption.setTextSize(caption.getTextSize()*maxWidth/measured);
            caption.setTextAlign(Paint.Align.CENTER);
            caption.setColor(0xffe3f2fd);
            caption.setAlpha(Math.round(t*255));
            float center=area!=null?area.labelCenter():diameter*1.375f;
            c.drawText("Stremio",r,center-(caption.ascent()+caption.descent())/2f,caption);
        }
        c.restoreToCount(saved);
    }
    void stopMotion() {
        if(motion!=null) {
            motion.cancel();
            motion=null;
        }
    }
    void select(boolean selected,boolean animate) {
        stopMotion();
        if(!selected || !animate) {
            progress=selected?1f:0f;
            invalidate();
            return;
        }
        motion=ValueAnimator.ofFloat(0f,1f);
        motion.setDuration(140);
        motion.setInterpolator(easing);
        motion.addUpdateListener(a->{progress=(Float)a.getAnimatedValue(); invalidate();});
        motion.start();
    }
    void setFocusLostListener(Runnable listener){ focusLost=listener; }
    boolean busy(){ return busySince!=0; }
    void setBusy(boolean waiting) {
        if(waiting==busy())return;
        busySince=waiting?SystemClock.uptimeMillis()+180:0;
        if(waiting)postInvalidateDelayed(180);
        else invalidate();
    }
    private void drawProgress(Canvas canvas,float x,float y,float size) {
        if(!hasWindowFocus())return;
        long now=SystemClock.uptimeMillis();
        float held=ok.progress(now);
        if(held<0 && !busy())return;
        float radius=size*.55f;
        spinner.setStrokeWidth(Math.max(2,diameter*.04f));
        if(held>=0) {
            if(held>0)canvas.drawArc(x-radius,y-radius,x+radius,y+radius,-90,360*held,false,spinner);
            if(held<1)postInvalidateOnAnimation();
            return;
        }
        long elapsed=now-busySince;
        if(elapsed<0){ postInvalidateDelayed(-elapsed); return; }
        canvas.drawArc(x-radius,y-radius,x+radius,y+radius,(elapsed%900)*.4f,110,false,spinner);
        postInvalidateOnAnimation();
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if(!focus)ok.cancel();
        if(!focus && focusLost!=null) {
            setBusy(false);
            focusLost.run();
        }
        invalidate();
    }
    @Override protected void onDraw(Canvas canvas) {
        // Never hide the native provider if our window loses focus.
        float t=hasWindowFocus()?progress:0f;
        if(standalone) {
            drawStandalone(canvas,t);
            drawProgress(canvas,pad+diameter/2f,topPad+diameter/2f,diameter*.63f);
            return;
        }
        float h=getHeight(), w=getWidth(), r=diameter;
        float width=r+(w-r)*t, height=r+(h-r)*t;
        float cy=h/2f;
        fill.setColor((Integer)colors.evaluate(Math.min(1f,t*3),0xcb29292b,0xffe3f2fd));
        canvas.drawRoundRect(0,cy-height/2f,width,cy+height/2f,height/2f,height/2f,fill);
        logo.layout(r,w,h,t);
        if(logo.alpha>0 && wordmark!=null) {
            wordBounds.set(logo.wordLeft,cy-logo.wordHeight/2,
                logo.wordLeft+logo.wordWidth,cy+logo.wordHeight/2);
            ink.setAlpha(logo.alpha);
            canvas.drawBitmap(wordmark,null,wordBounds,ink);
        }
        int left=Math.round(logo.iconLeft), top=Math.round(cy-logo.iconSize/2f);
        int size=Math.round(logo.iconSize);
        symbol.setBounds(left,top,left+size,top+size);
        symbol.draw(canvas);
        drawProgress(canvas,left+size/2f,cy,size);
    }
}
