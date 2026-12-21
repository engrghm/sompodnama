package com.sompodnama.takarkhata;

import android.os.Bundle;
import android.webkit.WebView;
import androidx.activity.OnBackPressedCallback;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // the home screen widget's bridge to the page (figures in, "+ আয়" / "− ব্যয়" taps out)
        registerPlugin(TkWidgetPlugin.class);
        // the fingerprint lock: the phone's own fingerprint check, asked by the page's PIN screen
        registerPlugin(TkBioPlugin.class);
        // targets and coin price alarms: the page hands over what to watch, the phone checks prices while the app is closed
        registerPlugin(TkGoalPlugin.class);
        // a widget tap is acted on once: an activity rebuilt from saved state does not open the form again
        if (savedInstanceState != null && getIntent() != null) getIntent().removeExtra(TkWidgetProvider.EXTRA_ADD);
        super.onCreate(savedInstanceState);
        // The phone's font size setting reaches the page as the WebView's text zoom (WebView starts it at the
        // setting's scale). A setting smaller than normal shrinks the text inside buttons and boxes that keep their
        // size, so the screens look empty; the text therefore never goes below the size the page is drawn for.
        // Larger settings are kept, for people who need bigger text (the page reflows for them).
        WebView page = getBridge() != null ? getBridge().getWebView() : null;
        if (page != null && page.getSettings().getTextZoom() < 100) page.getSettings().setTextZoom(100);
        // The phone's Back button walks the page's own history first: the page adds one step for every
        // sheet, menu or window it opens and one for every tab, so Back closes what is open, then returns
        // to the previous tab, and leaves the app only when there is nothing left to go back to.
        getOnBackPressedDispatcher().addCallback(
            this,
            new OnBackPressedCallback(true) {
                @Override
                public void handleOnBackPressed() {
                    WebView webView = getBridge() != null ? getBridge().getWebView() : null;
                    if (webView != null && webView.canGoBack()) {
                        webView.goBack();
                        return;
                    }
                    // nothing to go back to: hand Back to Android, as before
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                }
            }
        );
    }
}
