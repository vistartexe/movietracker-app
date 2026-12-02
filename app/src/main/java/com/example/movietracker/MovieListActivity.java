package com.example.movietracker;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.movietracker.adapter.MovieAdapter;
import com.example.movietracker.database.DatabaseHelper;
import com.example.movietracker.model.Movie;
import com.example.movietracker.network.TmdbClient;
import com.example.movietracker.network.TmdbMovie;
import com.example.movietracker.utils.Constants;
import com.example.movietracker.utils.SessionManager;

import com.google.android.material.button.MaterialButton;

import java.util.List;

public class MovieListActivity extends AppCompatActivity {

    private int userId;
    private String genre;
    private DatabaseHelper databaseHelper;
    private MovieAdapter adapter;
    private ListView lvMovies;
    private TextView tvEmpty;
    private ProgressBar pbLoading;
    private MaterialButton btnLoadMore;

    private static final int PAGES_PER_LOAD = 2;   // 2 halaman x 20 film per pemuatan
    private int nextPage = 1;
    private boolean loading = false;
    private boolean fetchedOnce = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Terima data dari GenreActivity
        userId = getIntent().getIntExtra(Constants.EXTRA_USER_ID, -1);
        genre = getIntent().getStringExtra(Constants.EXTRA_GENRE);

        if (userId == -1) {
            SessionManager.redirectToLogin(this);
            return;
        }
        if (genre == null || genre.trim().isEmpty()) {
            Toast.makeText(this, "Genre tidak ditemukan", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setContentView(R.layout.activity_movie_list);

        databaseHelper = new DatabaseHelper(this);

        TextView tvScreenTitle = findViewById(R.id.tvScreenTitle);
        tvScreenTitle.setText("Film " + genre);

        com.example.movietracker.utils.AdsHelper.attachBanner(this,
                findViewById(R.id.adContainerList), userId);

        lvMovies = findViewById(R.id.lvMovies);
        tvEmpty = findViewById(R.id.tvEmpty);
        pbLoading = findViewById(R.id.pbLoading);

        // Tombol "Muat lebih banyak" sebagai footer daftar (tidak ikut memicu onItemClick)
        btnLoadMore = new MaterialButton(this);
        btnLoadMore.setText("Muat lebih banyak");
        btnLoadMore.setAllCaps(false);
        btnLoadMore.setOnClickListener(v -> fetchFromApi());
        lvMovies.addFooterView(btnLoadMore, null, false);

        // Jika gagal memuat dan belum ada cache, ketuk pesan untuk mencoba lagi
        tvEmpty.setOnClickListener(v -> fetchFromApi());

        findViewById(R.id.ibBack).setOnClickListener(v -> finish());

        // ALUR 4: Daftar Film -> Detail Film
        lvMovies.setOnItemClickListener((parent, view, position, id) -> {
            Movie movie = adapter.getItem(position);

            Intent intent = new Intent(MovieListActivity.this, MovieDetailActivity.class);
            intent.putExtra(Constants.EXTRA_MOVIE_ID, movie.getId());
            intent.putExtra(Constants.EXTRA_MOVIE_TITLE, movie.getTitle());
            intent.putExtra(Constants.EXTRA_MOVIE_GENRE, movie.getGenre());
            intent.putExtra(Constants.EXTRA_MOVIE_YEAR, movie.getYear());
            intent.putExtra(Constants.EXTRA_USER_ID, userId);
            startActivity(intent);
        });
    }

    // Dimuat di onResume agar rata-rata rating ikut diperbarui
    // setelah pengguna memberi rating di halaman detail lalu kembali.
    @Override
    protected void onResume() {
        super.onResume();
        if (databaseHelper != null) {
            loadMovies();
            // Pertama kali dibuka: ambil film terbaru dari TMDB (cache tetap tampil lebih dulu)
            if (!fetchedOnce) {
                fetchedOnce = true;
                fetchFromApi();
            }
        }
    }

    /** Menampilkan film yang tersimpan di SQLite (cache hasil API + rating pengguna). */
    private void loadMovies() {
        List<Movie> movies = databaseHelper.getMoviesByGenre(genre);

        if (adapter == null) {
            adapter = new MovieAdapter(this, movies);
            lvMovies.setAdapter(adapter);
        } else {
            adapter.updateData(movies);
        }

        if (movies.isEmpty() && !loading) {
            tvEmpty.setText(R.string.movie_list_empty);
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setVisibility(View.GONE);
        }
        btnLoadMore.setVisibility(movies.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** Mengambil film asli dari API TMDB untuk genre ini lalu menyimpannya ke SQLite. */
    private void fetchFromApi() {
        if (loading) return;

        if (!TmdbClient.hasApiKey()) {
            if (adapter == null || adapter.getCount() == 0) {
                tvEmpty.setText(TmdbClient.MSG_NO_KEY);
                tvEmpty.setVisibility(View.VISIBLE);
            } else {
                Toast.makeText(this, TmdbClient.MSG_NO_KEY, Toast.LENGTH_LONG).show();
            }
            return;
        }

        loading = true;
        tvEmpty.setVisibility(View.GONE);
        pbLoading.setVisibility(View.VISIBLE);
        btnLoadMore.setEnabled(false);

        final int startPage = nextPage;
        TmdbClient.discover(TmdbClient.genreIdFor(genre), null, null, startPage, PAGES_PER_LOAD,
                new TmdbClient.Callback<List<TmdbMovie>>() {
                    @Override
                    public void onSuccess(List<TmdbMovie> result) {
                        if (isFinishing() || isDestroyed()) return;
                        loading = false;
                        pbLoading.setVisibility(View.GONE);
                        btnLoadMore.setEnabled(true);
                        databaseHelper.upsertMovies(result, genre);
                        nextPage = startPage + PAGES_PER_LOAD;
                        loadMovies();
                        if (result.isEmpty()) {
                            Toast.makeText(MovieListActivity.this,
                                    "Tidak ada film lagi untuk genre ini", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onError(String message) {
                        if (isFinishing() || isDestroyed()) return;
                        loading = false;
                        pbLoading.setVisibility(View.GONE);
                        btnLoadMore.setEnabled(true);
                        loadMovies();
                        if (adapter.getCount() == 0) {
                            tvEmpty.setText(message + "\n\nKetuk untuk mencoba lagi.");
                            tvEmpty.setVisibility(View.VISIBLE);
                        } else {
                            Toast.makeText(MovieListActivity.this,
                                    message + " Menampilkan data tersimpan.", Toast.LENGTH_LONG).show();
                        }
                    }
                });
    }
}
