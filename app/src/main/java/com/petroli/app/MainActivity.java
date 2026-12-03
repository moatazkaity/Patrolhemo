package com.petroli.app;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.ValueCallback;
import android.content.Intent;
import android.net.Uri;
import android.webkit.JavascriptInterface;
import android.util.Base64;
import android.content.Context;
import android.print.PrintAttributes;
import android.print.PrintManager;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> uploadCallback;
    private static final int PICK_FILE = 123;
    private static final int SAVE_FILE = 124;
    private String pendingBackup;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(true);
        web.getSettings().setAllowFileAccessFromFileURLs(false);
        web.getSettings().setAllowUniversalAccessFromFileURLs(false);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public void saveBackup(String contents) {
                runOnUiThread(() -> { pendingBackup = contents; Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/json"); i.putExtra(Intent.EXTRA_TITLE,"Petroli-backup.json"); startActivityForResult(i,SAVE_FILE); });
            }
            @JavascriptInterface public void printReport(String html) {
                runOnUiThread(() -> printHtmlReport(html));
            }
        }, "PetroliAndroid");
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (uploadCallback != null) uploadCallback.onReceiveValue(null);
                uploadCallback = callback;
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/json"); startActivityForResult(i,PICK_FILE); return true;
            }
        });
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    private void printHtmlReport(String html) {
        WebView printWeb = new WebView(this);
        printWeb.getSettings().setJavaScriptEnabled(false);
        printWeb.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                PrintManager manager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                if (manager != null) {
                    android.print.PrintDocumentAdapter adapter = view.createPrintDocumentAdapter("Petroli-Report");
                    manager.print("تقرير بترولي", adapter, new PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .setResolution(new PrintAttributes.Resolution("report", "report", 300, 300))
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS).build());
                }
            }
        });
        printWeb.loadDataWithBaseURL(null, html, "text/HTML", "UTF-8", null);
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if (requestCode == PICK_FILE) { if(uploadCallback != null) { uploadCallback.onReceiveValue(resultCode == RESULT_OK && data != null ? new Uri[]{data.getData()} : null); uploadCallback = null; } }
        if (requestCode == SAVE_FILE && resultCode == RESULT_OK && data != null && pendingBackup != null) {
            try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())) { if(out!=null)out.write(pendingBackup.getBytes(StandardCharsets.UTF_8)); } catch(Exception e) { android.widget.Toast.makeText(this,"تعذر حفظ النسخة",android.widget.Toast.LENGTH_LONG).show(); }
            pendingBackup = null;
        }
    }
    @Override public void onBackPressed() { if(web.canGoBack()) web.goBack(); else super.onBackPressed(); }
}
