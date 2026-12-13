package tv.bridge;

import android.app.Activity;
import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.*;

/** Private, short-lived routing activity. Only created when the user chooses Stremio. */
public final class Resolve extends Activity {
    private final Handler main=new Handler(Looper.getMainLooper());
    private final List<String[]> hits=new ArrayList<>();
    private ExecutorService pool;
    private String title,year;
    private boolean started,active;
    private int remaining=2;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        title=getIntent().getStringExtra("title");
        year=getIntent().getStringExtra("year");
        if(title==null || title.trim().isEmpty()){ finish(); return; }
        TextView loading=new TextView(this);
        loading.setText(getString(R.string.opening,title));
        loading.setTextSize(22);
        loading.setGravity(Gravity.CENTER);
        setContentView(loading);
    }
    @Override protected void onResume() {
        super.onResume();
        if(started || isFinishing())return;
        started=true;
        active=true;
        boolean direct=getSharedPreferences(Main.PREFS,MODE_PRIVATE).getBoolean(Main.DIRECT,true);
        if(!Match.shouldLookUp(direct,year)) { route(null); return; }
        pool=Executors.newFixedThreadPool(2);
        main.postDelayed(()->route(null),4500);
        for(String type:new String[]{"movie","series"}) pool.execute(()->{
            try {
                List<String[]> results=lookup(type,title);
                main.post(()->{
                    if(!active)return;
                    hits.addAll(results);
                    if(--remaining==0)route(Match.unique(hits,title,year));
                });
            } catch(IOException | JSONException | RuntimeException unavailable) {
                // A partial result cannot prove that a match is unique.
                main.post(()->route(null));
            }
        });
    }
    private static List<String[]> lookup(String type,String title) throws IOException,JSONException {
        List<String[]> results=new ArrayList<>();
        URL url=new URL("https://v3-cinemeta.strem.io/catalog/"+type+"/top/search="+Uri.encode(title)+".json");
        HttpURLConnection connection=(HttpURLConnection)url.openConnection();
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
    private boolean launch(Intent route) {
        try {
            startActivity(route.setPackage("com.stremio.one"));
            return true;
        } catch(ActivityNotFoundException | SecurityException rejected) { return false; }
    }
    private void route(String[] match) {
        if(!active || isFinishing() || isDestroyed())return;
        cancel();
        boolean opened=match!=null && launch(new Intent(Intent.ACTION_VIEW,
            Uri.parse("stremio:///detail/"+match[0]+"/"+match[1])));
        if(!opened)opened=launch(new Intent(Intent.ACTION_SEARCH).putExtra(SearchManager.QUERY,title));
        if(!opened)opened=launch(new Intent(Intent.ACTION_VIEW,Uri.parse("stremio:///search?search="+Uri.encode(title))));
        if(!opened)Toast.makeText(this,R.string.missing_stremio,Toast.LENGTH_LONG).show();
        finish();
    }
    private void cancel() {
        active=false;
        main.removeCallbacksAndMessages(null);
        if(pool!=null)pool.shutdownNow();
    }
    @Override protected void onPause() {
        cancel();
        super.onPause();
        if(!isFinishing())finish();
    }
}
