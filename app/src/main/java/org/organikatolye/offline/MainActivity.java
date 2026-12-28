package org.organikatolye.offline;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.AtomicFile;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import org.json.JSONObject;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** All lesson assets are packaged inside the APK. No INTERNET permission. */
public class MainActivity extends Activity {
 private static final String HOST="appassets.androidplatform.net";
 private static final int EXPORT=101, IMPORT=102, MAX_BYTES=8*1024*1024;
 private WebView web;
 private AtomicFile store;
 private String pendingExport;

 @Override public void onCreate(Bundle savedInstanceState) {
  super.onCreate(savedInstanceState);
  store=new AtomicFile(new File(getFilesDir(),"progress.json"));
  FrameLayout container=new FrameLayout(this);
  container.setBackgroundColor(Color.rgb(244,243,235));
  web=new WebView(this);web.setBackgroundColor(Color.rgb(244,243,235));
  container.addView(web,new FrameLayout.LayoutParams(-1,-1));
  setContentView(container);
  if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
  else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  container.setOnApplyWindowInsetsListener((view,insets)->{
   if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()),ime=insets.getInsets(WindowInsets.Type.ime());view.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,ime.bottom));}
   else view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
   return insets;
  });
  container.requestApplyInsets();
  WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setSupportZoom(false);settings.setBuiltInZoomControls(false);settings.setTextZoom(100);settings.setMediaPlaybackRequiresUserGesture(true);
  web.addJavascriptInterface(new NativeBridge(),"Native");
  web.setWebChromeClient(new WebChromeClient());
  web.setWebViewClient(new WebViewClient(){
   @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest request){
    Uri uri=request.getUrl();
    if("https".equals(uri.getScheme())&&HOST.equals(uri.getHost())&&uri.getPath()!=null&&uri.getPath().startsWith("/assets/")){
     String path=uri.getPath().substring(8);
     if(path.matches("[a-zA-Z0-9._-]+")&&!path.contains(".."))try{
      String mime=path.endsWith(".html")?"text/html":path.endsWith(".css")?"text/css":path.endsWith(".js")?"application/javascript":"application/octet-stream";
      return new WebResourceResponse(mime,"UTF-8",getAssets().open(path));
     }catch(Exception e){return emptyResponse();}
    }
    return emptyResponse();
   }
   @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){
    Uri uri=request.getUrl();if(HOST.equals(uri.getHost()))return false;
    return true;
   }
  });
  web.loadUrl("https://"+HOST+"/assets/index.html");
 }
 private WebResourceResponse emptyResponse(){return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));}
 private void notice(String text){runOnUiThread(()->web.evaluateJavascript("window.nativeNotice("+JSONObject.quote(text)+")",null));}
 private byte[] readBounded(InputStream input)throws Exception{
  ByteArrayOutputStream output=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;while((n=input.read(buffer))!=-1){if(output.size()+n>MAX_BYTES)throw new Exception("Yedek çok büyük.");output.write(buffer,0,n);}return output.toByteArray();
 }
 public class NativeBridge {
  @JavascriptInterface public String getState(){synchronized(store){try(InputStream input=store.openRead()){return new String(readBounded(input),StandardCharsets.UTF_8);}catch(Exception e){return "";}}}
  @JavascriptInterface public boolean saveState(String json){
   if(json==null||json.length()>MAX_BYTES)return false;
   synchronized(store){FileOutputStream output=null;try{byte[] bytes=json.getBytes(StandardCharsets.UTF_8);if(bytes.length>MAX_BYTES)return false;output=store.startWrite();output.write(bytes);store.finishWrite(output);return true;}catch(Exception e){if(output!=null)store.failWrite(output);return false;}}
  }
  @JavascriptInterface public void exportBackup(String json){
   if(json==null||json.length()>MAX_BYTES){notice("Yedek çok büyük.");return;}pendingExport=json;
   runOnUiThread(()->{try{Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType("application/json");intent.putExtra(Intent.EXTRA_TITLE,"Organik_Atolye_Yedek.json");startActivityForResult(intent,EXPORT);}catch(Exception e){pendingExport=null;notice("Dosya kaydetme ekranı açılamadı.");}});
  }
  @JavascriptInterface public void importBackup(){runOnUiThread(()->{try{Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType("*/*");intent.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/plain","application/octet-stream"});startActivityForResult(intent,IMPORT);}catch(Exception e){notice("Dosya seçme ekranı açılamadı.");}});}
 }
 @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
  super.onActivityResult(requestCode,resultCode,data);
  if(resultCode!=RESULT_OK||data==null||data.getData()==null){if(requestCode==EXPORT)pendingExport=null;return;}
  try{Uri uri=data.getData();
   if(requestCode==EXPORT&&pendingExport!=null){try(OutputStream output=getContentResolver().openOutputStream(uri)){output.write(pendingExport.getBytes(StandardCharsets.UTF_8));}pendingExport=null;notice("Yedek dosyası kaydedildi.");}
   else if(requestCode==IMPORT){String raw;try(InputStream input=getContentResolver().openInputStream(uri)){raw=new String(readBounded(input),StandardCharsets.UTF_8);}web.evaluateJavascript("window.importBackup("+JSONObject.quote(raw)+")",null);}
  }catch(Exception e){pendingExport=null;notice("Dosya işlemi tamamlanamadı.");}
 }
 @Override public void onBackPressed(){web.evaluateJavascript("window.handleAndroidBack ? window.handleAndroidBack() : false",value->{if(!"true".equals(value))finish();});}
 @Override protected void onDestroy(){if(web!=null){web.removeJavascriptInterface("Native");web.destroy();}super.onDestroy();}
}
