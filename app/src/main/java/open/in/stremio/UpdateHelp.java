package open.in.stremio;

import android.app.AlertDialog;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.BulletSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.TypefaceSpan;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Render backtick-delimited commands as text only. No links or executable actions. */
final class UpdateHelp {
    private static final Pattern INLINE=Pattern.compile("`([^`\\r\\n]+)`");

    static SpannableStringBuilder format(String text) {
        SpannableStringBuilder out=new SpannableStringBuilder();
        Matcher match=INLINE.matcher(text);
        int offset=0;
        while(match.find()){
            out.append(text,offset,match.start());
            int start=out.length();
            out.append(text,match.start(1),match.end(1));
            int end=out.length(),flags=Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;
            out.setSpan(new TypefaceSpan("monospace"),start,end,flags);
            out.setSpan(new BackgroundColorSpan(0xff303254),start,end,flags);
            out.setSpan(new ForegroundColorSpan(0xfff0edff),start,end,flags);
            offset=match.end();
        }
        return out.append(text,offset,text.length());
    }

    static CharSequence releaseNotes(String text,int gap) {
        StringBuilder items=new StringBuilder();
        for(String raw:text.split("\\r?\\n")){
            String line=raw.trim().replaceFirst("^[-*+•]\\s+","");
            if(line.isEmpty())continue;
            if(items.length()>0)items.append('\n');
            items.append(line);
        }
        SpannableStringBuilder out=format(items.toString());
        int start=0;
        for(int i=0;i<out.length();i++){
            if(out.charAt(i)=='\n'||i==out.length()-1){
                out.setSpan(new BulletSpan(gap),start,i+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                start=i+1;
            }
        }
        return out;
    }

    static void failure(Main activity,int reason) {
        int help=R.string.manual_update;
        if(reason==R.string.update_rejected || reason==R.string.install_incompatible)
            help=R.string.verification_help;
        else if(reason==R.string.download_failed || reason==R.string.check_failed)
            help=R.string.connection_help;
        else if(reason==R.string.install_blocked || reason==R.string.permission_denied)
            help=R.string.install_permission_help;
        else if(reason==R.string.install_storage)
            help=R.string.storage_help;

        new AlertDialog.Builder(activity)
            .setTitle(reason==R.string.check_failed?R.string.check_updates:R.string.update_failed)
            .setMessage(format(activity.getString(reason)+"\n\n"+activity.getString(help)))
            .setPositiveButton(android.R.string.ok,null)
            .show();
    }

    static AlertDialog accessibility(Main activity) {
        return new AlertDialog.Builder(activity)
            .setTitle(R.string.access_after_update)
            .setMessage(format(activity.getString(R.string.access_after_update_help,activity.getPackageName())))
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(R.string.accessibility,(dialog,which)->activity.openAccessibility())
            .show();
    }
}
