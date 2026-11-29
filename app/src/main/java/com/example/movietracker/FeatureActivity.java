package com.example.movietracker;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.example.movietracker.database.DatabaseHelper;
import com.example.movietracker.model.Movie;
import com.example.movietracker.network.TmdbClient;
import com.example.movietracker.network.TmdbMovie;
import com.example.movietracker.utils.Constants;
import com.example.movietracker.utils.SessionManager;
import com.google.android.material.button.MaterialButton;
import java.io.IOException;
import java.util.*;

/**
 * Fitur tambahan: Filter mood/durasi, AI Rekomendasi, dan Paket Plus.
 * Data film berasal dari API TMDB (lihat network/TmdbClient).
 */
public class FeatureActivity extends AppCompatActivity {
    private LinearLayout body;
    private int user;
    private SharedPreferences prefs;
    private DatabaseHelper db;
    private boolean busy;        // AI sedang memproses
    private boolean filterBusy;  // filter sedang memuat

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        user = getIntent().getIntExtra(Constants.EXTRA_USER_ID, -1);
        if (user < 0 || !new SessionManager(this).isLoggedIn()) {
            SessionManager.redirectToLogin(this);
            return;
        }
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

    private void page(String title) {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(androidx.core.content.ContextCompat.getColor(this, R.color.bg_dark));
        scroll.setFitsSystemWindows(true);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        body.setPadding(pad, pad, pad, pad);
        scroll.addView(body);
        setContentView(scroll);
        button("← Kembali", () -> finish());
        TextView t = label(title);
        t.setTextSize(24);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE);
        t.setTextSize(15);
        t.setPadding(0, 12, 0, 12);
        t.setText(s);
        body.addView(t);
        return t;
    }

    private void button(String s, Runnable action) {
        MaterialButton b = new MaterialButton(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setCornerRadius((int) (14 * getResources().getDisplayMetrics().density));
        b.setMinHeight((int) (52 * getResources().getDisplayMetrics().density));
        if (s.equals("← Kembali")) b.setIconResource(R.drawable.ic_arrow_back);
        else if (s.contains("Suka")) b.setIconResource(R.drawable.ui_heart);
        else if (s.equals("Kirim")) b.setIconResource(R.drawable.ui_spark);
        else if (s.contains("filter") || s.contains("Filter")) b.setIconResource(R.drawable.ui_filter);
        b.setOnClickListener(v -> action.run());
        body.addView(b);
    }

    private EditText input(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(Color.LTGRAY);
        body.addView(e);
        return e;
    }

    private Spinner spinner(String... items) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items);
        s.setAdapter(a);
        s.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.LTGRAY));
        body.addView(s);
        return s;
    }

    private void detail(int movieId) {
        Intent i = new Intent(this, MovieDetailActivity.class);
        i.putExtra(Constants.EXTRA_USER_ID, user);
        i.putExtra(Constants.EXTRA_MOVIE_ID, movieId);
        startActivity(i);
    }

    private TextView plainText(String s) {
        TextView t = new TextView(this);
        t.setTextColor(Color.WHITE);
        t.setPadding(0, 12, 0, 12);
        t.setText(s);
        return t;
    }

    // =========================================================================
    // FILTER MOOD & DURASI (film asli dari TMDB)
    // =========================================================================
    private void filter() {
        page("Filter mood dan durasi");
        label("Suasana hati");
        Spinner mood = spinner("Semua", "Ingin tertawa", "Romantis", "Tegang", "Petualangan", "Penasaran");
        label("Durasi");
        Spinner duration = spinner("Semua", "≤ 100 menit", "101–120 menit", "> 120 menit");
        LinearLayout result = new LinearLayout(this);
        result.setOrientation(LinearLayout.VERTICAL);
        button("Terapkan filter", () -> applyFilter(result, mood.getSelectedItemPosition(), duration.getSelectedItemPosition()));
        body.addView(result);
    }

    private void applyFilter(LinearLayout result, int moodPos, int durPos) {
        if (filterBusy) return;
        result.removeAllViews();

        if (!TmdbClient.hasApiKey()) {
            result.addView(plainText(TmdbClient.MSG_NO_KEY));
            return;
        }

        // Mood -> genre; durasi -> rentang runtime (menit) yang dikirim langsung ke TMDB
        final String[] moodGenres = {null, "Comedy", "Romance", "Horror", "Action", "Sci-Fi"};
        final String genre = moodGenres[moodPos];
        final Integer minR = durPos == 2 ? Integer.valueOf(101) : (durPos == 3 ? Integer.valueOf(121) : null);
        final Integer maxR = durPos == 1 ? Integer.valueOf(100) : (durPos == 2 ? Integer.valueOf(120) : null);
        final String[] durLabels = {"", "≤ 100 menit", "101–120 menit", "> 120 menit"};
        final String durLabel = durLabels[durPos];

        filterBusy = true;
        result.addView(plainText("Memuat film dari TMDB..."));
        TmdbClient.discover(TmdbClient.genreIdFor(genre), minR, maxR, 1, 1, new TmdbClient.Callback<List<TmdbMovie>>() {
            @Override
            public void onSuccess(List<TmdbMovie> list) {
                if (isFinishing() || isDestroyed()) return;
                filterBusy = false;
                result.removeAllViews();
                if (list.isEmpty()) {
                    result.addView(plainText("Tidak ada film yang cocok."));
                    return;
                }
                db.upsertMovies(list, genre); // disimpan agar halaman detail, favorit, dan rating bisa dipakai
                for (TmdbMovie m : list) {
                    MaterialButton b = new MaterialButton(FeatureActivity.this);
                    b.setAllCaps(false);
                    String text = m.title + (m.year > 0 ? " (" + m.year + ")" : "")
                            + " • ★ " + String.format(Locale.getDefault(), "%.1f", m.voteAverage);
                    if (!durLabel.isEmpty()) text += " • " + durLabel;
                    b.setText(text);
                    b.setOnClickListener(v -> detail(m.id));
                    result.addView(b);
                }
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                filterBusy = false;
                result.removeAllViews();
                result.addView(plainText(message));
            }
        });
    }

    private int limit() { return prefs.getBoolean("plus", false) ? 50 : 5; }
    private String day() { return new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }
    private int used() { return prefs.getInt("ai_" + day(), 0); }

    private void plus() {
        page("Paket Plus — prototipe");
        label("Gratis: 5 permintaan AI/hari\nPlus demo: 50 permintaan AI/hari\nTidak ada pembayaran atau iklan aktif pada prototipe ini.");
        label("Status: " + (prefs.getBoolean("plus", false) ? "Plus demo" : "Gratis"));
        button("Ubah paket demo", () -> {
            prefs.edit().putBoolean("plus", !prefs.getBoolean("plus", false)).apply();
            plus();
        });
    }

    private void ai() {
        // Layout Root Room Percakapan AI
        LinearLayout mainLayout = new LinearLayout(this);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(androidx.core.content.ContextCompat.getColor(this, R.color.bg_dark));
        mainLayout.setFitsSystemWindows(true);

        int density = (int) getResources().getDisplayMetrics().density;
        int p = 16 * density;

        // Top Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setPadding(p, p, p, 12 * density);
        header.setGravity(Gravity.CENTER_VERTICAL);

        MaterialButton btnBack = new MaterialButton(this);
        btnBack.setText("← Kembali");
        btnBack.setAllCaps(false);
        btnBack.setCornerRadius(12 * density);
        btnBack.setIconResource(R.drawable.ic_arrow_back);
        btnBack.setOnClickListener(v -> finish());
        header.addView(btnBack);

        LinearLayout headerTitles = new LinearLayout(this);
        headerTitles.setOrientation(LinearLayout.VERTICAL);
        headerTitles.setPadding(12 * density, 0, 0, 0);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        headerTitles.setLayoutParams(titleLp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("💬 Room Percakapan AI");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(17);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        headerTitles.addView(tvTitle);

        TextView tvQuota = new TextView(this);
        tvQuota.setText("Kuota hari ini: " + used() + " / " + limit());
        tvQuota.setTextColor(Color.LTGRAY);
        tvQuota.setTextSize(12);
        headerTitles.addView(tvQuota);

        header.addView(headerTitles);
        mainLayout.addView(header);

        // Scroll Area Percakapan
        ScrollView chatScroll = new ScrollView(this);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f);
        chatScroll.setLayoutParams(scrollParams);

        LinearLayout chatContainer = new LinearLayout(this);
        chatContainer.setOrientation(LinearLayout.VERTICAL);
        chatContainer.setPadding(p, 8 * density, p, 8 * density);
        chatScroll.addView(chatContainer);
        mainLayout.addView(chatScroll);

        // Pesan Selamat Datang AI
        addChatBubble(chatContainer, "🤖 Smart AI Assistant", "Halo! Saya Asisten AI MovieTracker. Tanyakan rekomendasi film apa saja, atau pilih topik cepat di bawah ini!", false);

        // Suggestion Chips (Rekomendasi Cepat)
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipContainer = new LinearLayout(this);
        chipContainer.setOrientation(LinearLayout.HORIZONTAL);
        chipContainer.setPadding(p, 4 * density, p, 8 * density);

        String[] suggestions = {"🎭 Film Komedi Lucu", "❤️ Romantis Ending Bahagia", "👻 Horror Terseram", "🚀 Sci-Fi Plot Twist"};

        for (String s : suggestions) {
            MaterialButton chip = new MaterialButton(this);
            chip.setText(s);
            chip.setAllCaps(false);
            chip.setTextSize(12);
            chip.setTextColor(Color.parseColor("#38BDF8"));
            chip.setCornerRadius(16 * density);
            chip.setOnClickListener(v -> sendChatMessage(s, chatContainer, chatScroll, tvQuota));
            chipContainer.addView(chip);
        }
        chipScroll.addView(chipContainer);
        mainLayout.addView(chipScroll);

        // Bottom Input Area
        LinearLayout inputArea = new LinearLayout(this);
        inputArea.setOrientation(LinearLayout.HORIZONTAL);
        inputArea.setPadding(p, 8 * density, p, p);
        inputArea.setGravity(Gravity.CENTER_VERTICAL);
        inputArea.setBackgroundColor(Color.parseColor("#1E293B"));

        EditText inputField = new EditText(this);
        inputField.setHint("Ketik pesan / rekomendasi film...");
        inputField.setTextColor(Color.WHITE);
        inputField.setHintTextColor(Color.LTGRAY);
        inputField.setBackground(null);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        inputField.setLayoutParams(inputParams);
        inputArea.addView(inputField);

        MaterialButton btnSend = new MaterialButton(this);
        btnSend.setText("Kirim");
        btnSend.setAllCaps(false);
        btnSend.setCornerRadius(12 * density);
        btnSend.setIconResource(R.drawable.ui_spark);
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
    }

    private void addChatBubble(LinearLayout container, String sender, String text, boolean isUser) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (12 * getResources().getDisplayMetrics().density);
        card.setPadding(p, p, p, p);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, 8, 0, 8);
        card.setLayoutParams(lp);

        if (isUser) {
            card.setBackgroundColor(Color.parseColor("#1E293B"));
        } else {
            card.setBackgroundColor(Color.parseColor("#1F1F2E"));
        }

        TextView tvSender = new TextView(this);
        tvSender.setText(sender);
        tvSender.setTypeface(null, android.graphics.Typeface.BOLD);
        tvSender.setTextSize(13);
        tvSender.setTextColor(isUser ? Color.parseColor("#38BDF8") : Color.parseColor("#A78BFA"));
        card.addView(tvSender);

        TextView tvText = new TextView(this);
        tvText.setText(text);
        tvText.setTextSize(15);
        tvText.setTextColor(Color.WHITE);
        tvText.setPadding(0, 4, 0, 0);
        card.addView(tvText);

        container.addView(card);
    }

    // =========================================================================
    // AI REKOMENDASI: kata kunci -> genre -> film asli dari TMDB (dijalankan di background thread)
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
            genre = "Comedy"; intro = "Berikut rekomendasi film Komedi yang seru dan mengocok perut:";
        } else if (hasAny(lower, "romantis", "cinta", "romance")) {
            genre = "Romance"; intro = "Berikut rekomendasi film Romantis penuh kisah manis dan emosional:";
        } else if (hasAny(lower, "horror", "horor", "seram", "takut")) {
            genre = "Horror"; intro = "Berikut rekomendasi film Horror yang menegangkan:";
        } else if (hasAny(lower, "sci-fi", "scifi", "masa depan", "luar angkasa", "fiksi ilmiah")) {
            genre = "Sci-Fi"; intro = "Berikut rekomendasi film Sci-Fi dengan ide cerita luar biasa:";
        } else if (hasAny(lower, "action", "aksi", "seru")) {
            genre = "Action"; intro = "Berikut rekomendasi film Action dengan pertarungan sengit:";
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
            for (TmdbMovie m : picks) {
                any = true;
                sb.append("🎬 ").append(m.title);
                if (m.year > 0) sb.append(" (").append(m.year).append(")");
                sb.append("\n   Genre: ").append(m.genreLabel.isEmpty() ? "-" : m.genreLabel)
                        .append(" • TMDB ★ ").append(String.format(Locale.getDefault(), "%.1f", m.voteAverage)).append("\n");
                sb.append("   Sinopsis: ").append(shorten(m.overview, 180)).append("\n\n");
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

    private void sendChatMessage(String prompt, LinearLayout chatContainer, ScrollView chatScroll, TextView tvQuota) {
        if (busy) return;
        if (used() >= limit()) {
            addChatBubble(chatContainer, "⚠️ Info Kuota", "Kuota harian habis (" + used() + "/" + limit() + "). Silakan coba lagi besok atau aktifkan Paket Plus.", false);
            chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
            return;
        }

        busy = true;
        // Tambahkan bubble user
        addChatBubble(chatContainer, "Anda", prompt, true);

        // Tambahkan bubble loading
        LinearLayout loadingCard = new LinearLayout(this);
        loadingCard.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (12 * getResources().getDisplayMetrics().density);
        loadingCard.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 8, 0, 8);
        loadingCard.setLayoutParams(lp);
        loadingCard.setBackgroundColor(Color.parseColor("#1F1F2E"));

        TextView tvLoad = new TextView(this);
        tvLoad.setText("🤖 Smart AI sedang mengetik...");
        tvLoad.setTextColor(Color.LTGRAY);
        tvLoad.setTextSize(14);
        loadingCard.addView(tvLoad);
        chatContainer.addView(loadingCard);

        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));

        new Thread(() -> {
            String answer = generateAiResponse(prompt); // mengambil data film asli dari TMDB

            runOnUiThread(() -> {
                prefs.edit().putInt("ai_" + day(), used() + 1).apply();
                busy = false;
                chatContainer.removeView(loadingCard);
                addChatBubble(chatContainer, "🤖 Smart AI Assistant", answer, false);
                tvQuota.setText("Kuota hari ini: " + used() + " / " + limit());
                chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
            });
        }).start();
    }
}
