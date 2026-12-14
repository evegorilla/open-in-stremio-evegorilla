package open.in.stremio;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.*;
import android.view.accessibility.*;
import java.util.*;

public class Reader extends AccessibilityService {
    private final Set<String> hosts=new HashSet<>(Arrays.asList(
        "com.google.android.apps.tv.launcherx","com.google.android.katniss",
        "com.google.android.tvlauncher"));
    private final Navigation nav=new Navigation();
    private final RefreshGate gate=new RefreshGate();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable refresh=this::inspect;
    private final Rect bounds=new Rect();
    private SharedPreferences settings;
    private Resolve resolver;
    private Lookup lookup;
    private ProviderPill icon;
    private WindowManager.LayoutParams params;
    private ActionRow.Position position;
    private String title="", year="";
    private boolean selected, filtering, leftDown;
    private int windowId=-1;

    @Override public void onCreate() {
        super.onCreate();
        settings=getSharedPreferences(Main.PREFS,MODE_PRIVATE);
        resolver=new Resolve(this,handler,settings);
        lookup=new Lookup(resolver,new TitleCache(resolver));
    }
    static final ServiceHealth health=new ServiceHealth();
    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        health.connected(this);
    }
    @Override public boolean onUnbind(Intent intent) {
        health.disconnected(this);
        return super.onUnbind(intent);
    }
    private void postRefresh(long deadline) {
        if(deadline<0) return;
        handler.removeCallbacks(refresh);
        handler.postAtTime(refresh,deadline);
    }
    private void schedule(int ms) {
        postRefresh(gate.schedule(SystemClock.uptimeMillis(),ms));
    }
    private void leaveRow() {
        nav.handOff();
        removeIcon();
        postRefresh(gate.scroll(SystemClock.uptimeMillis()));
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        String pkg=String.valueOf(event.getPackageName());
        if(getPackageName().equals(pkg)) return;
        int type=event.getEventType();
        boolean host=hosts.contains(pkg);
        if(type==AccessibilityEvent.TYPE_WINDOWS_CHANGED || type==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if(host || nav.visiting()) schedule(16);
            return;
        }
        if(!host) return;
        if(type==AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            if(event.getWindowId()==windowId && nav.visiting() &&
                    (Build.VERSION.SDK_INT<28 || event.getScrollDeltaY()!=0)) {
                // An initial layout scroll can precede the first stable focus.
                if(nav.waiting()) {
                    removeIcon();
                    postRefresh(gate.scroll(SystemClock.uptimeMillis()));
                } else leaveRow();
            }
            return;
        }
        if(type==AccessibilityEvent.TYPE_VIEW_FOCUSED) {
            // Remove a stale circle before walking the tree or trying to track a moving list.
            if(position!=null && event.getWindowId()==windowId) {
                AccessibilityNodeInfo source=event.getSource();
                if(source!=null) {
                    source.getBoundsInScreen(bounds);
                    source.recycle();
                    if(!position.nearRow(bounds.top,bounds.bottom)) { leaveRow(); return; }
                }
            }
            schedule(0);
        } else schedule(64);
    }
    private AccessibilityNodeInfo applicationRoot() {
        // A focused accessibility overlay is a separate window. Read the launcher behind it.
        List<AccessibilityWindowInfo> windows=getWindows();
        try {
            for(AccessibilityWindowInfo w:windows) {
                if(w.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                w.getBoundsInScreen(bounds);
                if(!w.isFocused() && !w.isActive() &&
                        bounds.height()<getResources().getDisplayMetrics().heightPixels/4) continue;
                return w.getRoot();
            }
            return getRootInActiveWindow();
        } finally {
            for(AccessibilityWindowInfo w:windows)w.recycle();
        }
    }
    private void inspect() {
        gate.fired();
        AccessibilityNodeInfo root=applicationRoot();
        if(root==null) {
            nav.handOff();
            removeIcon();
            return;
        }
        Detector detector=new Detector();
        ActionRow row=new ActionRow();
        int nextWindow=root.getWindowId();
        try {
            if(!hosts.contains(String.valueOf(root.getPackageName()))) {
                nav.exit();
                removeIcon();
                return;
            }
            collect(root,detector,row,350);
        } finally { root.recycle(); }
        if(detector.isHome()) {
            nav.exit();
            removeIcon();
            return;
        }
        DisplayMetrics dm=getResources().getDisplayMetrics();
        String next=detector.result();
        boolean sameWindow=windowId==nextWindow;
        ActionRow.Position found=row.locate(dm.widthPixels,dm.heightPixels,sameWindow?position:null);
        if(found==null || (next.isEmpty() && (!sameWindow || !nav.visiting()))) {
            nav.handOff();
            removeIcon();
            return;
        }
        nav.observe(next,found,SystemClock.uptimeMillis(),settings.getBoolean(Main.AUTO,true));
        if(icon!=null && (!sameWindow || !title.equals(next) || !year.equals(detector.year)))cancelOk();
        if(!sameWindow)lookup.reset();
        windowId=nextWindow;
        if(nav.visible(found)) {
            position=found;
            title=next;
            year=detector.year;
            render();
        } else removeIcon();
        // Only the initial focus check needs a follow-up. There is no idle polling.
        if(nav.waiting()) schedule(75);
    }

    private int collect(AccessibilityNodeInfo n,Detector detector,ActionRow row,int remaining) {
        if(n.isPassword() || n.isEditable()) return remaining-1;
        if(n.isVisibleToUser()) {
            n.getBoundsInScreen(bounds);
            String cls=String.valueOf(n.getClassName());
            CharSequence value=TextUtils.isEmpty(n.getText())?n.getContentDescription():n.getText();
            String label=value==null?"":value.toString();
            if(!label.isEmpty()) detector.add(String.valueOf(n.getViewIdResourceName()),cls,label,bounds.top,bounds.bottom);
            if(n.isClickable() || (n.isFocusable() && cls.endsWith("Button"))) {
                row.add(cls,label,bounds.left,bounds.top,bounds.right,bounds.bottom,n.isFocused());
            } else if(n.isFocused()) {
                row.focused(bounds.left,bounds.top,bounds.right,bounds.bottom);
            }
        }
        remaining--;
        for(int i=0;i<n.getChildCount() && remaining>0 && !detector.isHome();i++) {
            AccessibilityNodeInfo child=n.getChild(i);
            if(child!=null) {
                remaining=collect(child,detector,row,remaining);
                child.recycle();
            }
        }
        return remaining;
    }

    private void openTitle() {
        if(title.isEmpty() || !selected || icon==null || !icon.hasWindowFocus() || lookup.opening())return;
        String name=title, release=year;
        int window=windowId;
        ProviderPill source=icon;
        lookup.open(match->{
            // Home, a different title or restored native focus can race a network reply.
            if(source!=icon || !selected || !source.hasWindowFocus())return;
            if(source.busy())inspect();
            if(source!=icon || !selected || !source.hasWindowFocus() || window!=windowId
                    || !name.equals(title) || !release.equals(year))return;
            nav.handOff();
            removeIcon();
            Resolve.open(this,name,match);
        });
        if(lookup.opening())source.setBusy(true);
    }

    private void cancelOk() {
        if(icon==null)return;
        icon.ok.cancel();
        icon.invalidate();
    }
    private void onOk(int code,KeyEvent event) {
        if(event.isCanceled() || !selected || title.isEmpty() || !icon.hasWindowFocus()) {
            cancelOk();
            return;
        }
        long time=event.getEventTime();
        if(event.getAction()==KeyEvent.ACTION_DOWN) {
            if(event.getRepeatCount()!=0)return;
            // A previous tap may still be waiting for a match. Keep the lookup but disarm its launch.
            lookup.cancelOpen();
            icon.setBusy(false);
            icon.ok.down(code,time,ViewConfiguration.getLongPressTimeout());
            icon.invalidate();
            return;
        }
        if(event.getAction()!=KeyEvent.ACTION_UP)return;
        ProviderPill source=icon;
        // Recheck the page after a hold. A changed title or window cancels the gesture in inspect().
        if(source.ok.held(time))inspect();
        if(source!=icon || !selected || !source.hasWindowFocus())return;
        OkPress.Action action=source.ok.up(code,time);
        source.invalidate();
        if(action==OkPress.Action.OPEN)source.performClick();
        else if(action==OkPress.Action.SEARCH) {
            String name=title;
            nav.handOff();
            removeIcon();
            Resolve.open(this,name,null);
        }
    }

    private boolean onIconKey(View v,int code,KeyEvent event) {
        if(v!=icon)return true;
        if(code==KeyEvent.KEYCODE_DPAD_CENTER || code==KeyEvent.KEYCODE_ENTER ||
                code==KeyEvent.KEYCODE_NUMPAD_ENTER || code==KeyEvent.KEYCODE_BUTTON_A) {
            onOk(code,event);
            return true;
        }
        if(code==KeyEvent.KEYCODE_BACK || code==KeyEvent.KEYCODE_DPAD_UP ||
                code==KeyEvent.KEYCODE_DPAD_DOWN || code==KeyEvent.KEYCODE_DPAD_LEFT ||
                code==KeyEvent.KEYCODE_DPAD_RIGHT)cancelOk();
        if(code==KeyEvent.KEYCODE_DPAD_LEFT) return true;
        if(code==KeyEvent.KEYCODE_DPAD_RIGHT) {
            if(event.getAction()==KeyEvent.ACTION_UP && !event.isCanceled() && selected) {
                nav.handOff();
                render();
                schedule(16);
            }
            return true;
        }
        if(code!=KeyEvent.KEYCODE_BACK && code!=KeyEvent.KEYCODE_DPAD_UP && code!=KeyEvent.KEYCODE_DPAD_DOWN)
            return false;
        // Keep real window focus for OK so a rental underneath can never receive our click.
        // Forward navigation only after releasing that window. Never synthesize OK.
        boolean back=code==KeyEvent.KEYCODE_BACK;
        if(selected && !event.isCanceled() && (back ? event.getAction()==KeyEvent.ACTION_UP :
                event.getAction()==KeyEvent.ACTION_DOWN && event.getRepeatCount()==0)) {
            int target=windowId;
            leaveRow();
            if(back || Build.VERSION.SDK_INT>=33) {
                int action=back?GLOBAL_ACTION_BACK:
                    code==KeyEvent.KEYCODE_DPAD_UP?GLOBAL_ACTION_DPAD_UP:GLOBAL_ACTION_DPAD_DOWN;
                handler.postDelayed(()->forwardToLauncher(target,action,2),16);
            }
        }
        return true;
    }
    private void forwardToLauncher(int target,int action,int retries) {
        if(icon!=null || target!=windowId || !nav.visiting())return;
        AccessibilityNodeInfo active=getRootInActiveWindow();
        if(active!=null) {
            try {
                String pkg=String.valueOf(active.getPackageName());
                if(active.getWindowId()==target && hosts.contains(pkg)) {
                    performGlobalAction(action);
                    return;
                }
                // A different app or launcher window took over. Do not send anything there.
                if(!getPackageName().equals(pkg))return;
            } finally { active.recycle(); }
        }
        // The detached overlay may remain the active window for another frame.
        if(retries>0)handler.postDelayed(()->forwardToLauncher(target,action,retries-1),16);
    }
    private void render() {
        boolean creating=icon==null;
        boolean own=nav.mode()==Navigation.Mode.ICON;
        lookup.observe(title,year,settings.getBoolean(Main.DIRECT,true),
            settings.getBoolean(Main.PREFETCH,false),settings.getBoolean(Main.CACHE,true));
        if(!own) {
            lookup.cancelOpen();
            if(selected)cancelOk();
        }
        WindowManager wm=getSystemService(WindowManager.class);
        if(creating) {
            icon=new ProviderPill(this);
            icon.setFocusLostListener(lookup::cancelOpen);
            icon.setOnClickListener(v->openTitle());
            icon.setOnKeyListener(this::onIconKey);
            params=new WindowManager.LayoutParams(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
            params.gravity=Gravity.TOP|Gravity.LEFT;
            params.setTitle(getString(R.string.app_name));
        }
        icon.setBusy(lookup.opening());
        String description=lookup.opening()?getString(R.string.opening,title)
            :title.isEmpty()?"Stremio":getString(R.string.watch_title,title);
        if(!TextUtils.equals(description,icon.getContentDescription())) icon.setContentDescription(description);
        // Keep a fixed circle throughout native navigation, independent of Watchlist
        // highlights. A Watchlist-first page uses a captioned icon rather than a provider pill.
        int x=position.viewLeft(own);
        int width=position.viewWidth(own);
        int height=position.viewHeight(own);
        int y=position.viewTop(own);
        boolean changed=creating || own!=selected || params.width!=width
            || params.height!=height || params.x!=x || params.y!=y;
        if(changed || (own && !icon.matches(position))) icon.configure(position,own);
        if(changed) {
            params.x=x; params.y=y;
            params.width=width; params.height=height;
            params.flags=WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
            if(!own) params.flags|=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            if(creating) wm.addView(icon,params);
            else wm.updateViewLayout(icon,params);
            if(own) icon.requestFocus();
            if(creating || own!=selected) {
                icon.select(own,settings.getBoolean(Main.ANIMATE,true));
            }
            selected=own;
        }
        if(own && !title.isEmpty() && position.blend!=null) {
            icon.prepareColors(this,windowId,title,position.blend,settings.getBoolean(Main.SAMPLE,true));
        }
        filterLeft(!title.isEmpty() && nav.canReturn(position));
    }

    // Request the Android key filter only while the first native action has focus.
    // Android passes all keys during that interval. Only Left is used.
    private void filterLeft(boolean enable) {
        if(enable==filtering) return;
        AccessibilityServiceInfo info=getServiceInfo();
        if(info==null) return;
        int flag=AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        if(enable) info.flags|=flag; else info.flags&=~flag;
        setServiceInfo(info);
        filtering=enable;
        leftDown=false;
    }
    private boolean firstStillFocused() {
        if(title.isEmpty() || !nav.canReturn(position)) return false;
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null)return false;
        try {
            if(root.getWindowId()!=windowId || !hosts.contains(String.valueOf(root.getPackageName()))) return false;
            AccessibilityNodeInfo focus=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if(focus==null)return false;
            try {
                if(focus.isEditable() || focus.isPassword()) return false;
                focus.getBoundsInScreen(bounds);
                return position.atFirst(bounds.left,bounds.top,bounds.right,bounds.bottom);
            } finally { focus.recycle(); }
        } finally { root.recycle(); }
    }
    @Override protected boolean onKeyEvent(KeyEvent event) {
        if(event.getKeyCode()!=KeyEvent.KEYCODE_DPAD_LEFT || !filtering || !nav.canReturn(position)) return false;
        if(event.getAction()==KeyEvent.ACTION_DOWN) {
            if(event.getRepeatCount()==0) leftDown=firstStillFocused();
            return leftDown;
        }
        if(!leftDown || event.getAction()!=KeyEvent.ACTION_UP) return false;
        leftDown=false;
        if(!event.isCanceled() && firstStillFocused()) {
            nav.backToIcon(position);
            render();
        }
        return true;
    }

    private void removeIcon() {
        lookup.reset();
        if(icon!=null) {
            icon.ok.cancel();
            icon.stopMotion();
            getSystemService(WindowManager.class).removeView(icon);
        }
        icon=null; params=null; position=null; selected=false;
        title=year="";
        filterLeft(false);
    }
    @Override public void onInterrupt(){
        handler.removeCallbacksAndMessages(null);
        gate.reset();
        nav.exit();
        removeIcon();
    }
    @Override public void onDestroy(){ health.disconnected(this); onInterrupt(); resolver.close(); super.onDestroy(); }
}
