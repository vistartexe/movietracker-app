package com.example.movietracker;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.example.movietracker.database.DatabaseHelper;
import com.example.movietracker.model.Movie;
import com.example.movietracker.network.TmdbClient;
import com.example.movietracker.network.TmdbMovie;
import com.example.movietracker.network.WatchProvider;
import com.example.movietracker.utils.AdsHelper;
import com.example.movietracker.utils.ChatHistoryStore;
import com.example.movietracker.utils.Constants;
import com.example.movietracker.utils.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Fitur Filter mood/durasi, AI Rekomendasi, dan Paket Plus.
 * Data film berasal dari API TMDB (lihat network/TmdbClient).
 */
public class FeatureActivity extends AppCompatActivity {
    private LinearLayout body;
    private int user;
    private SharedPreferences prefs;
    private DatabaseHelper db;
    private boolean busy;        // AI sedang memproses
    private boolean filterBusy;  // filter sedang memuat
    private int density;

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        user = getIntent().getIntExtra(Constants.EXTRA_USER_ID, -1);
        if (user < 0 || !new SessionManager(this).isLoggedIn()) {
            SessionManager.redirectToLogin(this);
            return;
        }
        density = (int) getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("features_" + user, MODE_PRIVATE);
        db = new DatabaseHelper(this);
        String mode = getIntent().getStringExtra("mode");
        if (mode == null) mode = "Filter";
        switch (mode) {
            case "Ai": ai(); break;
            case "Plus": plus(); break;
            default: filter();
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private int color(int res) {
        return ContextCompat.getColor(this, res);
    }

    // =========================================================================
    // KERANGKA HALAMAN
    // =========================================================================

    private void page(String title, String subtitle, int iconRes) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.bg_app);
        root.setFitsSystemWindows(true);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(10), dp(18), dp(22));
        scroll.addView(body, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll);

        LinearLayout adContainer = new LinearLayout(this);
        adContainer.setOrientation(LinearLayout.VERTICAL);
        adContainer.setGravity(Gravity.CENTER);
        adContainer.setBackgroundResource(R.drawable.bg_ad_container);
        adContainer.setPadding(dp(4), dp(4), dp(4), dp(4));
        adContainer.setVisibility(View.GONE);
        LinearLayout.LayoutParams adLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        adLp.setMargins(dp(12), dp(4), dp(12), dp(8));
        root.addView(adContainer, adLp);

        setContentView(root);
        AdsHelper.attachBanner(this, adContainer, user);

        // Header: kembali + brand
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        ImageButton back = new ImageButton(this);
        back.setImageResource(R.drawable.ic_arrow_back);
        back.setBackgroundResource(R.drawable.ui_touch_ripple);
        back.setColorFilter(color(R.color.text_primary));
        back.setContentDescription("Kembali");
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));

        TextView brand = new TextView(this);
        brand.setText("MovieTracker");
        brand.setTextColor(color(R.color.accent_orange));
        brand.setTextSize(13);
        brand.setTypeface(null, Typeface.BOLD);
        brand.setPadding(dp(8), 0, 0, 0);
        header.addView(brand);

        body.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Hero judul
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackgroundResource(R.drawable.bg_hero);
        hero.setPadding(dp(18), dp(18), dp(18), dp(18));
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroLp.topMargin = dp(8);
        body.addView(hero, heroLp);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setBackgroundResource(R.drawable.bg_glass);
        icon.setPadding(dp(10), dp(10), dp(10), dp(10));
        icon.setColorFilter(color(R.color.white));
        hero.addView(icon, new LinearLayout.LayoutParams(dp(50), dp(50)));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(color(R.color.white));
        tvTitle.setTextSize(24);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setPadding(0, dp(12), 0, 0);
        hero.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(this);
            tvSub.setText(subtitle);
            tvSub.setTextColor(0xFFFFE9D7);
            tvSub.setTextSize(13);
            tvSub.setLineSpacing(0, 1.08f);
            tvSub.setPadding(0, dp(5), 0, 0);
            hero.addView(tvSub);
        }
    }

    private TextView section(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color(R.color.text_primary));
        tv.setTextSize(16);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, dp(22), 0, dp(8));
        body.addView(tv);
        return tv;
    }

    private TextView hint(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color(R.color.text_secondary));
        tv.setTextSize(13);
        tv.setLineSpacing(0, 1.08f);
        tv.setPadding(0, dp(4), 0, dp(8));
        body.addView(tv);
        return tv;
    }

    private MaterialButton primaryButton(String text, int iconRes, Runnable action) {
        MaterialButton b = new MaterialButton(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setCornerRadius(dp(16));
        b.setMinHeight(dp(52));
        b.setTextSize(15);
        b.setTypeface(null, Typeface.BOLD);
        b.setTextColor(color(R.color.white));
        b.setBackgroundTintList(ColorStateList.valueOf(color(R.color.accent_red)));
        b.setIconTint(ColorStateList.valueOf(color(R.color.white)));
        if (iconRes != 0) b.setIconResource(iconRes);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private MaterialButton outlineButton(String text, int iconRes, Runnable action) {
        MaterialButton b = new MaterialButton(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setCornerRadius(dp(16));
        b.setMinHeight(dp(50));
        b.setTextSize(14);
        b.setTextColor(color(R.color.accent_orange));
        b.setBackgroundTintList(ColorStateList.valueOf(color(R.color.accent_soft)));
        b.setStrokeColor(ColorStateList.valueOf(color(R.color.accent_orange)));
        b.setStrokeWidth(dp(1));
        if (iconRes != 0) {
            b.setIconResource(iconRes);
            b.setIconTint(ColorStateList.valueOf(color(R.color.accent_orange)));
        }
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private void addButton(MaterialButton button) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        body.addView(button, lp);
    }

    private MaterialCardView messageCard(String text) {
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(color(R.color.surface));
        card.setRadius(dp(18));
        card.setCardElevation(0);
        card.setStrokeColor(color(R.color.divider));
        card.setStrokeWidth(dp(1));
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color(R.color.text_secondary));
        tv.setTextSize(13);
        tv.setLineSpacing(0, 1.1f);
        tv.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.addView(tv);
        return card;
    }

    private void detail(int movieId) {
        Intent i = new Intent(this, MovieDetailActivity.class);
        i.putExtra(Constants.EXTRA_USER_ID, user);
        i.putExtra(Constants.EXTRA_MOVIE_ID, movieId);
        startActivity(i);
    }

    // =========================================================================
    // FILTER MOOD & DURASI (film asli dari TMDB)
    // =========================================================================

    private void filter() {
        page("Filter Mood & Durasi", "Pilih suasana hati dan durasi tontonan. Kami carikan film yang paling pas.",
                R.drawable.ui_filter);

        section("1. Suasana hati");
        ChipGroup moodGroup = new ChipGroup(this);
        moodGroup.setSingleSelection(true);
        moodGroup.setSelectionRequired(true);
        String[] moodLabels = {"Semua", "😂 Ingin tertawa", "❤️ Romantis", "😱 Tegang", "🚀 Petualangan", "🤔 Penasaran"};
        for (int i = 0; i < moodLabels.length; i++) {
            Chip chip = makeChip(moodLabels[i], i);
            chip.setChecked(i == 0);
            moodGroup.addView(chip);
        }
        body.addView(moodGroup);

        section("2. Durasi tonton");
        ChipGroup durationGroup = new ChipGroup(this);
        durationGroup.setSingleSelection(true);
        durationGroup.setSelectionRequired(true);
        String[] durationLabels = {"Semua", "≤ 100 menit", "101–120 menit", "> 120 menit"};
        for (int i = 0; i < durationLabels.length; i++) {
            Chip chip = makeChip(durationLabels[i], i);
            chip.setChecked(i == 0);
            durationGroup.addView(chip);
        }
        body.addView(durationGroup);

        LinearLayout result = new LinearLayout(this);
        result.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams resultLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        resultLp.topMargin = dp(8);

        MaterialButton apply = primaryButton("Temukan film", R.drawable.ic_search,
                () -> applyFilter(result, selectedChip(moodGroup), selectedChip(durationGroup)));
        LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        applyLp.topMargin = dp(16);
        body.addView(apply, applyLp);
        body.addView(result, resultLp);

        hint("Hasil diambil langsung dari TMDB dan disimpan di perangkat agar bisa dibuka saat offline.");
    }

    private Chip makeChip(String text, int index) {
        Chip chip = new Chip(this);
        chip.setText(text);
        chip.setTag(index);
        chip.setCheckable(true);
        chip.setCheckedIconVisible(false);
        chip.setChipCornerRadius(dp(18));
        chip.setChipStrokeWidth(dp(1));
        chip.setChipStrokeColor(ColorStateList.valueOf(color(R.color.divider)));
        chip.setEnsureMinTouchTargetSize(false);
        chip.setChipStartPadding(dp(4));
        chip.setChipEndPadding(dp(4));

        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        chip.setChipBackgroundColor(new ColorStateList(states,
                new int[]{color(R.color.accent_soft), color(R.color.surface_elevated)}));
        chip.setTextColor(new ColorStateList(states,
                new int[]{color(R.color.accent_orange), color(R.color.text_secondary)}));
        return chip;
    }

    private int selectedChip(ChipGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof Chip && ((Chip) child).isChecked()) {
                Object tag = child.getTag();
                return tag instanceof Integer ? (Integer) tag : i;
            }
        }
        return 0;
    }

    private void applyFilter(LinearLayout result, int moodPos, int durPos) {
        if (filterBusy) return;
        result.removeAllViews();

        if (!TmdbClient.hasApiKey()) {
            result.addView(messageCard(TmdbClient.MSG_NO_KEY));
            return;
        }

        // Mood -> genre; durasi -> rentang runtime (menit) yang dikirim langsung ke TMDB
        final String[] moodGenres = {null, "Comedy", "Romance", "Horror", "Action", "Sci-Fi"};
        final String genre = moodGenres[Math.min(moodPos, moodGenres.length - 1)];
        final Integer minR = durPos == 2 ? Integer.valueOf(101) : (durPos == 3 ? Integer.valueOf(121) : null);
        final Integer maxR = durPos == 1 ? Integer.valueOf(100) : (durPos == 2 ? Integer.valueOf(120) : null);
        final String[] durLabels = {"", "≤ 100 menit", "101–120 menit", "> 120 menit"};
        final String durLabel = durLabels[Math.min(durPos, durLabels.length - 1)];

        filterBusy = true;
        result.addView(messageCard("Mencari film terbaik dari TMDB..."));
        TmdbClient.discover(TmdbClient.genreIdFor(genre), minR, maxR, 1, 2, new TmdbClient.Callback<List<TmdbMovie>>() {
            @Override
            public void onSuccess(List<TmdbMovie> list) {
                if (isFinishing() || isDestroyed()) return;
                filterBusy = false;
                result.removeAllViews();
                if (list.isEmpty()) {
                    result.addView(messageCard("Tidak ada film yang cocok. Coba suasana hati atau durasi lain."));
                    return;
                }
                db.upsertMovies(list, genre); // disimpan agar halaman detail, favorit, dan rating bisa dipakai
                for (int i = 0; i < Math.min(12, list.size()); i++) {
                    addResultCard(result, list.get(i), durLabel);
                }
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                filterBusy = false;
                result.removeAllViews();
                result.addView(messageCard(message));
            }
        });
    }

    private void addResultCard(LinearLayout result, TmdbMovie movie, String durLabel) {
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(color(R.color.surface));
        card.setRadius(dp(18));
        card.setCardElevation(0);
        card.setStrokeColor(color(R.color.divider));
        card.setStrokeWidth(dp(1));
        card.setClickable(true);
        card.setFocusable(true);
        card.setForeground(ContextCompat.getDrawable(this, R.drawable.ui_touch_ripple));

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(10);
        card.setLayoutParams(cardLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(10), dp(10), dp(10));

        ImageView poster = new ImageView(this);
        poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (movie.posterUrl != null && movie.posterUrl.startsWith("http")) {
            Glide.with(this).load(movie.posterUrl)
                    .placeholder(R.drawable.poster_action)
                    .error(R.drawable.poster_action)
                    .centerCrop()
                    .into(poster);
        } else {
            poster.setImageResource(R.drawable.poster_action);
        }
        row.addView(poster, new LinearLayout.LayoutParams(dp(62), dp(92)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, 0, 0);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(this);
        title.setText(movie.title);
        title.setTextColor(color(R.color.text_primary));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        title.setMaxLines(2);
        texts.addView(title);

        TextView meta = new TextView(this);
        String metaText = (movie.year > 0 ? String.valueOf(movie.year) : "");
        if (movie.genreLabel != null && !movie.genreLabel.isEmpty()) {
            metaText += (metaText.isEmpty() ? "" : " · ") + movie.genreLabel;
        }
        if (!durLabel.isEmpty()) metaText += " · " + durLabel;
        meta.setText(metaText);
        meta.setTextColor(color(R.color.text_secondary));
        meta.setTextSize(11);
        meta.setPadding(0, dp(3), 0, 0);
        texts.addView(meta);

        TextView rating = new TextView(this);
        rating.setText(String.format(Locale.getDefault(), "TMDB ★ %.1f", movie.voteAverage));
        rating.setTextColor(color(R.color.star_yellow));
        rating.setTextSize(12);
        rating.setTypeface(null, Typeface.BOLD);
        rating.setPadding(0, dp(6), 0, 0);
        texts.addView(rating);

        card.addView(row);
        card.setOnClickListener(v -> detail(movie.id));
        result.addView(card);
    }

    private int limit() { return prefs.getBoolean("plus", false) ? 50 : 5; }
    private String day() { return new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }
    private int used() { return prefs.getInt("ai_" + day(), 0); }

    // =========================================================================
    // PAKET PLUS
    // =========================================================================

    private void plus() {
        page("Paket Plus", "Buka pengalaman MovieTracker yang lebih lengkap dan bebas iklan.",
                R.drawable.ui_crown);

        boolean isPlus = prefs.getBoolean("plus", false);

        TextView status = new TextView(this);
        status.setText(isPlus ? "● Paket Plus aktif" : "● Paket Gratis");
        status.setTextColor(isPlus ? color(R.color.accent_gold) : color(R.color.text_secondary));
        status.setTextSize(13);
        status.setTypeface(null, Typeface.BOLD);
        status.setBackgroundResource(R.drawable.bg_chip_active);
        status.setPadding(dp(12), dp(7), dp(12), dp(7));
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(16);
        body.addView(status, statusLp);

        section("Pilih paketmu");
        LinearLayout plans = new LinearLayout(this);
        plans.setOrientation(LinearLayout.HORIZONTAL);
        plans.setGravity(Gravity.CENTER_VERTICAL);

        plans.addView(planCard("Gratis", "Rp0", new String[]{
                "5 rekomendasi AI/hari",
                "Film tren & favorit",
                "Didukung iklan"
        }, false, false), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams plusLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        plusLp.setMarginStart(dp(10));
        plans.addView(planCard("Plus", "Demo", new String[]{
                "50 rekomendasi AI/hari",
                "Tanpa iklan",
                "Akses semua fitur"
        }, true, isPlus), plusLp);
        body.addView(plans);

        section("Keuntungan Plus");
        addBenefit("50 permintaan AI rekomendasi setiap hari");
        addBenefit("Pengalaman tanpa iklan banner");
        addBenefit("Cocok untuk pencari film sejati");
        addBenefit("Fitur lain tetap bisa dipakai kapan saja");

        MaterialButton toggle = isPlus
                ? outlineButton("Kembali ke paket Gratis", R.drawable.ui_crown, () -> togglePlus(false))
                : primaryButton("Aktifkan Plus (demo)", R.drawable.ui_crown, () -> togglePlus(true));
        addButton(toggle);

        MaterialCardView note = messageCard("Prototipe: belum ada pembayaran nyata. Tombol di atas hanya mengubah status demo di perangkat ini. Iklan otomatis disembunyikan saat Plus aktif.");
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteLp.topMargin = dp(18);
        body.addView(note, noteLp);
    }

    private View planCard(String title, String price, String[] features, boolean highlight, boolean active) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(highlight ? R.drawable.bg_card_warm : R.drawable.ui_card);
        card.setPadding(dp(14), dp(16), dp(14), dp(16));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(highlight ? color(R.color.accent_gold) : color(R.color.text_primary));
        tvTitle.setTextSize(17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        card.addView(tvTitle);

        TextView tvPrice = new TextView(this);
        tvPrice.setText(price);
        tvPrice.setTextColor(color(R.color.text_primary));
        tvPrice.setTextSize(22);
        tvPrice.setTypeface(null, Typeface.BOLD);
        tvPrice.setPadding(0, dp(4), 0, dp(10));
        card.addView(tvPrice);

        for (String f : features) {
            TextView tv = new TextView(this);
            tv.setText((highlight ? "✓  " : "•  ") + f);
            tv.setTextColor(highlight ? color(R.color.text_primary) : color(R.color.text_secondary));
            tv.setTextSize(11);
            tv.setLineSpacing(0, 1.15f);
            tv.setPadding(0, dp(3), 0, dp(3));
            card.addView(tv);
        }

        if (active) {
            TextView badge = new TextView(this);
            badge.setText("AKTIF");
            badge.setTextColor(color(R.color.black));
            badge.setTextSize(9);
            badge.setTypeface(null, Typeface.BOLD);
            badge.setBackgroundResource(R.drawable.bg_chip_active);
            badge.setPadding(dp(7), dp(2), dp(7), dp(2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(8);
            card.addView(badge, lp);
        }
        return card;
    }

    private void addBenefit(String text) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));

        ImageView check = new ImageView(this);
        check.setImageResource(R.drawable.ic_check);
        check.setColorFilter(color(R.color.accent_orange));
        row.addView(check, new LinearLayout.LayoutParams(dp(20), dp(20)));

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color(R.color.text_primary));
        tv.setTextSize(14);
        tv.setPadding(dp(10), 0, 0, 0);
        row.addView(tv);
        body.addView(row);
    }

    private void togglePlus(boolean enabled) {
        prefs.edit().putBoolean("plus", enabled).apply();
        Toast.makeText(this, enabled ? "Paket Plus demo aktif. Iklan disembunyikan."
                : "Kembali ke paket Gratis.", Toast.LENGTH_SHORT).show();
        plus();
    }

    // =========================================================================
    // AI CHATBOT (riwayat disimpan)
    // =========================================================================

    private void ai() {
        LinearLayout mainLayout = new LinearLayout(this);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundResource(R.drawable.bg_app);
        mainLayout.setFitsSystemWindows(true);

        int p = dp(16);

        // Top Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setPadding(p, p, p, dp(10));
        header.setGravity(Gravity.CENTER_VERTICAL);

        ImageButton back = new ImageButton(this);
        back.setImageResource(R.drawable.ic_arrow_back);
        back.setBackgroundResource(R.drawable.ui_touch_ripple);
        back.setColorFilter(color(R.color.text_primary));
        back.setContentDescription("Kembali");
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout headerTitles = new LinearLayout(this);
        headerTitles.setOrientation(LinearLayout.VERTICAL);
        headerTitles.setPadding(dp(10), 0, 0, 0);
        headerTitles.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Asisten AI MovieTracker");
        tvTitle.setTextColor(color(R.color.text_primary));
        tvTitle.setTextSize(17);
        tvTitle.setTypeface(null, Typeface.BOLD);
        headerTitles.addView(tvTitle);

        TextView tvQuota = new TextView(this);
        tvQuota.setText("Kuota hari ini: " + used() + " / " + limit());
        tvQuota.setTextColor(color(R.color.accent_orange));
        tvQuota.setTextSize(11);
        headerTitles.addView(tvQuota);
        header.addView(headerTitles);

        TextView clear = new TextView(this);
        clear.setText("Hapus");
        clear.setTextColor(color(R.color.text_secondary));
        clear.setTextSize(11);
        clear.setPadding(dp(8), dp(8), dp(8), dp(8));
        clear.setOnClickListener(v -> confirmClearHistory());
        header.addView(clear);

        mainLayout.addView(header);

        // Scroll Area Percakapan
        ScrollView chatScroll = new ScrollView(this);
        chatScroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        chatScroll.setFillViewport(true);
        chatScroll.setHorizontalScrollBarEnabled(false);
        chatScroll.setVerticalScrollBarEnabled(false);

        LinearLayout chatContainer = new LinearLayout(this);
        chatContainer.setOrientation(LinearLayout.VERTICAL);
        chatContainer.setPadding(p, dp(6), p, dp(10));
        chatScroll.addView(chatContainer);
        mainLayout.addView(chatScroll);

        // Muat riwayat percakapan
        List<ChatHistoryStore.Message> history = ChatHistoryStore.load(this, user);
        if (history.isEmpty()) {
            addChatBubble(chatContainer, "🤖 Smart AI Assistant",
                    "Halo! Saya Asisten AI MovieTracker. Tanyakan rekomendasi film apa saja, atau pilih topik cepat di bawah ini!\n\nRiwayat percakapan akan tersimpan otomatis.", false);
        } else {
            TextView saved = new TextView(this);
            saved.setText("Riwayat percakapan tersimpan");
            saved.setTextColor(color(R.color.text_secondary));
            saved.setTextSize(10);
            saved.setGravity(Gravity.CENTER);
            saved.setPadding(0, dp(4), 0, dp(8));
            chatContainer.addView(saved);
            for (ChatHistoryStore.Message m : history) {
                addChatBubble(chatContainer, m.sender, m.text, m.user);
            }
        }

        // Suggestion Chips
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipContainer = new LinearLayout(this);
        chipContainer.setOrientation(LinearLayout.HORIZONTAL);
        chipContainer.setPadding(p, dp(4), p, dp(8));

        String[] suggestions = {"🎭 Film Komedi Lucu", "❤️ Romantis Ending Bahagia",
                "👻 Horror Terseram", "🚀 Sci-Fi Plot Twist"};

        for (String s : suggestions) {
            MaterialButton chip = new MaterialButton(this);
            chip.setText(s);
            chip.setAllCaps(false);
            chip.setTextSize(11);
            chip.setTextColor(color(R.color.accent_orange));
            chip.setBackgroundTintList(ColorStateList.valueOf(color(R.color.accent_soft)));
            chip.setStrokeColor(ColorStateList.valueOf(color(R.color.accent_orange)));
            chip.setStrokeWidth(dp(1));
            chip.setCornerRadius(dp(16));
            chip.setMinHeight(dp(38));
            chip.setOnClickListener(v -> sendChatMessage(s, chatContainer, chatScroll, tvQuota));
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipLp.setMarginEnd(dp(8));
            chipContainer.addView(chip, chipLp);
        }
        chipScroll.addView(chipContainer);
        mainLayout.addView(chipScroll);

        // Iklan untuk pengguna Gratis
        LinearLayout adContainer = new LinearLayout(this);
        adContainer.setOrientation(LinearLayout.VERTICAL);
        adContainer.setGravity(Gravity.CENTER);
        adContainer.setBackgroundResource(R.drawable.bg_ad_container);
        adContainer.setPadding(dp(4), dp(4), dp(4), dp(4));
        adContainer.setVisibility(View.GONE);
        mainLayout.addView(adContainer);
        AdsHelper.attachBanner(this, adContainer, user);

        // Bottom Input Area
        LinearLayout inputArea = new LinearLayout(this);
        inputArea.setOrientation(LinearLayout.HORIZONTAL);
        inputArea.setPadding(p, dp(8), p, p);
        inputArea.setGravity(Gravity.CENTER_VERTICAL);
        inputArea.setBackgroundColor(color(R.color.surface_elevated));

        EditText inputField = new EditText(this);
        inputField.setHint("Ketik pesan / rekomendasi film...");
        inputField.setTextColor(color(R.color.text_primary));
        inputField.setHintTextColor(color(R.color.text_secondary));
        inputField.setBackground(null);
        inputField.setPadding(dp(10), dp(8), dp(10), dp(8));
        inputField.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        inputArea.addView(inputField);

        MaterialButton btnSend = new MaterialButton(this);
        btnSend.setText("Kirim");
        btnSend.setAllCaps(false);
        btnSend.setCornerRadius(dp(14));
        btnSend.setTextColor(color(R.color.white));
        btnSend.setBackgroundTintList(ColorStateList.valueOf(color(R.color.accent_red)));
        btnSend.setIconResource(R.drawable.ui_spark);
        btnSend.setIconTint(ColorStateList.valueOf(color(R.color.white)));
        btnSend.setOnClickListener(v -> {
            String prompt = inputField.getText().toString().trim();
            if (!prompt.isEmpty()) {
                inputField.setText("");
                sendChatMessage(prompt, chatContainer, chatScroll, tvQuota);
            }
        });
        inputArea.addView(btnSend);

        mainLayout.addView(inputArea);
        setContentView(mainLayout);

        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void confirmClearHistory() {
        new androidx.appcompat.app.AlertDialog.Builder(this,
                com.google.android.material.R.style.ThemeOverlay_MaterialComponents_MaterialAlertDialog)
                .setTitle("Hapus riwayat?")
                .setMessage("Semua percakapan di halaman ini akan dihapus.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Hapus", (d, w) -> {
                    ChatHistoryStore.clear(this, user);
                    ai();
                })
                .show();
    }

    private void addChatBubble(LinearLayout container, String sender, String text, boolean isUser) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = dp(12);
        card.setPadding(p, dp(10), p, dp(10));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, dp(7), 0, dp(7));
        card.setLayoutParams(lp);

        GradientDrawable bg = new GradientDrawable();
        if (isUser) {
            bg.setColor(0xFF3A2116);
            bg.setStroke(dp(1), 0x66FFA133);
        } else {
            bg.setColor(color(R.color.surface));
            bg.setStroke(dp(1), color(R.color.divider));
        }
        bg.setCornerRadius(dp(16));
        card.setBackground(bg);

        TextView tvSender = new TextView(this);
        tvSender.setText(sender);
        tvSender.setTypeface(null, Typeface.BOLD);
        tvSender.setTextSize(12);
        tvSender.setTextColor(isUser ? color(R.color.accent_gold) : color(R.color.accent_orange));
        card.addView(tvSender);

        TextView tvText = new TextView(this);
        tvText.setText(text);
        tvText.setTextSize(14);
        tvText.setTextColor(color(R.color.text_primary));
        tvText.setLineSpacing(0, 1.08f);
        tvText.setPadding(0, dp(4), 0, 0);
        card.addView(tvText);

        if (isUser) {
            lp.setMarginStart(dp(38));
        } else {
            lp.setMarginEnd(dp(38));
        }

        container.addView(card);
    }

    // =========================================================================
    // AI REKOMENDASI: kata kunci -> genre -> film asli dari TMDB
    // =========================================================================
    private static boolean hasAny(String text, String... keys) {
        for (String k : keys) if (text.contains(k)) return true;
        return false;
    }

    private static String shorten(String s, int max) {
        if (s == null || s.trim().isEmpty()) return "Sinopsis belum tersedia.";
        s = s.trim();
        return s.length() <= max ? s : s.substring(0, max).trim() + "…";
    }

    private String generateAiResponse(String prompt) {
        String lower = prompt.toLowerCase(Locale.ROOT);
        String genre = null;
        String intro = "Berikut beberapa film populer pilihan untukmu:";

        if (hasAny(lower, "komedi", "lucu", "tertawa", "comedy")) {
            genre = "Comedy";
            intro = "Berikut rekomendasi film Komedi yang seru dan mengocok perut:";
        } else if (hasAny(lower, "romantis", "cinta", "romance")) {
            genre = "Romance";
            intro = "Berikut rekomendasi film Romantis penuh kisah manis dan emosional:";
        } else if (hasAny(lower, "horror", "horor", "seram", "takut")) {
            genre = "Horror";
            intro = "Berikut rekomendasi film Horror yang menegangkan:";
        } else if (hasAny(lower, "sci-fi", "scifi", "masa depan", "luar angkasa", "fiksi ilmiah")) {
            genre = "Sci-Fi";
            intro = "Berikut rekomendasi film Sci-Fi dengan ide cerita luar biasa:";
        } else if (hasAny(lower, "action", "aksi", "seru")) {
            genre = "Action";
            intro = "Berikut rekomendasi film Action dengan pertarungan sengit:";
        }

        StringBuilder sb = new StringBuilder(intro).append("\n\n");
        String error = null;
        boolean any = false;

        try {
            int page = 1 + new Random().nextInt(3); // halaman acak agar rekomendasi bervariasi
            List<TmdbMovie> list = TmdbClient.discoverSync(TmdbClient.genreIdFor(genre), null, null, page);
            Collections.shuffle(list);
            List<TmdbMovie> picks = new ArrayList<>(list.subList(0, Math.min(4, list.size())));
            db.upsertMovies(picks, genre);

            // Ambil data platform resmi secara paralel supaya jawaban AI tidak lama.
            List<String> providerLines = new ArrayList<>();
            if (!picks.isEmpty()) {
                ExecutorService pool = Executors.newFixedThreadPool(Math.min(4, picks.size()));
                List<Future<String>> futures = new ArrayList<>();
                for (TmdbMovie m : picks) {
                    futures.add(pool.submit(() -> providerNames(m.id)));
                }
                for (Future<String> future : futures) {
                    try {
                        providerLines.add(future.get(20, TimeUnit.SECONDS));
                    } catch (Exception e) {
                        providerLines.add("cek detail film untuk platform resmi.");
                    }
                }
                pool.shutdownNow();
            }

            for (int i = 0; i < picks.size(); i++) {
                TmdbMovie m = picks.get(i);
                any = true;
                sb.append("🎬 ").append(m.title);
                if (m.year > 0) sb.append(" (").append(m.year).append(")");
                sb.append("\n   Genre: ").append(m.genreLabel.isEmpty() ? "-" : m.genreLabel)
                        .append(" • TMDB ★ ").append(String.format(Locale.getDefault(), "%.1f", m.voteAverage)).append("\n");
                sb.append("   Sinopsis: ").append(shorten(m.overview, 180)).append("\n");
                sb.append("   Tonton di: ").append(providerLines.get(i)).append("\n\n");
            }
        } catch (IOException e) {
            error = e.getMessage();
        }

        if (!any) {
            // Tanpa internet / API key: pakai film yang pernah tersimpan di perangkat
            List<Movie> cached = genre != null ? db.getMoviesByGenre(genre) : db.getAllMovies();
            Collections.shuffle(cached);
            for (int i = 0; i < Math.min(3, cached.size()); i++) {
                Movie m = cached.get(i);
                any = true;
                sb.append("🎬 ").append(m.getTitle());
                if (m.getYear() > 0) sb.append(" (").append(m.getYear()).append(")");
                sb.append("\n   Genre: ").append(m.getGenre()).append("\n");
                sb.append("   Sinopsis: ").append(shorten(m.getSynopsis(), 180)).append("\n\n");
            }
            if (!any) {
                return "Maaf, belum bisa mengambil data film: " + (error != null ? error : "tidak ada data.");
            }
            sb.append("ℹ️ Menampilkan data tersimpan di perangkat (").append(error != null ? error : "offline").append(")\n\n");
        }

        sb.append("💡 Data film dari TMDB (themoviedb.org).");
        return sb.toString();
    }

    /** Ringkasan platform resmi untuk satu film, dipakai pada jawaban AI. */
    private String providerNames(int movieId) {
        try {
            List<WatchProvider> providers = TmdbClient.watchProvidersSync(movieId);
            if (providers == null || providers.isEmpty()) {
                return "belum ada data resmi di TMDB — coba cek Netflix, Vidio, Viu, atau HBO Max lewat tombol \"Tonton di mana\" di detail film.";
            }
            StringBuilder sb = new StringBuilder();
            int limit = Math.min(3, providers.size());
            for (int i = 0; i < limit; i++) {
                if (i > 0) sb.append(" • ");
                sb.append(providers.get(i).name);
            }
            return sb.toString();
        } catch (Exception e) {
            return "cek halaman detail film (data streaming butuh koneksi internet).";
        }
    }

    private void sendChatMessage(String prompt, LinearLayout chatContainer, ScrollView chatScroll, TextView tvQuota) {
        if (busy) return;
        if (used() >= limit()) {
            addChatBubble(chatContainer, "⚠️ Info Kuota", "Kuota harian habis (" + used() + "/" + limit() + "). Silakan coba lagi besok atau aktifkan Paket Plus.", false);
            chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
            return;
        }

        busy = true;
        // Tambahkan bubble user dan simpan ke riwayat
        addChatBubble(chatContainer, "Anda", prompt, true);
        ChatHistoryStore.append(this, user,
                new ChatHistoryStore.Message(true, "Anda", prompt));

        // Tambahkan bubble loading
        LinearLayout loadingCard = new LinearLayout(this);
        loadingCard.setOrientation(LinearLayout.VERTICAL);
        int p = dp(12);
        loadingCard.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(7), dp(38), dp(7));
        loadingCard.setLayoutParams(lp);

        GradientDrawable loadingBg = new GradientDrawable();
        loadingBg.setColor(color(R.color.surface));
        loadingBg.setCornerRadius(dp(16));
        loadingCard.setBackground(loadingBg);

        TextView tvLoad = new TextView(this);
        tvLoad.setText("🤖 Smart AI sedang mengetik...");
        tvLoad.setTextColor(color(R.color.text_secondary));
        tvLoad.setTextSize(13);
        loadingCard.addView(tvLoad);
        chatContainer.addView(loadingCard);

        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));

        new Thread(() -> {
            String answer = generateAiResponse(prompt); // mengambil data film asli dari TMDB

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                prefs.edit().putInt("ai_" + day(), used() + 1).apply();
                busy = false;
                chatContainer.removeView(loadingCard);
                addChatBubble(chatContainer, "🤖 Smart AI Assistant", answer, false);
                ChatHistoryStore.append(FeatureActivity.this, user,
                        new ChatHistoryStore.Message(false, "🤖 Smart AI Assistant", answer));
                tvQuota.setText("Kuota hari ini: " + used() + " / " + limit());
                chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
            });
        }).start();
    }
}
