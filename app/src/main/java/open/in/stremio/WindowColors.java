package open.in.stremio;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityService.ScreenshotResult;
import android.accessibilityservice.AccessibilityService.TakeScreenshotCallback;
import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.graphics.Picture;
import android.graphics.Canvas;
import android.graphics.Rect;

import android.hardware.HardwareBuffer;
import java.util.concurrent.ForkJoinPool;
import java.util.function.Consumer;

/** Use only Android 14's window-specific API. Never fall back to capturing the display. */
@TargetApi(34)
final class WindowColors {
    static void sample(AccessibilityService service,int window,CaptionBlend area,
                       int displayWidth,int displayHeight,Consumer<int[]> done) {
        try {
            service.takeScreenshotOfWindow(window,ForkJoinPool.commonPool(),new TakeScreenshotCallback(){
                @Override public void onFailure(int error) { /* keep the dark blend */ }
                @Override public void onSuccess(ScreenshotResult shot) {
                    int[] colors;
                    try(HardwareBuffer buffer=shot.getHardwareBuffer()) {
                        // Avoid guessing where the controls lie in a cropped or differently scaled window.
                        if(buffer.getWidth()!=displayWidth || buffer.getHeight()!=displayHeight
                            || area.left<0 || area.right()>displayWidth || area.bottom()>displayHeight) return;
                        Bitmap frame=Bitmap.wrapHardwareBuffer(buffer,shot.getColorSpace());
                        if(frame==null)return;
                        try { colors=readStrips(frame,area); }
                        finally { frame.recycle(); }
                    } catch(RuntimeException unavailable) { return; }
                    done.accept(area.pixels(colors));
                }
            });
        } catch(RuntimeException unavailable) { /* Older service grants may lack screenshot access. */ }
    }
    private static int[] readStrips(Bitmap frame,CaptionBlend a) {
        // Crop on the GPU. Only the two thin color bands are copied to a CPU bitmap.
        int h=a.strip*2;
        Picture bands=new Picture();
        Canvas canvas=bands.beginRecording(a.width,h);
        try {
            for(int k=0;k<2;k++){
                int y=k==0?a.topSample():a.bottomSample();
                Rect src=new Rect(a.left,y,a.right(),y+a.strip);
                Rect dst=new Rect(0,k*a.strip,a.width,(k+1)*a.strip);
                canvas.drawBitmap(frame,src,dst,null);
            }
        } finally { bands.endRecording(); }
        Bitmap readable=Bitmap.createBitmap(bands,a.width,h,Bitmap.Config.ARGB_8888);
        try {
            int[] rows=new int[a.width*h];
            readable.getPixels(rows,0,a.width,0,0,a.width,h);
            return rows;
        } finally { readable.recycle(); }
    }
}
