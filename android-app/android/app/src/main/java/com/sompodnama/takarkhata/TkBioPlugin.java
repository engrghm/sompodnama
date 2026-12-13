package com.sompodnama.takarkhata;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;
import android.provider.Settings;
import androidx.annotation.RequiresApi;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.util.concurrent.Executor;

/**
 * The fingerprint lock's bridge to the page. It shows the phone's own fingerprint check (Android's BiometricPrompt,
 * Android 9 and later) and says whether it matched. The page keeps the setting and the PIN, which stays the way in
 * when the finger is not read; nothing about the finger is stored here or by the page.
 */
@CapacitorPlugin(name = "TkBio")
public class TkBioPlugin extends Plugin {

    // codes newer than Android 9, by value
    private static final int ERROR_NEGATIVE_BUTTON = 13;
    private static final int ERROR_SECURITY_UPDATE_REQUIRED = 15; // Android 11

    // the check now on screen; only touched on the main thread
    private CancellationSignal running;

    /** {available, reason}; reason: "ok", "not_enrolled", "no_hardware", "unavailable", "update" or "old_android". */
    @PluginMethod
    public void info(PluginCall call) {
        String reason = state();
        JSObject r = new JSObject();
        r.put("available", "ok".equals(reason));
        r.put("reason", reason);
        call.resolve(r);
    }

    private String state() {
        boolean sensor = getContext().getPackageManager().hasSystemFeature(PackageManager.FEATURE_FINGERPRINT);
        if (Build.VERSION.SDK_INT >= 29) return stateQ();
        // Android 9 cannot say whether a finger is enrolled; the check itself says so ("not_enrolled")
        if (Build.VERSION.SDK_INT >= 28) return sensor ? "ok" : "no_hardware";
        return sensor ? "old_android" : "no_hardware";
    }

    @RequiresApi(29)
    private String stateQ() {
        BiometricManager bm = getContext().getSystemService(BiometricManager.class);
        if (bm == null) return "no_hardware";
        int s = Build.VERSION.SDK_INT >= 30 ? bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) : bm.canAuthenticate();
        if (s == BiometricManager.BIOMETRIC_SUCCESS) return "ok";
        if (s == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) return "not_enrolled";
        if (s == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE) return "no_hardware";
        if (s == ERROR_SECURITY_UPDATE_REQUIRED) return "update";
        return "unavailable";
    }

    /**
     * Shows the phone's fingerprint check with the page's words ({title, subtitle, cancel}: cancel is the button that
     * goes back to the PIN). Resolves {ok: true}, or {ok: false, reason, message}; it never rejects.
     */
    @PluginMethod
    public void verify(PluginCall call) {
        String title = call.getString("title", "টাকার খাতা");
        String subtitle = call.getString("subtitle", "");
        String cancel = call.getString("cancel", "বাতিল");
        Activity act = getActivity();
        if (Build.VERSION.SDK_INT < 28 || act == null) {
            call.resolve(fail(act == null ? "unavailable" : "old_android", ""));
            return;
        }
        act.runOnUiThread(() -> {
            if (running != null) {
                call.resolve(fail("busy", ""));
                return;
            }
            if (Build.VERSION.SDK_INT >= 28) show(act, call, title, subtitle, cancel);
        });
    }

    @RequiresApi(28)
    private void show(Activity act, PluginCall call, String title, String subtitle, String cancel) {
        Executor main = act.getMainExecutor();
        CancellationSignal cs = new CancellationSignal();
        boolean[] done = { false };
        running = cs;
        try {
            BiometricPrompt.Builder b = new BiometricPrompt.Builder(act)
                .setTitle(title)
                .setNegativeButton(cancel, main, (dialog, which) -> settle(call, cs, done, fail("pin", "")));
            if (!subtitle.isEmpty()) b.setSubtitle(subtitle);
            // a face (where the phone allows it) opens at once, without a second "confirm" tap
            if (Build.VERSION.SDK_INT >= 29) b.setConfirmationRequired(false);
            if (Build.VERSION.SDK_INT >= 30) b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK);
            b.build().authenticate(cs, main, new BiometricPrompt.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    JSObject r = new JSObject();
                    r.put("ok", true);
                    settle(call, cs, done, r);
                }

                @Override
                public void onAuthenticationError(int code, CharSequence msg) {
                    settle(call, cs, done, fail(reason(code), msg == null ? "" : msg.toString()));
                }
                // onAuthenticationFailed (a finger that did not match): the phone's own dialog says so and waits for another try
            });
        } catch (RuntimeException e) {
            settle(call, cs, done, fail("error", String.valueOf(e.getMessage())));
        }
    }

    private void settle(PluginCall call, CancellationSignal cs, boolean[] done, JSObject r) {
        if (done[0]) return;
        done[0] = true;
        if (running == cs) running = null;
        call.resolve(r);
    }

    @RequiresApi(28)
    private static String reason(int code) {
        switch (code) {
            case BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED: // Back, or a tap beside the dialog
                return "cancel";
            case ERROR_NEGATIVE_BUTTON:
                return "pin";
            case BiometricPrompt.BIOMETRIC_ERROR_CANCELED: // the app went to the background, or something else took the sensor
                return "system";
            case BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT: // too many tries: for about 30 seconds
                return "lockout";
            case BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT: // until the phone's own screen lock is used
                return "lockout_permanent";
            case BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS:
                return "not_enrolled";
            case BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT:
                return "no_hardware";
            case BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE:
                return "unavailable";
            case BiometricPrompt.BIOMETRIC_ERROR_TIMEOUT:
                return "timeout";
            case ERROR_SECURITY_UPDATE_REQUIRED:
                return "update";
            default:
                return "error";
        }
    }

    private static JSObject fail(String reason, String message) {
        JSObject r = new JSObject();
        r.put("ok", false);
        r.put("reason", reason);
        r.put("message", message);
        return r;
    }

    /** Takes the check off the screen when the page no longer needs it; that verify call then resolves "system". */
    @PluginMethod
    public void cancel(PluginCall call) {
        Activity act = getActivity();
        if (act != null) act.runOnUiThread(() -> {
            if (running != null) running.cancel();
        });
        call.resolve();
    }

    /** Opens the phone's own screen for adding a fingerprint (or else its security settings); resolves {opened}. */
    @PluginMethod
    public void enroll(PluginCall call) {
        Activity act = getActivity();
        boolean opened = false;
        if (act != null) {
            if (Build.VERSION.SDK_INT >= 30) {
                Intent i = new Intent(Settings.ACTION_BIOMETRIC_ENROLL);
                i.putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, BiometricManager.Authenticators.BIOMETRIC_WEAK);
                opened = open(act, i);
            } else if (Build.VERSION.SDK_INT >= 28) {
                opened = open(act, new Intent(Settings.ACTION_FINGERPRINT_ENROLL));
            }
            if (!opened) opened = open(act, new Intent(Settings.ACTION_SECURITY_SETTINGS));
            if (!opened) opened = open(act, new Intent(Settings.ACTION_SETTINGS));
        }
        JSObject r = new JSObject();
        r.put("opened", opened);
        call.resolve(r);
    }

    private static boolean open(Activity act, Intent i) {
        try {
            act.startActivity(i);
            return true;
        } catch (RuntimeException e) {
            return false; // no such screen on this phone
        }
    }
}
