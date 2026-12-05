package com.example.movietracker.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.movietracker.model.Movie;
import com.example.movietracker.model.User;
import com.example.movietracker.network.TmdbMovie;
import com.example.movietracker.utils.Constants;
import com.example.movietracker.utils.PasswordUtil;

import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "movie_picker.db";
    private static final int DB_VERSION = 3;

    // ===== Nama tabel =====
    private static final String TABLE_USERS = "users";
    private static final String TABLE_MOVIES = "movies";
    private static final String TABLE_MOVIE_GENRES = "movie_genres";
    private static final String TABLE_FAVORITES = "favorites";
    private static final String TABLE_RATINGS = "ratings";

    // ===== Hasil registrasi =====
    public static final int REGISTER_SUCCESS = 0;
    public static final int REGISTER_USERNAME_TAKEN = 1;
    public static final int REGISTER_EMAIL_TAKEN = 2;
    public static final int REGISTER_FAILED = 3;

    // Query dasar untuk mengambil film + rata-rata rating (dipakai berulang)
    private static final String MOVIE_SELECT =
            "SELECT m.id, m.title, m.genre, m.year, m.synopsis, m.poster, "
                    + "m.runtime, m.vote_average, "
                    + "COALESCE(AVG(r.score), 0) AS avg_rating, "
                    + "COUNT(r.id) AS rating_count "
                    + "FROM movies m "
                    + "LEFT JOIN ratings r ON r.movie_id = m.id ";

    public DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        // Aktifkan foreign key (di SQLite bawaan Android defaultnya mati)
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_USERS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "full_name TEXT NOT NULL, "
                + "username TEXT NOT NULL UNIQUE COLLATE NOCASE, "
                + "email TEXT NOT NULL UNIQUE COLLATE NOCASE, "
                + "password_hash TEXT NOT NULL)");

        createMovieTables(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 3) {
            // Versi 3: film berasal dari API TMDB. Data film contoh lama (beserta favorit/rating
            // yang menunjuk ke film itu) dibuang; akun pengguna TETAP dipertahankan.
            dropMovieTables(db);
            createMovieTables(db);
        }
        rebuildIfSchemaInvalid(db);
    }

    @Override
    public void onDowngrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Default Android melempar exception saat downgrade (aplikasi langsung tertutup).
        rebuildIfSchemaInvalid(db);
    }

    /**
     * Database lama dipertahankan jika skemanya masih cocok. Jika tabel users dari versi
     * lama tidak punya kolom yang dibutuhkan (mis. password_hash), query login akan
     * melempar SQLiteException dan aplikasi crash, sehingga tabel dibuat ulang.
     */
    private void rebuildIfSchemaInvalid(SQLiteDatabase db) {
        if (hasColumns(db, TABLE_USERS, "id", "full_name", "username", "email", "password_hash")
                && hasColumns(db, TABLE_MOVIES, "id", "title", "genre", "year", "synopsis", "poster",
                        "runtime", "vote_average")
                && hasColumns(db, TABLE_MOVIE_GENRES, "movie_id", "genre")
                && hasColumns(db, TABLE_FAVORITES, "id", "user_id", "movie_id")
                && hasColumns(db, TABLE_RATINGS, "id", "user_id", "movie_id", "score", "updated_at")) {
            return;
        }
        dropMovieTables(db);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_USERS);
        onCreate(db);
    }

    private void dropMovieTables(SQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_RATINGS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_FAVORITES);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_MOVIE_GENRES);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_MOVIES);
    }

    private void createMovieTables(SQLiteDatabase db) {
        // id film = ID film di TMDB (bukan autoincrement)
        db.execSQL("CREATE TABLE " + TABLE_MOVIES + " ("
                + "id INTEGER PRIMARY KEY, "
                + "title TEXT NOT NULL, "
                + "genre TEXT NOT NULL DEFAULT '', "
                + "year INTEGER NOT NULL DEFAULT 0, "
                + "synopsis TEXT NOT NULL DEFAULT '', "
                + "poster TEXT NOT NULL DEFAULT '', "
                + "runtime INTEGER NOT NULL DEFAULT 0, "
                + "vote_average REAL NOT NULL DEFAULT 0)");

        // Satu film bisa masuk beberapa genre aplikasi (mis. Action + Sci-Fi)
        db.execSQL("CREATE TABLE " + TABLE_MOVIE_GENRES + " ("
                + "movie_id INTEGER NOT NULL, "
                + "genre TEXT NOT NULL, "
                + "PRIMARY KEY (movie_id, genre), "
                + "FOREIGN KEY (movie_id) REFERENCES movies(id) ON DELETE CASCADE)");

        db.execSQL("CREATE TABLE " + TABLE_FAVORITES + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL, "
                + "movie_id INTEGER NOT NULL, "
                + "UNIQUE (user_id, movie_id), "
                + "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE, "
                + "FOREIGN KEY (movie_id) REFERENCES movies(id) ON DELETE CASCADE)");

        db.execSQL("CREATE TABLE " + TABLE_RATINGS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL, "
                + "movie_id INTEGER NOT NULL, "
                + "score INTEGER NOT NULL CHECK (score BETWEEN 1 AND 5), "
                + "updated_at INTEGER NOT NULL, "
                + "UNIQUE (user_id, movie_id), "
                + "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE, "
                + "FOREIGN KEY (movie_id) REFERENCES movies(id) ON DELETE CASCADE)");
    }

    private boolean hasColumns(SQLiteDatabase db, String table, String... required) {
        java.util.Set<String> found = new java.util.HashSet<>();
        Cursor c = db.rawQuery("PRAGMA table_info(" + table + ")", null);
        try {
            int nameIdx = c.getColumnIndex("name");
            while (c.moveToNext()) {
                found.add(c.getString(nameIdx).toLowerCase(java.util.Locale.ROOT));
            }
        } finally {
            c.close();
        }
        for (String col : required) {
            if (!found.contains(col)) return false;
        }
        return true;
    }

    // =====================================================================
    // SIMPAN FILM DARI TMDB
    // =====================================================================

    /**
     * Menyimpan (cache) film hasil API TMDB. Film yang sudah ada DIPERBARUI dengan UPDATE
     * (bukan REPLACE) agar favorit & rating pengguna yang menunjuk ke film itu tidak ikut terhapus
     * oleh ON DELETE CASCADE.
     *
     * @param extraGenre genre aplikasi yang sedang dibuka pengguna (boleh null); film tetap
     *                   dikaitkan ke genre aplikasi lain sesuai data TMDB-nya.
     */
    public void upsertMovies(List<TmdbMovie> movies, String extraGenre) {
        if (movies == null || movies.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (TmdbMovie m : movies) {
                if (m.title.isEmpty()) continue;

                ContentValues v = new ContentValues();
                v.put("title", m.title);
                if (!m.genreLabel.isEmpty()) v.put("genre", m.genreLabel);
                if (m.year > 0) v.put("year", m.year);
                if (!m.overview.isEmpty()) v.put("synopsis", m.overview);
                if (!m.posterUrl.isEmpty()) v.put("poster", m.posterUrl);
                if (m.runtime > 0) v.put("runtime", m.runtime);
                v.put("vote_average", m.voteAverage);

                int rows = db.update(TABLE_MOVIES, v, "id = ?", new String[]{String.valueOf(m.id)});
                if (rows == 0) {
                    v.put("id", m.id);
                    if (!v.containsKey("genre") && extraGenre != null) v.put("genre", extraGenre);
                    db.insert(TABLE_MOVIES, null, v);
                }

                List<String> genres = new ArrayList<>(m.appGenres);
                if (extraGenre != null && !genres.contains(extraGenre)) genres.add(extraGenre);
                for (String g : genres) {
                    ContentValues gv = new ContentValues();
                    gv.put("movie_id", m.id);
                    gv.put("genre", g);
                    db.insertWithOnConflict(TABLE_MOVIE_GENRES, null, gv, SQLiteDatabase.CONFLICT_IGNORE);
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // =====================================================================
    // USERS
    // =====================================================================

    /** Mendaftarkan user baru. Mengembalikan salah satu konstanta REGISTER_*. */
    public int registerUser(String fullName, String username, String email, String password) {
        SQLiteDatabase db = getWritableDatabase();

        if (isValueExists(db, "username", username)) {
            return REGISTER_USERNAME_TAKEN;
        }
        if (isValueExists(db, "email", email)) {
            return REGISTER_EMAIL_TAKEN;
        }

        ContentValues values = new ContentValues();
        values.put("full_name", fullName);
        values.put("username", username);
        values.put("email", email);
        values.put("password_hash", PasswordUtil.hashPassword(password));

        long result = db.insert(TABLE_USERS, null, values);
        return (result == -1) ? REGISTER_FAILED : REGISTER_SUCCESS;
    }

    // Nama kolom hanya berasal dari kode kita (bukan input user), nilainya pakai tanda "?"
    private boolean isValueExists(SQLiteDatabase db, String column, String value) {
        Cursor cursor = db.rawQuery(
                "SELECT 1 FROM " + TABLE_USERS + " WHERE " + column
                        + " = ? COLLATE NOCASE LIMIT 1",
                new String[]{value});
        boolean exists = cursor.moveToFirst();
        cursor.close();
        return exists;
    }

    /** Login dengan username ATAU email. Mengembalikan User, atau null jika gagal. */
    public User loginUser(String usernameOrEmail, String password) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT id, full_name, username, email, password_hash FROM " + TABLE_USERS
                        + " WHERE username = ? COLLATE NOCASE OR email = ? COLLATE NOCASE LIMIT 1",
                new String[]{usernameOrEmail, usernameOrEmail});

        User user = null;
        if (cursor.moveToFirst()) {
            String storedHash = cursor.getString(4);
            if (PasswordUtil.verifyPassword(password, storedHash)) {
                user = new User(
                        cursor.getInt(0),
                        cursor.getString(1),
                        cursor.getString(2),
                        cursor.getString(3));
            }
        }
        cursor.close();
        return user;
    }

    /** Mengubah password berdasarkan username atau email. */
    public boolean updatePassword(String usernameOrEmail, String newPassword) {
        ContentValues values = new ContentValues();
        values.put("password_hash", PasswordUtil.hashPassword(newPassword));
        int rows = getWritableDatabase().update(TABLE_USERS, values,
                "username = ? COLLATE NOCASE OR email = ? COLLATE NOCASE",
                new String[]{usernameOrEmail, usernameOrEmail});
        return rows > 0;
    }

    // =====================================================================
    // MOVIES
    // =====================================================================

    /** Semua film yang sudah tersimpan (cache), lengkap dengan rata-rata rating. */
    public List<Movie> getAllMovies() {
        return readMovieList(getReadableDatabase().rawQuery(
                MOVIE_SELECT + " GROUP BY m.id ORDER BY m.vote_average DESC, m.title ASC", null));
    }

    /** Film tersimpan untuk satu genre aplikasi, diurutkan dari skor TMDB tertinggi. */
    public List<Movie> getMoviesByGenre(String genre) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                MOVIE_SELECT + "INNER JOIN movie_genres g ON g.movie_id = m.id "
                        + "WHERE g.genre = ? GROUP BY m.id ORDER BY m.vote_average DESC, m.title ASC",
                new String[]{genre});
        return readMovieList(cursor);
    }

    /** Mengambil satu film berdasarkan ID. Mengembalikan null jika tidak ditemukan. */
    public Movie getMovieById(int movieId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                MOVIE_SELECT + "WHERE m.id = ? GROUP BY m.id",
                new String[]{String.valueOf(movieId)});
        Movie movie = null;
        if (cursor.moveToFirst()) {
            movie = cursorToMovie(cursor);
        }
        cursor.close();
        return movie;
    }

    private List<Movie> readMovieList(Cursor cursor) {
        List<Movie> list = new ArrayList<>();
        while (cursor.moveToNext()) {
            list.add(cursorToMovie(cursor));
        }
        cursor.close();
        return list;
    }

    private Movie cursorToMovie(Cursor cursor) {
        return new Movie(
                cursor.getInt(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("title")),
                cursor.getString(cursor.getColumnIndexOrThrow("genre")),
                cursor.getInt(cursor.getColumnIndexOrThrow("year")),
                cursor.getString(cursor.getColumnIndexOrThrow("synopsis")),
                cursor.getString(cursor.getColumnIndexOrThrow("poster")),
                cursor.getInt(cursor.getColumnIndexOrThrow("runtime")),
                cursor.getDouble(cursor.getColumnIndexOrThrow("vote_average")),
                cursor.getDouble(cursor.getColumnIndexOrThrow("avg_rating")),
                cursor.getInt(cursor.getColumnIndexOrThrow("rating_count")));
    }

    // =====================================================================
    // FAVORITES
    // =====================================================================

    public boolean isFavorite(int userId, int movieId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT 1 FROM " + TABLE_FAVORITES
                        + " WHERE user_id = ? AND movie_id = ? LIMIT 1",
                new String[]{String.valueOf(userId), String.valueOf(movieId)});
        boolean result = cursor.moveToFirst();
        cursor.close();
        return result;
    }

    /** Menambahkan favorit. Mengembalikan true jika berhasil. */
    public boolean addFavorite(int userId, int movieId) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("user_id", userId);
        values.put("movie_id", movieId);
        long result = db.insertWithOnConflict(
                TABLE_FAVORITES, null, values, SQLiteDatabase.CONFLICT_IGNORE);
        // -1 bisa berarti sudah ada (ignore) atau gagal; cek ulang agar akurat
        return result != -1 || isFavorite(userId, movieId);
    }

    /** Menghapus favorit. Mengembalikan true jika ada baris yang terhapus. */
    public boolean removeFavorite(int userId, int movieId) {
        SQLiteDatabase db = getWritableDatabase();
        int rows = db.delete(TABLE_FAVORITES, "user_id = ? AND movie_id = ?",
                new String[]{String.valueOf(userId), String.valueOf(movieId)});
        return rows > 0;
    }

    /** Mengambil semua film favorit milik satu user. */
    public List<Movie> getFavoriteMovies(int userId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                MOVIE_SELECT
                        + "INNER JOIN favorites f ON f.movie_id = m.id "
                        + "WHERE f.user_id = ? GROUP BY m.id ORDER BY m.title ASC",
                new String[]{String.valueOf(userId)});
        return readMovieList(cursor);
    }

    // =====================================================================
    // RATINGS
    // =====================================================================

    /** Rating milik user untuk film tertentu. Mengembalikan 0 jika belum pernah memberi rating. */
    public int getUserRating(int userId, int movieId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT score FROM " + TABLE_RATINGS
                        + " WHERE user_id = ? AND movie_id = ? LIMIT 1",
                new String[]{String.valueOf(userId), String.valueOf(movieId)});
        int score = 0;
        if (cursor.moveToFirst()) {
            score = cursor.getInt(0);
        }
        cursor.close();
        return score;
    }

    /**
     * Menyimpan rating. Jika user sudah pernah memberi rating untuk film ini,
     * rating lama diperbarui (UPDATE), jika belum maka dibuat baru (INSERT).
     */
    public boolean saveRating(int userId, int movieId, int score) {
        if (score < 1 || score > 5) {
            return false;
        }

        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("score", score);
        values.put("updated_at", System.currentTimeMillis());

        Cursor cursor = db.rawQuery(
                "SELECT id FROM " + TABLE_RATINGS
                        + " WHERE user_id = ? AND movie_id = ? LIMIT 1",
                new String[]{String.valueOf(userId), String.valueOf(movieId)});
        boolean alreadyRated = cursor.moveToFirst();
        cursor.close();

        if (alreadyRated) {
            int rows = db.update(TABLE_RATINGS, values, "user_id = ? AND movie_id = ?",
                    new String[]{String.valueOf(userId), String.valueOf(movieId)});
            return rows > 0;
        } else {
            values.put("user_id", userId);
            values.put("movie_id", movieId);
            long result = db.insert(TABLE_RATINGS, null, values);
            return result != -1;
        }
    }
}
