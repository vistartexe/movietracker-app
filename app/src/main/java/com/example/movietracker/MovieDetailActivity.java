package com.example.movietracker;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.movietracker.database.DatabaseHelper;
import com.example.movietracker.model.Movie;
import com.example.movietracker.network.TmdbClient;
import com.example.movietracker.network.TmdbMovie;
import com.example.movietracker.network.WatchProvider;
import com.example.movietracker.utils.AdsHelper;
import com.example.movietracker.utils.Constants;
import com.example.movietracker.utils.SessionManager;
import com.example.movietracker.utils.StreamingLinks;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class MovieDetailActivity extends AppCompatActivity {

    private int userId;
    private int movieId;
    private DatabaseHelper databaseHelper;

    private ImageView ivMoviePoster;
    private TextView tvMovieTitle, tvMovieGenre, tvMovieYear, tvAverageRating;
    private TextView tvMovieSynopsis, tvUserRating, tvWatchProviders;
    private MaterialButton btnFavorite, btnSubmitRating, btnViewFavorites;
    private RatingBar ratingBar;

    private final List<WatchProvider> watchProviders = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        userId = getIntent().getIntExtra(Constants.EXTRA_USER_ID, -1);
        movieId = getIntent().getIntExtra(Constants.EXTRA_MOVIE_ID, -1);
        String titleExtra = getIntent().getStringExtra(Constants.EXTRA_MOVIE_TITLE);
        String genreExtra = getIntent().getStringExtra(Constants.EXTRA_MOVIE_GENRE);
        int yearExtra = getIntent().getIntExtra(Constants.EXTRA_MOVIE_YEAR, 0);

        if (userId == -1) {
            SessionManager.redirectToLogin(this);
            return;
        }
        if (movieId == -1) {
            Toast.makeText(this, "Data film tidak ditemukan", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setContentView(R.layout.activity_movie_detail);

        databaseHelper = new DatabaseHelper(this);

        ivMoviePoster = findViewById(R.id.ivMoviePoster);
        tvMovieTitle = findViewById(R.id.tvMovieTitle);
        tvMovieGenre = findViewById(R.id.tvMovieGenre);
        tvMovieYear = findViewById(R.id.tvMovieYear);
        tvAverageRating = findViewById(R.id.tvAverageRating);
        tvMovieSynopsis = findViewById(R.id.tvMovieSynopsis);
        tvUserRating = findViewById(R.id.tvUserRating);
        tvWatchProviders = findViewById(R.id.tvWatchProviders);
        btnFavorite = findViewById(R.id.btnFavorite);
        btnSubmitRating = findViewById(R.id.btnSubmitRating);
        btnViewFavorites = findViewById(R.id.btnViewFavorites);
        ratingBar = findViewById(R.id.ratingBar);

        if (titleExtra != null) tvMovieTitle.setText(titleExtra);
        if (genreExtra != null) tvMovieGenre.setText(genreExtra);
        if (yearExtra != 0) tvMovieYear.setText(String.valueOf(yearExtra));

        Movie movie = databaseHelper.getMovieById(movieId);
        if (movie == null) {
            Toast.makeText(this, "Film tidak ditemukan di database", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        showMovie(movie);
        refreshFromApi();
        loadWatchProviders();

        findViewById(R.id.btnWatch).setOnClickListener(v -> checkCinemaThenShow());
        findViewById(R.id.btnTickets).setOnClickListener(v -> openTicketPage());
        refreshFavoriteButton();
        refreshUserRating();

        findViewById(R.id.ibBack).setOnClickListener(v -> finish());
        btnFavorite.setOnClickListener(v -> toggleFavorite());
        btnSubmitRating.setOnClickListener(v -> submitRating());

        btnViewFavorites.setOnClickListener(v -> {
            Intent intent = new Intent(MovieDetailActivity.this, FavoriteActivity.class);
            intent.putExtra(Constants.EXTRA_USER_ID, userId);
            startActivity(intent);
        });

        AdsHelper.attachBanner(this, findViewById(R.id.adContainerDetail), userId);
    }

    private void showMovie(Movie movie) {
        tvMovieTitle.setText(movie.getTitle());

        String genreText = movie.getGenre() == null ? "" : movie.getGenre();
        if (movie.getVoteAverage() > 0) {
            genreText += (genreText.isEmpty() ? "" : "  •  ")
                    + String.format(Locale.getDefault(), "TMDB ★ %.1f", movie.getVoteAverage());
        }
        tvMovieGenre.setText(genreText);

        String yearText = movie.getYear() > 0 ? String.valueOf(movie.getYear()) : "";
        if (movie.getRuntime() > 0) {
            yearText += (yearText.isEmpty() ? "" : "  •  ") + movie.getRuntime() + " menit";
        }
        tvMovieYear.setText(yearText);

        tvMovieSynopsis.setText(movie.getSynopsis() == null || movie.getSynopsis().isEmpty()
                ? "Sinopsis belum tersedia." : movie.getSynopsis());

        String poster = movie.getPoster();
        if (poster != null && poster.startsWith("http")) {
            Glide.with(this).load(poster)
                    .placeholder(R.drawable.poster_action)
                    .error(R.drawable.poster_action)
                    .centerCrop()
                    .into(ivMoviePoster);
        } else {
            ivMoviePoster.setImageResource(R.drawable.poster_action);
        }

        showAverageRating(movie);
    }

    private void refreshFromApi() {
        if (!TmdbClient.hasApiKey()) return;
        TmdbClient.detail(movieId, new TmdbClient.Callback<TmdbMovie>() {
            @Override
            public void onSuccess(TmdbMovie result) {
                if (isFinishing() || isDestroyed()) return;
                databaseHelper.upsertMovies(Collections.singletonList(result), null);
                Movie updated = databaseHelper.getMovieById(movieId);
                if (updated != null) showMovie(updated);
            }

            @Override
            public void onError(String message) {
            }
        });
    }

    private void loadWatchProviders() {
        if (!TmdbClient.hasApiKey()) {
            tvWatchProviders.setText("Data penyedia belum tersedia. Gunakan tombol di bawah untuk mencari platform resmi.");
            return;
        }
        TmdbClient.watchProviders(movieId, new TmdbClient.Callback<List<WatchProvider>>() {
            @Override
            public void onSuccess(List<WatchProvider> result) {
                if (isFinishing() || isDestroyed()) return;
                watchProviders.clear();
                if (result != null) watchProviders.addAll(result);
                if (watchProviders.isEmpty()) {
                    tvWatchProviders.setText("Belum ada data streaming resmi di TMDB untuk wilayah ini. Coba cari di platform resmi.");
                } else {
                    StringBuilder sb = new StringBuilder();
                    int limit = Math.min(4, watchProviders.size());
                    for (int i = 0; i < limit; i++) {
                        WatchProvider p = watchProviders.get(i);
                        if (i > 0) sb.append(" • ");
                        sb.append(p.name);
                    }
                    tvWatchProviders.setText("Tersedia di: " + sb + ". Ketuk \"Tonton di mana\" untuk membuka sumber resmi.");
                }
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                tvWatchProviders.setText("Tidak bisa memuat penyedia saat ini. Gunakan tombol di bawah untuk mencari platform resmi.");
            }
        });
    }

    /** Pastikan dulu lewat TMDB apakah film ini memang tayang di bioskop Indonesia. */
    private void checkCinemaThenShow() {
        if (!TmdbClient.hasApiKey()) {
            showWatchOptions(false);
            return;
        }
        Toast.makeText(this, "Mengecek bioskop yang memutar film ini...", Toast.LENGTH_SHORT).show();
        TmdbClient.isNowPlayingInCinemas(movieId, new TmdbClient.Callback<Boolean>() {
            @Override
            public void onSuccess(Boolean inCinemas) {
                if (isFinishing() || isDestroyed()) return;
                showWatchOptions(Boolean.TRUE.equals(inCinemas));
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                showWatchOptions(false);
            }
        });
    }

    private void showWatchOptions(boolean inCinemas) {
        List<String> labels = new ArrayList<>();
        List<String> urls = new ArrayList<>();
        String title = tvMovieTitle.getText() == null ? "" : tvMovieTitle.getText().toString().trim();

        // Hanya ditampilkan jika TMDB mengonfirmasi film sedang tayang di bioskop Indonesia.
        if (inCinemas) {
            String[] cinemas = {"Cinema XXI", "CGV", "Cinépolis", "TIX ID"};
            for (String c : cinemas) {
                labels.add("🎬 Jadwal di " + c);
                urls.add(StreamingLinks.cinemaScheduleUrl(c, title));
            }
            labels.add("📍 Bioskop terdekat di peta");
            urls.add(StreamingLinks.cinemaMapsUrl("bioskop terdekat"));
        }

        // Penyedia yang benar-benar dilaporkan TMDB untuk film ini.
        for (WatchProvider p : watchProviders) {
            if (containsLabel(labels, p.name)) continue;
            labels.add(p.name + " (" + p.type + ")");
            String official = StreamingLinks.officialUrl(p.name, title);
            if (official != null) {
                urls.add(official);
            } else {
                urls.add(p.link == null || p.link.isEmpty()
                        ? StreamingLinks.googleSearchUrl(title)
                        : p.link);
            }
        }

        // Cadangan platform populer di Indonesia, supaya tombol selalu bisa dipakai
        // meskipun TMDB belum memiliki data penyedia untuk film/wilayah ini.
        addStaticProvider(labels, urls, "Netflix", title);
        addStaticProvider(labels, urls, "Prime Video", title);
        addStaticProvider(labels, urls, "Disney+ Hotstar", title);
        addStaticProvider(labels, urls, "Vidio", title);
        addStaticProvider(labels, urls, "Viu", title);
        addStaticProvider(labels, urls, "HBO Max", title);
        addStaticProvider(labels, urls, "WeTV", title);
        addStaticProvider(labels, urls, "iQIYI", title);
        addStaticProvider(labels, urls, "Catchplay", title);
        addStaticProvider(labels, urls, "Apple TV", title);

        labels.add("Cari di JustWatch");
        urls.add(StreamingLinks.justWatchUrl(title));
        labels.add("Cari di Google");
        urls.add(StreamingLinks.googleSearchUrl(title));

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Tonton di mana")
                .setMessage(inCinemas
                        ? "Film ini sedang tayang di bioskop Indonesia (data TMDB). Pilih bioskop untuk melihat jadwalnya, atau platform streaming di bawah."
                        : "Film ini tidak terdaftar sedang tayang di bioskop Indonesia. Pilih platform resmi. Ketersediaan dapat berubah tergantung wilayah dan langganan.")
                .setItems(labels.toArray(new String[0]), (d, which) -> {
                    if (which >= 0 && which < urls.size()) {
                        openOfficial(urls.get(which));
                    }
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void addStaticProvider(List<String> labels, List<String> urls,
                                   String provider, String title) {
        if (containsLabel(labels, provider)) return;
        String url = StreamingLinks.officialUrl(provider, title);
        if (url == null) return;
        labels.add(provider);
        urls.add(url);
    }

    private boolean containsLabel(List<String> labels, String provider) {
        if (provider == null) return false;
        for (String label : labels) {
            if (label.toLowerCase(Locale.ROOT)
                    .contains(provider.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private void openTicketPage() {
        Intent i = new Intent(this, TicketActivity.class);
        i.putExtra(Constants.EXTRA_USER_ID, userId);
        i.putExtra(Constants.EXTRA_MOVIE_TITLE, tvMovieTitle.getText() == null ? "" : tvMovieTitle.getText().toString());
        startActivity(i);
    }

    private void showAverageRating(Movie movie) {
        if (movie.getRatingCount() > 0) {
            tvAverageRating.setText(String.format(Locale.getDefault(),
                    "★ %.1f / 5  ·  %d rating pengguna", movie.getAverageRating(), movie.getRatingCount()));
        } else {
            tvAverageRating.setText("Belum ada rating dari pengguna. Jadilah yang pertama!");
        }
    }

    private void toggleFavorite() {
        boolean currentlyFavorite = databaseHelper.isFavorite(userId, movieId);
        boolean success = currentlyFavorite
                ? databaseHelper.removeFavorite(userId, movieId)
                : databaseHelper.addFavorite(userId, movieId);

        if (success) {
            Toast.makeText(this, currentlyFavorite ? "Dihapus dari favorit" : "Ditambahkan ke favorit",
                    Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Gagal mengubah favorit. Coba lagi.", Toast.LENGTH_LONG).show();
        }
        refreshFavoriteButton();
    }

    private void refreshFavoriteButton() {
        boolean isFavorite = databaseHelper.isFavorite(userId, movieId);
        btnFavorite.setText(isFavorite ? "Hapus dari Favorit" : "Tambah ke Favorit");
        btnFavorite.setIconResource(isFavorite ? R.drawable.ic_check : R.drawable.ui_heart);
    }

    private void submitRating() {
        int score = (int) ratingBar.getRating();
        if (score < 1) {
            Toast.makeText(this, "Pilih minimal 1 bintang dulu", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean success = databaseHelper.saveRating(userId, movieId, score);
        if (success) {
            Toast.makeText(this, "Rating berhasil disimpan!", Toast.LENGTH_SHORT).show();
            refreshUserRating();
            Movie updated = databaseHelper.getMovieById(movieId);
            if (updated != null) showAverageRating(updated);
        } else {
            Toast.makeText(this, "Gagal menyimpan rating. Coba lagi.", Toast.LENGTH_LONG).show();
        }
    }

    private void refreshUserRating() {
        int myRating = databaseHelper.getUserRating(userId, movieId);
        if (myRating > 0) {
            ratingBar.setRating(myRating);
            tvUserRating.setText("Rating kamu: " + myRating + " / 5");
        } else {
            ratingBar.setRating(0);
            tvUserRating.setText("Kamu belum memberi rating");
        }
    }

    private void openOfficial(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "Browser tidak tersedia", Toast.LENGTH_SHORT).show();
        }
    }
}
