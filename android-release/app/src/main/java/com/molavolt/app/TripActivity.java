package com.molavolt.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Opened from the web app's "Yola çık" with molavolt://trip?d=<trip json>. Starts {@link TripService}, which follows
 * the drive in the background and sends the charging-stop notifications, then opens the navigation link
 * (Google Maps) carried in the trip data.
 *
 * The service needs the app's own location permission and, on Android 13+, the notification permission. Without
 * them it used to stop silently and the driver got no notifications, so they are asked for here first.
 */
public class TripActivity extends Activity {
    private static final int REQ = 7;
    private String trip, maps;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Uri data = getIntent() != null ? getIntent().getData() : null;
        trip = data != null ? data.getQueryParameter("d") : null;
        if (trip != null) {
            try {
                maps = new org.json.JSONObject(trip).optString("maps", null);
            } catch (Exception ignored) {
                trip = null; // a broken trip must not block navigation
            }
        }
        if (trip == null) {
            go();
            return;
        }
        List<String> need = new ArrayList<>();
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION) && !granted(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            need.add(Manifest.permission.ACCESS_FINE_LOCATION);
            need.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (need.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            go();
        } else {
            requestPermissions(need.toArray(new String[0]), REQ);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ) go();
    }

    private boolean granted(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    /** Starts the trip service when allowed, then opens Google Maps and closes. */
    private void go() {
        if (trip != null) {
            boolean location = granted(Manifest.permission.ACCESS_FINE_LOCATION) || granted(Manifest.permission.ACCESS_COARSE_LOCATION);
            if (location) {
                try {
                    Intent service = new Intent(this, TripService.class)
                            .setAction(TripService.ACTION_START)
                            .putExtra(TripService.EXTRA_TRIP, trip);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(service);
                    else startService(service);
                    if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
                        Toast.makeText(this, "Bildirim izni kapalı: mola bildirimleri gösterilemez. Ayarlar > Uygulamalar > MolaVolt > Bildirimler'den açabilirsin.", Toast.LENGTH_LONG).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(this, "Yolculuk takibi başlatılamadı.", Toast.LENGTH_LONG).show();
                }
            } else {
                Toast.makeText(this, "Konum izni olmadan yolculuk takip edilemez. Ayarlar > Uygulamalar > MolaVolt > İzinler'den konuma izin ver.", Toast.LENGTH_LONG).show();
            }
        }
        if (maps != null && !maps.isEmpty()) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(maps)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) {
            }
        }
        finish();
    }
}
