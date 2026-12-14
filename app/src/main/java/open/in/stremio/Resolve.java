package open.in.stremio;

import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.json.*;

/** Android adapters for the service-owned lookup. No intermediate activity is needed. */
final class Resolve implements Lookup.Backend,TitleCache.Store {
    static final String STORE="title_ids";
    private final Handler main;
    private final SharedPreferences entries,settings;
    // One pair can still be unwinding while the next title starts.
    private final ThreadPoolExecutor pool=new ThreadPoolExecutor(4,4,10,TimeUnit.SECONDS,
        new LinkedBlockingQueue<>());
    Resolve(Context context,Handler main,SharedPreferences settings) {
        this.main=main;
        this.settings=settings;
        entries=context.getSharedPreferences(STORE,Context.MODE_PRIVATE);
        pool.allowCoreThreadTimeOut(true);
    }
    @Override public String get(String key) {
        try { return entries.getString(key,null); }
        catch(ClassCastException invalid){ return null; }
    }
    @Override public Map<String,?> all(){ return entries.getAll(); }
    @Override public void replace(Map<String,String> values) {
        if(!settings.getBoolean(Main.CACHE,true))return;
        SharedPreferences.Editor edit=entries.edit().clear();
        for(Map.Entry<String,String> e:values.entrySet())edit.putString(e.getKey(),e.getValue());
        edit.apply();
    }
    @Override public Runnable delay(int ms,Runnable action) {
        main.postDelayed(action,ms);
        return ()->main.removeCallbacks(action);
    }
    @Override public Runnable fetch(String type,String title,Consumer<List<String[]>> reply) {
        Future<?> task=pool.submit(()->{
            try {
                List<String[]> results=lookup(type,title);
                main.post(()->reply.accept(results));
            } catch(IOException | JSONException | RuntimeException unavailable) {
                main.post(()->reply.accept(null));
            }
        });
        return ()->{task.cancel(true); pool.purge();};
    }
    void close(){ pool.shutdownNow(); }

    private static List<String[]> lookup(String type,String title) throws IOException,JSONException {
        List<String[]> results=new ArrayList<>();
        URL url=new URL("https://v3-cinemeta.strem.io/catalog/"+type+"/top/search="+Uri.encode(title)+".json");
        HttpURLConnection connection=(HttpURLConnection)url.openConnection();
        connection.setUseCaches(false);
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(3500);
        try(BufferedReader in=new BufferedReader(new InputStreamReader(connection.getInputStream(),"UTF-8"))) {
            StringBuilder response=new StringBuilder();
            char[] block=new char[4096];
            for(int n;(n=in.read(block))!=-1;) {
                if(Thread.currentThread().isInterrupted() || response.length()+n>2_000_000)throw new IOException();
                response.append(block,0,n);
            }
            JSONArray items=new JSONObject(response.toString()).getJSONArray("metas");
            for(int i=0;i<items.length();i++){
                JSONObject m=items.getJSONObject(i);
                String id=m.optString("id");
                if(id.matches("tt[0-9]+"))results.add(new String[]{type,id,m.optString("name"),m.optString("releaseInfo")});
            }
        } finally { connection.disconnect(); }
        return results;
    }
    private static boolean launch(Context context,Intent route) {
        try {
            context.startActivity(route.setPackage("com.stremio.one").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch(ActivityNotFoundException | SecurityException rejected) { return false; }
    }
    static void open(Context context,String title,String[] match) {
        if(match!=null && launch(context,new Intent(Intent.ACTION_VIEW,
                Uri.parse("stremio:///detail/"+match[0]+"/"+match[1]))))return;
        if(launch(context,new Intent(Intent.ACTION_SEARCH).putExtra(SearchManager.QUERY,title)))return;
        if(launch(context,new Intent(Intent.ACTION_VIEW,
                Uri.parse("stremio:///search?search="+Uri.encode(title)))))return;
        Toast.makeText(context,R.string.missing_stremio,Toast.LENGTH_LONG).show();
    }
}
