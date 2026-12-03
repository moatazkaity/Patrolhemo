package com.petroli.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.app.DatePickerDialog;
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
import java.util.Calendar;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> uploadCallback;
    private static final int PICK_FILE = 123;
    private static final int SAVE_FILE = 124;
    private String pendingBackup;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        // Draw the window edge-to-edge, then keep the WebView inside the safe area.
        Window window = getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        window.getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(11, 23, 20));
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(11, 23, 20));
        FrameLayout.LayoutParams webParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        );
        root.addView(web, webParams);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int left, top, right, bottom;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                );
                left = bars.left; top = bars.top; right = bars.right; bottom = bars.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) web.getLayoutParams();
            lp.setMargins(left, top, right, bottom);
            web.setLayoutParams(lp);
            return insets;
        });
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
            @JavascriptInterface public void pickDate(String field, String currentValue) {
                if (!"from".equals(field) && !"to".equals(field)) return;
                runOnUiThread(() -> showDatePicker(field, currentValue));
            }
        }, "PetroliAndroid");
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (uploadCallback != null) uploadCallback.onReceiveValue(null);
                uploadCallback = callback;
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/json"); startActivityForResult(i,PICK_FILE); return true;
            }
        });
        setContentView(root);
        root.requestApplyInsets();
        web.loadUrl("file:///android_asset/index.html");
    }


    private void showDatePicker(String field, String currentValue) {
        Calendar cal = Calendar.getInstance();
        try {
            if (currentValue != null && currentValue.matches("\\d{4}-\\d{2}-\\d{2}")) {
                String[] parts = currentValue.split("-");
                cal.set(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]) - 1, Integer.parseInt(parts[2]));
            }
        } catch (Exception ignored) { }
        DatePickerDialog dialog = new DatePickerDialog(this, (picker, year, month, day) -> {
            String value = String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month + 1, day);
            String safeField = "from".equals(field) ? "from" : "to";
            web.evaluateJavascript("window.setPickedDate('" + safeField + "','" + value + "')", null);
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        dialog.show();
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
