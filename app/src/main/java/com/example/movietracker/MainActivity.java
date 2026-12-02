package com.example.movietracker;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.example.movietracker.adapter.TrendingAdapter;
import com.example.movietracker.database.DatabaseHelper;
import com.example.movietracker.model.Movie;
import com.example.movietracker.network.TmdbClient;
import com.example.movietracker.network.TmdbMovie;
import com.example.movietracker.utils.AdsHelper;
import com.example.movietracker.utils.Constants;
import com.example.movietracker.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private int userId;
    private DatabaseHelper databaseHelper;
    private RecyclerView rvTrending;
    private TrendingAdapter trendingAdapter;
    private TextView tvTrendingStatus;
    private LinearLayout llTrendingDots;
    private final List<View> dots = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Terima data dari LoginActivity
        userId = getIntent().getIntExtra(Constants.EXTRA_USER_ID, -1);
        String username = getIntent().getStringExtra(Constants.EXTRA_USERNAME);
        String fullName = getIntent().getStringExtra(Constants.EXTRA_FULL_NAME);

        // Pulihkan sesi apabila Activity dibuat ulang tanpa Intent extras.
        SessionManager session = new SessionManager(this);
        if (userId == -1 && session.isLoggedIn()) {
            userId = session.getUserId();
            username = session.getUsername();
            fullName = session.getFullName();
        }
        if (userId == -1) {
            SessionManager.redirectToLogin(this);
            return;
        }

        try {
            setupHome(username, fullName);
        } catch (RuntimeException e) {
            // Jangan biarkan aplikasi tertutup tanpa pesan: tampilkan penyebabnya.
            android.util.Log.e("MainActivity", "Gagal menampilkan halaman Home", e);
            android.widget.Toast.makeText(this,
                    "Gagal membuka Home: " + e.getClass().getSimpleName() + " - " + e.getMessage(),
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void setupHome(String username, String fullName) {
        setContentView(R.layout.activity_main);
        databaseHelper = new DatabaseHelper(this);

        // Sapaan memakai kata pertama dari nama lengkap, misalnya "Andi"
        String displayName = username;
        if (fullName != null && !fullName.trim().isEmpty()) {
            displayName = fullName.trim().split("\\s+")[0];
        }
        if (displayName == null) {
            displayName = "";
        }

        TextView tvGreeting = findViewById(R.id.tvGreeting);
        tvGreeting.setText("Halo, " + displayName + "!");

        setupNowPlayingCarousel();

        // ALUR 2: Home -> Genre
        findViewById(R.id.btnPickMovie).setOnClickListener(v -> openGenre());

        // Home -> Favorit
        findViewById(R.id.btnMyFavorites).setOnClickListener(v -> openFavorites());

        findViewById(R.id.btnFilter).setOnClickListener(v -> {
            Intent i = new Intent(this, FeatureActivity.class);
            i.putExtra("mode", "Filter");
            i.putExtra(Constants.EXTRA_USER_ID, userId);
            startActivity(i);
        });
        findViewById(R.id.btnAi).setOnClickListener(v -> {
            Intent i = new Intent(this, FeatureActivity.class);
            i.putExtra("mode", "Ai");
            i.putExtra(Constants.EXTRA_USER_ID, userId);
            startActivity(i);
        });
        findViewById(R.id.btnPlus).setOnClickListener(v -> {
            Intent i = new Intent(this, FeatureActivity.class);
            i.putExtra("mode", "Plus");
            i.putExtra(Constants.EXTRA_USER_ID, userId);
            startActivity(i);
        });

        // Home -> Bioskop terdekat (Google Maps)
        findViewById(R.id.btnNearbyCinema).setOnClickListener(v -> {
            Intent i = new Intent(this, NearbyCinemaActivity.class);
            i.putExtra(Constants.EXTRA_USER_ID, userId);
            startActivity(i);
        });

        // Home -> Tiket resmi
        View.OnClickListener tickets = v -> {
            Intent i = new Intent(this, TicketActivity.class);
            i.putExtra(Constants.EXTRA_USER_ID, userId);
            startActivity(i);
        };
        findViewById(R.id.btnTicketsHome).setOnClickListener(tickets);
        findViewById(R.id.btnTicketsHighlight).setOnClickListener(tickets);

        findViewById(R.id.navHome).setOnClickListener(v ->
                ((android.widget.ScrollView) findViewById(R.id.homeScroll)).smoothScrollTo(0, 0));
        findViewById(R.id.navExplore).setOnClickListener(v -> openGenre());
        findViewById(R.id.navFavorite).setOnClickListener(v -> openFavorites());
        findViewById(R.id.navAi).setOnClickListener(v -> findViewById(R.id.btnAi).performClick());

        // Logout: hapus sesi, kembali ke Login, kosongkan tumpukan Activity
        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            new SessionManager(MainActivity.this).logout();
            Intent intent = new Intent(MainActivity.this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private void openGenre() {
        Intent intent = new Intent(MainActivity.this, GenreActivity.class);
        intent.putExtra(Constants.EXTRA_USER_ID, userId);
        startActivity(intent);
    }

    private void openFavorites() {
        Intent intent = new Intent(MainActivity.this, FavoriteActivity.class);
        intent.putExtra(Constants.EXTRA_USER_ID, userId);
        startActivity(intent);
    }

    // =====================================================================
    // CAROUSEL FILM TREN
    // =====================================================================

    private void setupNowPlayingCarousel() {
        rvTrending = findViewById(R.id.rvTrending);
        tvTrendingStatus = findViewById(R.id.tvTrendingStatus);
        llTrendingDots = findViewById(R.id.llTrendingDots);

        trendingAdapter = new TrendingAdapter(this, this::openMovieDetail);
        rvTrending.setLayoutManager(new LinearLayoutManager(this,
                LinearLayoutManager.HORIZONTAL, false));
        rvTrending.setAdapter(trendingAdapter);
        new PagerSnapHelper().attachToRecyclerView(rvTrending);

        rvTrending.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) updateActiveDot();
            }
        });

        loadNowPlaying();
    }

    private void loadNowPlaying() {
        if (!TmdbClient.hasApiKey()) {
            showCachedNowPlaying(TmdbClient.MSG_NO_KEY);
            return;
        }

        TmdbClient.nowPlaying(new TmdbClient.Callback<List<TmdbMovie>>() {
            @Override
            public void onSuccess(List<TmdbMovie> result) {
                if (isFinishing() || isDestroyed()) return;
                if (result == null || result.isEmpty()) {
                    showCachedNowPlaying("Belum ada film bioskop yang bisa ditampilkan.");
                    return;
                }
                databaseHelper.upsertMovies(result, null);
                List<TmdbMovie> validRecent = new ArrayList<>();
                for (TmdbMovie m : result) {
                    if (m != null && m.year >= 2024) {
                        validRecent.add(m);
                    }
                }
                if (validRecent.isEmpty()) validRecent.addAll(result);

                List<TmdbMovie> picks = new ArrayList<>(
                        validRecent.subList(0, Math.min(10, validRecent.size())));
                trendingAdapter.submit(picks);
                tvTrendingStatus.setVisibility(View.GONE);
                buildDots(picks.size());
                rvTrending.scrollToPosition(0);
                updateActiveDot();
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                showCachedNowPlaying(message);
            }
        });
    }

    private void showCachedNowPlaying(String reason) {
        List<Movie> cached = databaseHelper.getAllMovies();
        if (cached == null || cached.isEmpty()) {
            tvTrendingStatus.setVisibility(View.VISIBLE);
            tvTrendingStatus.setText(reason);
            return;
        }

        List<TmdbMovie> fallback = new ArrayList<>();
        for (Movie movie : cached) {
            if (movie.getYear() > 0 && movie.getYear() < 2024) continue; // Abaikan film lama (misal 2014)
            TmdbMovie item = new TmdbMovie();
            item.id = movie.getId();
            item.title = movie.getTitle() == null ? "" : movie.getTitle();
            item.year = movie.getYear();
            item.genreLabel = movie.getGenre() == null ? "" : movie.getGenre();
            item.voteAverage = movie.getVoteAverage();
            item.posterUrl = movie.getPoster() == null ? "" : movie.getPoster();
            fallback.add(item);
            if (fallback.size() >= 10) break;
        }

        if (fallback.isEmpty()) {
            tvTrendingStatus.setVisibility(View.VISIBLE);
            tvTrendingStatus.setText(reason);
            return;
        }

        trendingAdapter.submit(fallback);
        tvTrendingStatus.setVisibility(View.VISIBLE);
        tvTrendingStatus.setText(reason + " Menampilkan film tersimpan di perangkat.");
        buildDots(fallback.size());
        rvTrending.scrollToPosition(0);
        updateActiveDot();
    }

    private void buildDots(int count) {
        llTrendingDots.removeAllViews();
        dots.clear();
        if (count <= 1) return;

        int size = (int) (6 * getResources().getDisplayMetrics().density);
        int gap = (int) (5 * getResources().getDisplayMetrics().density);
        for (int i = 0; i < count; i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(gap, 0, gap, 0);
            dot.setLayoutParams(lp);
            llTrendingDots.addView(dot);
            dots.add(dot);
        }
        updateActiveDot();
    }

    private void updateActiveDot() {
        if (dots.isEmpty()) return;
        int active = 0;
        RecyclerView.LayoutManager lm = rvTrending.getLayoutManager();
        if (lm instanceof LinearLayoutManager) {
            active = ((LinearLayoutManager) lm).findFirstVisibleItemPosition();
        }
        int density = (int) getResources().getDisplayMetrics().density;
        for (int i = 0; i < dots.size(); i++) {
            View dot = dots.get(i);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) dot.getLayoutParams();
            lp.width = (i == active ? 18 : 6) * density;
            lp.height = 6 * density;
            dot.setLayoutParams(lp);

            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.OVAL);
            shape.setColor(i == active ? 0xFFFFC85C : 0x66FFE9D7);
            dot.setBackground(shape);
        }
    }

    private void openMovieDetail(TmdbMovie movie) {
        databaseHelper.upsertMovies(java.util.Collections.singletonList(movie), null);
        Intent intent = new Intent(this, MovieDetailActivity.class);
        intent.putExtra(Constants.EXTRA_MOVIE_ID, movie.id);
        intent.putExtra(Constants.EXTRA_MOVIE_TITLE, movie.title);
        intent.putExtra(Constants.EXTRA_MOVIE_GENRE, movie.genreLabel);
        intent.putExtra(Constants.EXTRA_MOVIE_YEAR, movie.year);
        intent.putExtra(Constants.EXTRA_USER_ID, userId);
        startActivity(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (userId != -1) {
            AdsHelper.attachBanner(this, findViewById(R.id.adContainerHome), userId);
        }
    }
}
