package com.example.movietracker.utils;

import android.content.Context;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.movietracker.R;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.MobileAds;

/**
 * Banner AdMob untuk pengguna paket Gratis. Pengguna Plus tidak melihat iklan.
 * ID di bawah adalah ID UJI resmi Google. Ganti dengan ID produksi sebelum rilis.
 */
public final class AdsHelper {

    // ID uji resmi Google AdMob
    private static final String TEST_BANNER_UNIT = "ca-app-pub-3940256099942544/6300978111";
    private static final String BANNER_TAG = "movietracker_admob_banner";

    private AdsHelper() {
    }

    public static void initialize(Context context) {
        MobileAds.initialize(context, status -> {
            // Inisialisasi selesai; tidak ada yang perlu ditampilkan.
        });
    }

    public static boolean isPlus(Context context, int userId) {
        if (userId < 0) return false;
        return context.getSharedPreferences("features_" + userId, Context.MODE_PRIVATE)
                .getBoolean("plus", false);
    }

    /**
     * Menempelkan banner ke container. Container sebaiknya LinearLayout vertikal
     * dengan background @drawable/bg_ad_container.
     */
    public static void attachBanner(Context context, ViewGroup container, int userId) {
        if (context == null || container == null) return;

        if (isPlus(context, userId)) {
            container.removeAllViews();
            container.setVisibility(ViewGroup.GONE);
            return;
        }

        container.setVisibility(ViewGroup.VISIBLE);
        if (container.findViewWithTag(BANNER_TAG) != null) return;

        container.removeAllViews();

        TextView label = new TextView(context);
        label.setText("Iklan");
        label.setTextSize(9);
        label.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, 0, 0, 2);
        container.addView(label, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AdView adView = new AdView(context);
        adView.setTag(BANNER_TAG);
        adView.setAdUnitId(TEST_BANNER_UNIT);
        adView.setAdSize(AdSize.BANNER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        container.addView(adView, lp);
        adView.loadAd(new AdRequest.Builder().build());
    }
}
