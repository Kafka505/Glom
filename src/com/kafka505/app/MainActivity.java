package com.kafka505.app;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.webkit.*;
import android.widget.Toast;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.net.*;
import java.security.MessageDigest;
import android.util.Base64;

public class MainActivity extends Activity {
    private WebView web;
    private String pendingExport;
    static final int REQ_EXPORT=41, REQ_IMPORT=42, REQ_PHOTO=43;
    // ---- in-app updater (GitHub) ----
    static final String UPDATE_URL="https://raw.githubusercontent.com/Kafka505/Luma/main/update.json";
    private JSONObject pendingManifest;
    private File pendingInstallFile;
    private volatile boolean updateBusy=false;
    private String pendingOpenAdhkar=null;
    private boolean pendingOpenAnnouncement=false;
    private float maxRefreshRate=0f;

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        if(Build.VERSION.SDK_INT>=33){
            if(checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},7);
        }
        ReminderReceiver.ensureChannel(this);
        AdhkarReceiver.ensureChannel(this);
        AnnouncementReceiver.ensureChannel(this);
        AnnouncementReceiver.schedulePeriodic(this); // v21: ~6h announcement check
        AdhkarReceiver.scheduleAll(this); // arm daily adhkar reminders (defaults 06:00/12:00/20:00)
        applyMaxRefreshRate();
        if(getIntent()!=null){
            pendingOpenAdhkar=getIntent().getStringExtra("openAdhkar");
            pendingOpenAnnouncement=getIntent().getStringExtra("openAnnouncement")!=null;
        }
        web=new WebView(this);
        // v36 perf: no explicit hardware layer on the WebView — it forced
        // the whole page into one giant texture and hurt scroll compositing;
        // Chromium GPU-composites the page itself.
        web.setBackgroundColor(0xFF000000);
        web.setLayoutParams(new android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        web.setOverScrollMode(android.view.View.OVER_SCROLL_NEVER);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        // v3 fix: v2 used LoadWithOverviewMode, which zoomed the page out to fit
        // like a desktop browser tab and pushed the fixed bottom dock off-screen
        // until scrolling. Respect the viewport meta at 100% scale instead.
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setTextZoom(100);
        web.setInitialScale(100);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){
                String u=req.getUrl()==null?"":req.getUrl().toString();
                return !u.startsWith("file:///android_asset/");
            }
            @Override public void onPageFinished(WebView v,String url){
                pageLoaded=true;
                deliverOpenAdhkar(); deliverOpenAnnouncement();
            }
        });
        // v17 BUG FIX: without a WebChromeClient, Android WebView silently
        // auto-cancels JS confirm()/alert()/prompt() — every confirm-gated
        // delete (homework, cards/decks, notes, exams, grades, schedule)
        // did literally nothing. Show real native dialogs instead.
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onJsConfirm(WebView v,String url,String message,final JsResult result){
                new AlertDialog.Builder(MainActivity.this)
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok,(d,w)->result.confirm())
                    .setNegativeButton(android.R.string.cancel,(d,w)->result.cancel())
                    .setOnCancelListener(d->result.cancel())
                    .show();
                return true;
            }
            @Override public boolean onJsAlert(WebView v,String url,String message,final JsResult result){
                new AlertDialog.Builder(MainActivity.this)
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok,(d,w)->result.confirm())
                    .setOnCancelListener(d->result.confirm())
                    .show();
                return true;
            }
            @Override public boolean onJsPrompt(WebView v,String url,String message,String def,final JsPromptResult result){
                final android.widget.EditText input=new android.widget.EditText(MainActivity.this);
                input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                    |android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
                if(def!=null)input.setText(def);
                new AlertDialog.Builder(MainActivity.this)
                    .setMessage(message).setView(input)
                    .setPositiveButton(android.R.string.ok,(d,w)->result.confirm(input.getText().toString()))
                    .setNegativeButton(android.R.string.cancel,(d,w)->result.cancel())
                    .setOnCancelListener(d->result.cancel())
                    .show();
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(),"Android");
        setContentView(web);
        if(b!=null) web.restoreState(b); else web.loadUrl("file:///android_asset/index.html");
    }
    private boolean pageLoaded=false;
    @Override protected void onResume(){
        super.onResume();
        // v22: reopening from recents does not reload the page, so the
        // launch announcement check never re-ran and new messages were
        // missed. Re-check on every resume once the page is up.
        if(pageLoaded&&web!=null){
            try{ web.evaluateJavascript(
              "window.__resumeAnnouncementCheck&&window.__resumeAnnouncementCheck()",null);
            }catch(Exception ignored){}
        }
        if(pendingInstallFile!=null && pendingInstallFile.exists()
           && (Build.VERSION.SDK_INT<26 || getPackageManager().canRequestPackageInstalls())){
            File f=pendingInstallFile; pendingInstallFile=null;
            launchInstaller(f);
        }
    }
    @Override protected void onSaveInstanceState(Bundle o){ super.onSaveInstanceState(o); web.saveState(o); }
    @Override protected void onDestroy(){
        if(web!=null){ try{web.stopLoading();web.destroy();}catch(Exception ignored){} web=null; }
        super.onDestroy();
    }
    @Override public void onBackPressed(){ if(web.canGoBack()) web.goBack(); else super.onBackPressed(); }


    // ================= v14: forced smoothness / max refresh rate =================
    /**
     * Ask the display for its highest refresh rate: pick the supported mode
     * with the same resolution as the current mode but the highest refresh
     * rate (preferredDisplayModeId, API 23+) and also set
     * preferredRefreshRate so the compositor keeps the panel at that rate
     * for this window. On 60Hz-only phones this is a no-op in practice.
     */
    private void applyMaxRefreshRate(){
        try{
            android.view.Display display;
            if(Build.VERSION.SDK_INT>=30)display=getDisplay();
            else display=getWindowManager().getDefaultDisplay();
            if(display==null)return;
            android.view.Display.Mode current=display.getMode();
            android.view.Display.Mode best=current;
            for(android.view.Display.Mode m:display.getSupportedModes()){
                if(m.getPhysicalWidth()==current.getPhysicalWidth()
                   &&m.getPhysicalHeight()==current.getPhysicalHeight()
                   &&m.getRefreshRate()>best.getRefreshRate())best=m;
            }
            maxRefreshRate=best.getRefreshRate();
            android.view.WindowManager.LayoutParams lp=getWindow().getAttributes();
            lp.preferredDisplayModeId=best.getModeId();
            lp.preferredRefreshRate=best.getRefreshRate();
            getWindow().setAttributes(lp);
        }catch(Exception ignored){}
    }
    // v21: notification tap -> open app straight to the announcement dialog.
    private void deliverOpenAnnouncement(){
        if(!pendingOpenAnnouncement||web==null)return;
        pendingOpenAnnouncement=false;
        AnnouncementReceiver.check(this,false,o->{
            final String payload=o==null?"null":JSONObject.quote(o.toString());
            runOnUiThread(()->{ try{
                web.evaluateJavascript(
                  "window.__openAnnouncement&&window.__openAnnouncement("+payload+")",null);
            }catch(Exception ignored){} });
        });
    }
    private void deliverOpenAdhkar(){
        if(pendingOpenAdhkar==null||web==null)return;
        final String which=pendingOpenAdhkar; pendingOpenAdhkar=null;
        runOnUiThread(()->{ try{
            web.evaluateJavascript("window.__openAdhkar&&window.__openAdhkar("+JSONObject.quote(which)+")",null);
        }catch(Exception ignored){} });
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        setIntent(intent);
        if(intent!=null){
            String open=intent.getStringExtra("openAdhkar");
            if(open!=null){ pendingOpenAdhkar=open; if(pageLoaded)deliverOpenAdhkar(); }
            if(intent.getStringExtra("openAnnouncement")!=null){
                pendingOpenAnnouncement=true; if(pageLoaded)deliverOpenAnnouncement();
            }
        }
    }

    // ================= in-app updater =================
    private void updCallback(JSONObject o){
        final String js="window.__updateResult&&window.__updateResult("+JSONObject.quote(o.toString())+")";
        runOnUiThread(()->{ try{web.evaluateJavascript(js,null);}catch(Exception e){} });
    }
    private JSONObject updEvent(String type){
        JSONObject o=new JSONObject();
        try{o.put("type",type);}catch(Exception e){}
        return o;
    }
    private int installedVersionCode(){
        try{
            android.content.pm.PackageInfo pi=getPackageManager().getPackageInfo(getPackageName(),0);
            return Build.VERSION.SDK_INT>=28 ? (int)pi.getLongVersionCode() : pi.versionCode;
        }catch(Exception e){ return 0; }
    }
    private String installedVersionName(){
        try{ return getPackageManager().getPackageInfo(getPackageName(),0).versionName; }
        catch(Exception e){ return "23.0"; }
    }
    private String httpGet(String url, boolean progress) throws Exception{
        return httpGet(url,progress,24*1024*1024);
    }
    private String httpGet(String url, boolean progress, long maxBytes) throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(12000); c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent","Glom-Updater");
        c.setRequestProperty("Cache-Control","no-cache");
        int code=c.getResponseCode();
        if(code!=200) throw new IOException("HTTP "+code);
        long total=c.getContentLengthLong();
        InputStream is=c.getInputStream();
        ByteArrayOutputStream bos=new ByteArrayOutputStream();
        byte[] buf=new byte[16384]; int n; long read=0; int lastPct=-1;
        while((n=is.read(buf))>0){
            read+=n;
            if(read>maxBytes){ is.close(); c.disconnect(); throw new IOException("response too large"); }
            bos.write(buf,0,n);
            if(progress&&total>0){
                int pct=(int)Math.min(100,read*100/total);
                if(pct!=lastPct){ lastPct=pct;
                    JSONObject o=updEvent("progress");
                    try{o.put("percent",pct);}catch(Exception e){}
                    updCallback(o);
                }
            }
        }
        is.close(); c.disconnect();
        return new String(bos.toByteArray(),StandardCharsets.UTF_8);
    }
    private void checkForUpdatesNative(final boolean manual){
        if(updateBusy){ if(manual) updCallback(updEvent("checking")); return; }
        updateBusy=true;
        updCallback(updEvent("checking"));
        new Thread(()->{
            try{
                String body=httpGet(UPDATE_URL+(UPDATE_URL.contains("?")?"&":"?")+"t="+System.currentTimeMillis(),false,1024*1024);
                JSONObject man=new JSONObject(body);
                int remote=man.optInt("versionCode",0);
                if(remote>installedVersionCode()){
                    pendingManifest=man;
                    JSONObject o=updEvent("available");
                    o.put("versionCode",remote);
                    o.put("versionName",man.optString("versionName",""));
                    o.put("notes_ar",man.optString("notes_ar",""));
                    o.put("notes_en",man.optString("notes_en",""));
                    String imgUrl=man.optString("image_b64_url","");
                    if(!imgUrl.isEmpty()){
                        try{
                            String ib64=httpGet(imgUrl+(imgUrl.contains("?")?"&":"?")+"t="+System.currentTimeMillis(),false,700000).replaceAll("\\s+","");
                            if(ib64.length()>0 && ib64.length()<600000)
                                o.put("image","data:image/jpeg;base64,"+ib64);
                        }catch(Exception ignored){}
                    }
                    o.put("manual",manual);
                    updCallback(o);
                }else{
                    JSONObject o=updEvent("uptodate");
                    o.put("versionName",installedVersionName());
                    o.put("manual",manual);
                    updCallback(o);
                }
            }catch(Exception e){
                JSONObject o=updEvent("error");
                try{o.put("manual",manual); o.put("message",String.valueOf(e.getMessage()));}catch(Exception x){}
                updCallback(o);
            }finally{ updateBusy=false; }
        }).start();
    }
    private void startUpdateNative(){
        if(updateBusy) return;
        if(pendingManifest==null){ checkForUpdatesNative(true); return; }
        updateBusy=true;
        updCallback(updEvent("downloading"));
        new Thread(()->{
            try{
                String url=pendingManifest.optString("apk_b64_url","");
                String sha=pendingManifest.optString("sha256","").trim().toLowerCase();
                if(url.isEmpty()||!url.startsWith("https://")) throw new IOException("missing apk url");
                if(sha.isEmpty()) throw new IOException("sha256 missing");
                String b64=httpGet(url+(url.contains("?")?"&":"?")+"t="+System.currentTimeMillis(),true);
                byte[] apk=Base64.decode(b64.replaceAll("\\s+",""),Base64.DEFAULT);
                // verify SHA-256 before offering install
                MessageDigest md=MessageDigest.getInstance("SHA-256");
                byte[] dig=md.digest(apk);
                StringBuilder hex=new StringBuilder();
                for(byte bb:dig) hex.append(String.format("%02x",bb));
                if(!hex.toString().equals(sha)){
                    JSONObject o=updEvent("error");
                    o.put("manual",true); o.put("message","sha256 mismatch");
                    updCallback(o);
                    return;
                }
                File out=new File(getCacheDir(),"Glom-update.apk");
                FileOutputStream fos=new FileOutputStream(out);
                fos.write(apk); fos.close();
                runOnUiThread(()->installApk(out));
            }catch(Exception e){
                JSONObject o=updEvent("error");
                try{o.put("manual",true); o.put("message",String.valueOf(e.getMessage()));}catch(Exception x){}
                updCallback(o);
            }finally{ updateBusy=false; }
        }).start();
    }
    private void installApk(File apk){
        if(Build.VERSION.SDK_INT>=26 && !getPackageManager().canRequestPackageInstalls()){
            pendingInstallFile=apk;
            updCallback(updEvent("needPermission"));
            try{
                Intent i=new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:"+getPackageName()));
                startActivity(i);
            }catch(Exception e){
                try{ startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)); }
                catch(Exception x){}
            }
            return;
        }
        launchInstaller(apk);
    }
    private void launchInstaller(File apk){
        try{
            Uri uri=Uri.parse("content://com.kafka505.app.fileprovider/"+apk.getName());
            Intent i=new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri,"application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
            updCallback(updEvent("installing"));
            startActivity(i);
        }catch(Exception e){
            JSONObject o=updEvent("error");
            try{o.put("manual",true); o.put("message",String.valueOf(e.getMessage()));}catch(Exception x){}
            updCallback(o);
        }
    }

    public class Bridge{
        @JavascriptInterface public void scheduleReminders(String json){
            // v17 BUG FIX: do not write the new list to prefs here.
            // scheduleAll must read the PREVIOUS list first so alarms for
            // done/deleted homework actually get cancelled; writing first
            // made "previous" == new, so removed alarms lived forever.
            try{ ReminderReceiver.scheduleAll(MainActivity.this,json); }catch(Exception e){}
        }
        @JavascriptInterface public void scheduleTimerAlarm(long at,String title,String body){
            try{ ReminderReceiver.scheduleTimer(MainActivity.this,at,title,body); }catch(Exception e){}
        }
        @JavascriptInterface public void cancelTimerAlarm(){
            try{ ReminderReceiver.cancelTimer(MainActivity.this); }catch(Exception e){}
        }
        @JavascriptInterface public void scheduleAdhkar(String json){
            try{ AdhkarReceiver.saveConfig(MainActivity.this,json); }catch(Exception e){}
        }
        @JavascriptInterface public float refreshRate(){
            try{
                if(maxRefreshRate>0)return maxRefreshRate;
                android.view.Display d=Build.VERSION.SDK_INT>=30?getDisplay():getWindowManager().getDefaultDisplay();
                return d==null?0f:d.getRefreshRate();
            }catch(Exception e){ return 0f; }
        }
        @JavascriptInterface public void notifyNow(String title,String body){
            ReminderReceiver.show(MainActivity.this,(int)(System.currentTimeMillis()%100000),title,body);
        }
        @JavascriptInterface public void exportData(String json){
            pendingExport=json;
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE,"glom-backup.json");
            runOnUiThread(()->{ try{startActivityForResult(i,REQ_EXPORT);}catch(Exception e){Toast.makeText(MainActivity.this,"Export not available",Toast.LENGTH_SHORT).show();} });
        }
        @JavascriptInterface public void importData(){
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("*/*");
            runOnUiThread(()->{ try{startActivityForResult(i,REQ_IMPORT);}catch(Exception e){Toast.makeText(MainActivity.this,"Import not available",Toast.LENGTH_SHORT).show();} });
        }
        @JavascriptInterface public void setBars(final boolean dark){
            runOnUiThread(()->{
                try{
                    android.view.Window w=getWindow();
                    int color=dark?0xFF06060F:0xFFE9EDF9;
                    w.setStatusBarColor(color);
                    w.setNavigationBarColor(color);
                    int flags=w.getDecorView().getSystemUiVisibility();
                    if(dark) flags&=~(android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                                     |android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
                    else flags|=(android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                                |android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
                    w.getDecorView().setSystemUiVisibility(flags);
                    web.setBackgroundColor(color);
                }catch(Exception e){}
            });
        }
        @JavascriptInterface public void openUrl(String url){
            runOnUiThread(()->{ try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){} });
        }
        @JavascriptInterface public void updateWidget(String json){
            try{
                org.json.JSONObject o=new org.json.JSONObject(json);
                getSharedPreferences("widget",MODE_PRIVATE).edit()
                    .putString("lines",o.optJSONArray("lines")==null?"[]":o.optJSONArray("lines").toString())
                    .apply();
                GlomWidgetProvider.refreshAll(MainActivity.this);
            }catch(Exception ignored){}
        }
        @JavascriptInterface public void pickPhoto(){
            runOnUiThread(()->{
                try{
                    Intent i;
                    if(Build.VERSION.SDK_INT>=33){
                        i=new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES);
                    }else{
                        i=new Intent(Intent.ACTION_GET_CONTENT);
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                    }
                    i.setType("image/*");
                    startActivityForResult(i,REQ_PHOTO);
                }catch(Exception e){
                    try{
                        Intent i=new Intent(Intent.ACTION_GET_CONTENT);
                        i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("image/*");
                        startActivityForResult(i,REQ_PHOTO);
                    }catch(Exception x){ Toast.makeText(MainActivity.this,"No photo picker",Toast.LENGTH_SHORT).show(); }
                }
            });
        }

        // ===== v16: data protection — native mirror + daily snapshots =====
        // The JS side keeps dual localStorage slots; this native copy lives
        // in filesDir so even a wiped/corrupt WebView storage can be
        // restored from it on load. Writes are atomic (temp + rename), the
        // previous mirror is kept, and one snapshot per day is retained
        // (last 7) for Settings -> restore.
        private File mirrorFile(){ return new File(getFilesDir(),"glom-data-mirror.json"); }
        private File mirrorPrevFile(){ return new File(getFilesDir(),"glom-data-mirror-prev.json"); }
        private String readFileUtf8(File f){
            try{
                if(f==null||!f.exists()||f.length()==0)return "";
                FileInputStream is=new FileInputStream(f);
                ByteArrayOutputStream bos=new ByteArrayOutputStream();
                byte[] buf=new byte[8192]; int n;
                while((n=is.read(buf))>0)bos.write(buf,0,n);
                is.close();
                return new String(bos.toByteArray(),StandardCharsets.UTF_8);
            }catch(Exception e){ return ""; }
        }
        private boolean writeFileAtomic(File target,String content){
            try{
                File tmp=new File(target.getParentFile(),target.getName()+".tmp");
                FileOutputStream fos=new FileOutputStream(tmp);
                fos.write(content.getBytes(StandardCharsets.UTF_8));
                fos.getFD().sync(); fos.close();
                if(tmp.renameTo(target))return true;
                // rename over an existing file can fail on some filesystems:
                // fall back to copy, keeping the old file until the copy lands
                File bak=new File(target.getParentFile(),target.getName()+".bak");
                boolean hadOld=target.exists();
                if(hadOld&&!target.renameTo(bak))return false;
                if(tmp.renameTo(target)){ if(hadOld)bak.delete(); return true; }
                if(hadOld)bak.renameTo(target);
                return false;
            }catch(Exception e){ return false; }
        }
        private void dailySnapshot(String json){
            try{
                String day=new java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US)
                    .format(new java.util.Date());
                File snap=new File(getFilesDir(),"glom-snapshot-"+day+".json");
                if(!snap.exists())writeFileAtomic(snap,json);
                // keep the last 7 daily snapshots
                File[] files=getFilesDir().listFiles((d,name)->
                    name.startsWith("glom-snapshot-")&&name.endsWith(".json"));
                if(files!=null&&files.length>7){
                    java.util.Arrays.sort(files,(a,b)->a.getName().compareTo(b.getName()));
                    for(int i=0;i<files.length-7;i++)files[i].delete();
                }
            }catch(Exception ignored){}
        }
        @JavascriptInterface public boolean saveDataMirror(String json){
            try{
                if(json==null||json.length()<2)return false;
                // never let an empty/defaults payload replace a real mirror
                JSONObject incoming=new JSONObject(json);
                boolean incomingReal=incoming.optBoolean("onboarded",false)
                    ||(incoming.optJSONArray("schedule")!=null&&incoming.optJSONArray("schedule").length()>0)
                    ||(incoming.optJSONArray("homework")!=null&&incoming.optJSONArray("homework").length()>0);
                String current=readFileUtf8(mirrorFile());
                if(!incomingReal&&current.length()>2){
                    try{
                        JSONObject cur=new JSONObject(current);
                        boolean curReal=cur.optBoolean("onboarded",false)
                            ||(cur.optJSONArray("schedule")!=null&&cur.optJSONArray("schedule").length()>0)
                            ||(cur.optJSONArray("homework")!=null&&cur.optJSONArray("homework").length()>0);
                        if(curReal)return true; // protect the real mirror from an empty overwrite
                    }catch(Exception ignored){}
                }
                if(current.length()>2&&!current.equals(json))
                    writeFileAtomic(mirrorPrevFile(),current);
                boolean ok=writeFileAtomic(mirrorFile(),json);
                if(ok&&incomingReal)dailySnapshot(json);
                return ok;
            }catch(Exception ignored){ return false; }
        }
        @JavascriptInterface public String readDataMirror(){ return readFileUtf8(mirrorFile()); }
        @JavascriptInterface public String readDataMirrorPrev(){ return readFileUtf8(mirrorPrevFile()); }
        @JavascriptInterface public String listSnapshots(){
            try{
                JSONArray out=new JSONArray();
                File[] files=getFilesDir().listFiles((d,name)->
                    name.startsWith("glom-snapshot-")&&name.endsWith(".json"));
                if(files!=null){
                    java.util.Arrays.sort(files,(a,b)->b.getName().compareTo(a.getName()));
                    for(File f:files){
                        JSONObject o=new JSONObject();
                        o.put("name",f.getName());
                        o.put("date",f.getName().replace("glom-snapshot-","").replace(".json",""));
                        out.put(o);
                    }
                }
                return out.toString();
            }catch(Exception e){ return "[]"; }
        }
        @JavascriptInterface public String readSnapshot(String name){
            try{
                if(name==null||!name.startsWith("glom-snapshot-")||name.contains("/")||name.contains(".."))return "";
                return readFileUtf8(new File(getFilesDir(),name));
            }catch(Exception e){ return ""; }
        }
        // ===== v16: biometric unlock (PIN fallback stays in the WebView) =====
        @JavascriptInterface public boolean biometricAvailable(){
            try{
                if(Build.VERSION.SDK_INT>=30){
                    android.hardware.biometrics.BiometricManager bm=
                        getSystemService(android.hardware.biometrics.BiometricManager.class);
                    return bm!=null&&bm.canAuthenticate(
                        android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK)
                        ==android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS;
                }
                if(Build.VERSION.SDK_INT>=28){
                    android.hardware.fingerprint.FingerprintManager fm=
                        getSystemService(android.hardware.fingerprint.FingerprintManager.class);
                    return fm!=null&&fm.isHardwareDetected()&&fm.hasEnrolledFingerprints();
                }
            }catch(Exception ignored){}
            return false;
        }
        @JavascriptInterface public void biometricUnlock(final String title,final String subtitle){
            runOnUiThread(()->{
                try{
                    if(Build.VERSION.SDK_INT<28||!biometricAvailable()){
                        web.evaluateJavascript("window.__biometricResult&&window.__biometricResult(false)",null);
                        return;
                    }
                    android.hardware.biometrics.BiometricPrompt prompt=
                        new android.hardware.biometrics.BiometricPrompt.Builder(MainActivity.this)
                            .setTitle(title==null?"Glom":title)
                            .setSubtitle(subtitle==null?"":subtitle)
                            .setNegativeButton("PIN",getMainExecutor(),(d,w)->{
                                try{web.evaluateJavascript(
                                    "window.__biometricResult&&window.__biometricResult(false)",null);}
                                catch(Exception ignored){}
                            })
                            .build();
                    prompt.authenticate(new android.os.CancellationSignal(),getMainExecutor(),
                        new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback(){
                            @Override public void onAuthenticationSucceeded(
                                    android.hardware.biometrics.BiometricPrompt.AuthenticationResult r){
                                try{web.evaluateJavascript(
                                    "window.__biometricResult&&window.__biometricResult(true)",null);}
                                catch(Exception ignored){}
                            }
                            @Override public void onAuthenticationError(int code,CharSequence msg){
                                try{web.evaluateJavascript(
                                    "window.__biometricResult&&window.__biometricResult(false)",null);}
                                catch(Exception ignored){}
                            }
                        });
                }catch(Exception e){
                    try{web.evaluateJavascript(
                        "window.__biometricResult&&window.__biometricResult(false)",null);}
                    catch(Exception ignored){}
                }
            });
        }
        // ===== v21: announcements (notification + in-app dialog) =====
        @JavascriptInterface public void setAnnouncementProfile(String name,String lang){
            try{ AnnouncementReceiver.prefs(MainActivity.this).edit()
                .putString("name",name==null?"":name)
                .putString("lang",lang==null?"ar":lang).apply(); }catch(Exception ignored){}
        }
        @JavascriptInterface public void checkAnnouncement(){
            AnnouncementReceiver.check(MainActivity.this,false,o->{
                final String payload=o==null?"null":JSONObject.quote(o.toString());
                runOnUiThread(()->{ try{
                    web.evaluateJavascript(
                      "window.__announcementResult&&window.__announcementResult("+payload+")",null);
                }catch(Exception ignored){} });
            });
        }
        @JavascriptInterface public void fetchLatestAnnouncement(){
            AnnouncementReceiver.fetchLatest(MainActivity.this,o->{
                final String payload=o==null?"null":JSONObject.quote(o.toString());
                runOnUiThread(()->{ try{
                    web.evaluateJavascript(
                      "window.__latestAnnouncementResult&&window.__latestAnnouncementResult("+payload+")",null);
                }catch(Exception ignored){} });
            });
        }
        @JavascriptInterface public void announcementSeen(String id){
            try{ AnnouncementReceiver.markSeen(MainActivity.this,id); }catch(Exception ignored){}
        }
        @JavascriptInterface public String appVersion(){ return installedVersionName(); }
        @JavascriptInterface public int appVersionCode(){ return installedVersionCode(); }
        @JavascriptInterface public void checkForUpdates(boolean manual){ checkForUpdatesNative(manual); }
        @JavascriptInterface public void startUpdate(){ startUpdateNative(); }
        @JavascriptInterface public String systemTheme(){
            int m=getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            return m==android.content.res.Configuration.UI_MODE_NIGHT_YES?"dark":"light";
        }
    }
    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);
        if(res!=RESULT_OK||data==null||data.getData()==null) return;
        Uri uri=data.getData();
        try{
            if(req==REQ_PHOTO){
                android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();
                bounds.inJustDecodeBounds=true;
                InputStream bis=getContentResolver().openInputStream(uri);
                android.graphics.BitmapFactory.decodeStream(bis,null,bounds);
                if(bis!=null)bis.close();
                int sample=1;
                while(Math.max(bounds.outWidth,bounds.outHeight)/sample>1024)sample*=2;
                android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();
                opts.inSampleSize=sample;
                InputStream is=getContentResolver().openInputStream(uri);
                android.graphics.Bitmap bmp=android.graphics.BitmapFactory.decodeStream(is,null,opts);
                if(is!=null)is.close();
                if(bmp==null)throw new IOException("bad image");
                int max=256; /* profile picture only */
                float scale=Math.min(1f,(float)max/Math.max(bmp.getWidth(),bmp.getHeight()));
                if(scale<1f)bmp=android.graphics.Bitmap.createScaledBitmap(bmp,
                    Math.max(1,Math.round(bmp.getWidth()*scale)),
                    Math.max(1,Math.round(bmp.getHeight()*scale)),true);
                ByteArrayOutputStream bos=new ByteArrayOutputStream();
                bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG,82,bos);
                String dataUrl="data:image/jpeg;base64,"+Base64.encodeToString(bos.toByteArray(),Base64.NO_WRAP);
                web.evaluateJavascript("window.__photoPicked("+JSONObject.quote(dataUrl)+")",null);
                return;
            }
            if(req==REQ_EXPORT&&pendingExport!=null){
                OutputStream os=getContentResolver().openOutputStream(uri);
                os.write(pendingExport.getBytes(StandardCharsets.UTF_8)); os.close();
                Toast.makeText(this,"Glom backup saved ✓",Toast.LENGTH_SHORT).show();
            }else if(req==REQ_IMPORT){
                InputStream is=getContentResolver().openInputStream(uri);
                ByteArrayOutputStream bos=new ByteArrayOutputStream(); byte[] buf=new byte[8192]; int n;
                long totalRead=0;
                while((n=is.read(buf))>0){ totalRead+=n;
                    if(totalRead>20*1024*1024)throw new IOException("file too large");
                    bos.write(buf,0,n); } is.close();
                String json=new String(bos.toByteArray(),StandardCharsets.UTF_8);
                web.evaluateJavascript("window.__importData("+JSONObject.quote(json)+")",null);
            }
        }catch(Throwable e){ Toast.makeText(this,"Error: "+e.getMessage(),Toast.LENGTH_LONG).show(); }
    }
}
