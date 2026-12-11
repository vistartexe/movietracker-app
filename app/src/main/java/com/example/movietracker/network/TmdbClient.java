package com.example.movietracker.network;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.example.movietracker.BuildConfig;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Klien sederhana untuk The Movie Database (TMDB) API v3: https://developer.themoviedb.org
 * Tanpa library tambahan (HttpURLConnection + org.json bawaan Android).
 * API key dibaca dari local.properties (TMDB_API_KEY) lewat BuildConfig.
 */
public final class TmdbClient {

    /** Callback selalu dipanggil di main thread. */
    public interface Callback<T> {
        void onSuccess(T result);

        void onError(String message);
    }

    private static final String BASE_URL = "https://api.themoviedb.org/3";
    private static final String POSTER_BASE = "https://image.tmdb.org/t/p/w342";
    private static final String LANGUAGE = "id-ID";

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    // Genre aplikasi -> ID genre TMDB
    private static final Map<String, Integer> APP_GENRE_IDS = new HashMap<>();
    // ID genre TMDB -> nama genre (daftar resmi TMDB)
    private static final Map<Integer, String> GENRE_NAMES = new HashMap<>();

    static {
        APP_GENRE_IDS.put("Action", 28);
        APP_GENRE_IDS.put("Comedy", 35);
        APP_GENRE_IDS.put("Horror", 27);
        APP_GENRE_IDS.put("Romance", 10749);
        APP_GENRE_IDS.put("Sci-Fi", 878);
        APP_GENRE_IDS.put("Fantasy", 14);

        GENRE_NAMES.put(28, "Action");
        GENRE_NAMES.put(12, "Adventure");
        GENRE_NAMES.put(16, "Animation");
        GENRE_NAMES.put(35, "Comedy");
        GENRE_NAMES.put(80, "Crime");
        GENRE_NAMES.put(99, "Documentary");
        GENRE_NAMES.put(18, "Drama");
        GENRE_NAMES.put(10751, "Family");
        GENRE_NAMES.put(14, "Fantasy");
        GENRE_NAMES.put(36, "History");
        GENRE_NAMES.put(27, "Horror");
        GENRE_NAMES.put(10402, "Music");
        GENRE_NAMES.put(9648, "Mystery");
        GENRE_NAMES.put(10749, "Romance");
        GENRE_NAMES.put(878, "Sci-Fi");
        GENRE_NAMES.put(10770, "TV Movie");
        GENRE_NAMES.put(53, "Thriller");
        GENRE_NAMES.put(10752, "War");
        GENRE_NAMES.put(37, "Western");
    }

    private TmdbClient() {
    }

    public static boolean hasApiKey() {
        return BuildConfig.TMDB_API_KEY != null && !BuildConfig.TMDB_API_KEY.trim().isEmpty();
    }

    /** ID genre TMDB untuk genre aplikasi, atau null jika tidak dikenal. */
    public static Integer genreIdFor(String appGenre) {
        return appGenre == null ? null : APP_GENRE_IDS.get(appGenre);
    }

    public static final String MSG_NO_KEY =
            "API key TMDB belum diisi. Tambahkan TMDB_API_KEY di local.properties (lihat README).";

    // =====================================================================
    // API ASINKRON (callback di main thread)
    // =====================================================================

    /** Mengambil film populer (urut popularitas) dengan filter opsional, sebanyak {@code pages} halaman. */
    public static void discover(Integer genreId, Integer minRuntime, Integer maxRuntime,
                                int startPage, int pages, Callback<List<TmdbMovie>> callback) {
        EXECUTOR.execute(() -> {
            try {
                List<TmdbMovie> all = new ArrayList<>();
                for (int p = startPage; p < startPage + pages; p++) {
                    List<TmdbMovie> chunk = discoverSync(genreId, minRuntime, maxRuntime, p);
                    all.addAll(chunk);
                    if (chunk.size() < 20) break; // halaman terakhir
                }
                MAIN.post(() -> callback.onSuccess(all));
            } catch (IOException e) {
                String msg = friendlyMessage(e);
                MAIN.post(() -> callback.onError(msg));
            }
        });
    }

    /** Film yang sedang tayang di bioskop (halaman 1). */
    public static void nowPlaying(Callback<List<TmdbMovie>> callback) {
        nowPlaying(1, callback);
    }

    public static void nowPlaying(int page, Callback<List<TmdbMovie>> callback) {
        EXECUTOR.execute(() -> {
            try {
                List<TmdbMovie> list = nowPlayingSync(page);
                MAIN.post(() -> callback.onSuccess(list));
            } catch (IOException e) {
                String msg = friendlyMessage(e);
                MAIN.post(() -> callback.onError(msg));
            }
        });
    }

    /** Film yang sedang tren minggu ini (halaman 1). */
    public static void trending(Callback<List<TmdbMovie>> callback) {
        trending(1, callback);
    }

    public static void trending(int page, Callback<List<TmdbMovie>> callback) {
        EXECUTOR.execute(() -> {
            try {
                List<TmdbMovie> list = trendingSync(page);
                MAIN.post(() -> callback.onSuccess(list));
            } catch (IOException e) {
                String msg = friendlyMessage(e);
                MAIN.post(() -> callback.onError(msg));
            }
        });
    }

    /** Penyedia streaming/sewa/beli resmi untuk film (wilayah Indonesia). */
    public static void watchProviders(int movieId, Callback<List<WatchProvider>> callback) {
        EXECUTOR.execute(() -> {
            try {
                List<WatchProvider> list = watchProvidersSync(movieId);
                MAIN.post(() -> callback.onSuccess(list));
            } catch (IOException e) {
                String msg = friendlyMessage(e);
                MAIN.post(() -> callback.onError(msg));
            }
        });
    }

    /**
     * Memeriksa apakah film benar-benar sedang tayang di bioskop Indonesia
     * (endpoint now_playing TMDB dengan region=ID, 3 halaman pertama).
     */
    public static void isNowPlayingInCinemas(int movieId, Callback<Boolean> callback) {
        EXECUTOR.execute(() -> {
            try {
                boolean found = false;
                for (int page = 1; page <= 3 && !found; page++) {
                    JSONObject json = getJson(baseUri("/movie/now_playing")
                            .appendQueryParameter("region", "ID")
                            .appendQueryParameter("page", String.valueOf(page))
                            .build().toString());
                    JSONArray results = json.optJSONArray("results");
                    if (results == null || results.length() == 0) break;
                    for (int i = 0; i < results.length(); i++) {
                        JSONObject o = results.optJSONObject(i);
                        if (o != null && o.optInt("id", -1) == movieId) {
                            found = true;
                            break;
                        }
                    }
                    if (page >= json.optInt("total_pages", 1)) break;
                }
                final boolean result = found;
                MAIN.post(() -> callback.onSuccess(result));
            } catch (IOException e) {
                String msg = friendlyMessage(e);
                MAIN.post(() -> callback.onError(msg));
            }
        });
    }

    /** Mengambil detail satu film (durasi, genre lengkap, sinopsis). */
    public static void detail(int movieId, Callback<TmdbMovie> callback) {
        EXECUTOR.execute(() -> {
            try {
                TmdbMovie m = detailSync(movieId);
                MAIN.post(() -> callback.onSuccess(m));
            } catch (IOException e) {
                String msg = friendlyMessage(e);
                MAIN.post(() -> callback.onError(msg));
            }
        });
    }

    // =====================================================================
    // API SINKRON (WAJIB dipanggil dari background thread)
    // =====================================================================

    public static List<TmdbMovie> discoverSync(Integer genreId, Integer minRuntime,
                                               Integer maxRuntime, int page) throws IOException {
        Uri.Builder b = baseUri("/discover/movie")
                .appendQueryParameter("include_adult", "false")
                .appendQueryParameter("sort_by", "popularity.desc")
                .appendQueryParameter("vote_count.gte", "300")
                .appendQueryParameter("page", String.valueOf(page));
        if (genreId != null) b.appendQueryParameter("with_genres", String.valueOf(genreId));
        if (minRuntime != null) b.appendQueryParameter("with_runtime.gte", String.valueOf(minRuntime));
        if (maxRuntime != null) b.appendQueryParameter("with_runtime.lte", String.valueOf(maxRuntime));

        JSONObject json = getJson(b.build().toString());
        return parseMovieArray(json);
    }

    /** Film yang sedang tayang di bioskop Indonesia (kombinasi rilis film bioskop Indonesia 2024+ & internasional). */
    public static List<TmdbMovie> nowPlayingSync(int page) throws IOException {
        List<TmdbMovie> result = new ArrayList<>();
        List<Integer> seenIds = new ArrayList<>();
        int minYear = 2024;

        // 1. Film Lokal Indonesia yang rilis di bioskop tanah air (tahun 2024+)
        try {
            Uri.Builder bIndo = baseUri("/discover/movie")
                    .appendQueryParameter("with_origin_country", "ID")
                    .appendQueryParameter("primary_release_date.gte", minYear + "-01-01")
                    .appendQueryParameter("sort_by", "primary_release_date.desc")
                    .appendQueryParameter("page", String.valueOf(page));
            JSONObject jsonIndo = getJson(bIndo.build().toString());
            List<TmdbMovie> indoMovies = parseMovieArray(jsonIndo);
            for (TmdbMovie m : indoMovies) {
                if (m != null && m.id != 0 && m.year >= minYear && !seenIds.contains(m.id)) {
                    seenIds.add(m.id);
                    result.add(m);
                }
            }
        } catch (Exception ignored) {
            // Jika request film lokal gagal, tetap lanjut ke endpoint kini tayang
        }

        // 2. Film Internasional & Rilis Resmi di Wilayah Bioskop Indonesia (region=ID, tahun 2024+)
        try {
            Uri.Builder bNow = baseUri("/movie/now_playing")
                    .appendQueryParameter("region", "ID")
                    .appendQueryParameter("page", String.valueOf(page));
            JSONObject jsonNow = getJson(bNow.build().toString());
            List<TmdbMovie> nowMovies = parseMovieArray(jsonNow);

            // Selipkan (interleave) film internasional agar seimbang dengan film bioskop Indonesia
            int insertIndex = 1;
            for (TmdbMovie m : nowMovies) {
                if (m != null && m.id != 0 && m.year >= minYear && !seenIds.contains(m.id)) {
                    seenIds.add(m.id);
                    if (insertIndex < result.size()) {
                        result.add(insertIndex, m);
                        insertIndex += 2;
                    } else {
                        result.add(m);
                    }
                }
            }
        } catch (Exception e) {
            if (result.isEmpty()) {
                throw new IOException("Gagal mengambil daftar film yang sedang tayang di bioskop", e);
            }
        }

        return result;
    }

    /** Film tren minggu ini, diambil langsung dari endpoint trending TMDB. */
    public static List<TmdbMovie> trendingSync(int page) throws IOException {
        Uri.Builder b = baseUri("/trending/movie/week")
                .appendQueryParameter("page", String.valueOf(page));
        JSONObject json = getJson(b.build().toString());
        return parseMovieArray(json);
    }

    public static List<WatchProvider> watchProvidersSync(int movieId) throws IOException {
        JSONObject json = getJson(baseUri("/movie/" + movieId + "/watch/providers").build().toString());
        List<WatchProvider> out = new ArrayList<>();
        JSONObject results = json.optJSONObject("results");
        if (results == null) return out;
        JSONObject region = results.optJSONObject("ID");
        if (region == null) region = results.optJSONObject("US");
        if (region == null) return out;

        String fallbackLink = region.optString("link", "");
        collectProviders(region.optJSONArray("flatrate"), "Streaming", fallbackLink, out);
        collectProviders(region.optJSONArray("free"), "Gratis", fallbackLink, out);
        collectProviders(region.optJSONArray("ads"), "Dengan iklan", fallbackLink, out);
        if (out.isEmpty()) {
            collectProviders(region.optJSONArray("rent"), "Sewa", fallbackLink, out);
            collectProviders(region.optJSONArray("buy"), "Beli", fallbackLink, out);
        }
        return out;
    }

    private static void collectProviders(JSONArray array, String type, String fallbackLink,
                                         List<WatchProvider> out) {
        if (array == null) return;
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o == null) continue;
            String name = o.optString("provider_name", "").trim();
            if (name.isEmpty()) continue;

            boolean duplicate = false;
            for (WatchProvider existing : out) {
                if (existing.name.equalsIgnoreCase(name)) {
                    duplicate = true;
                    break;
                }
            }
            if (duplicate) continue;

            WatchProvider p = new WatchProvider();
            p.name = name;
            p.type = type;
            p.link = fallbackLink;
            String logo = o.optString("logo_path", "");
            if (!logo.isEmpty() && !logo.equals("null")) {
                p.logoUrl = "https://image.tmdb.org/t/p/w92" + logo;
            }
            out.add(p);
        }
    }

    private static List<TmdbMovie> parseMovieArray(JSONObject json) throws IOException {
        List<TmdbMovie> list = new ArrayList<>();
        try {
            JSONArray results = json.optJSONArray("results");
            if (results == null) return list;
            for (int i = 0; i < results.length(); i++) {
                TmdbMovie m = parseListItem(results.getJSONObject(i));
                if (m != null) list.add(m);
            }
        } catch (JSONException e) {
            throw new IOException("Format data TMDB tidak dikenali", e);
        }
        return list;
    }

    public static TmdbMovie detailSync(int movieId) throws IOException {
        JSONObject json = getJson(baseUri("/movie/" + movieId).build().toString());
        try {
            TmdbMovie m = parseCommon(json);
            m.runtime = json.optInt("runtime", 0);

            JSONArray genres = json.optJSONArray("genres");
            List<Integer> ids = new ArrayList<>();
            if (genres != null) {
                for (int i = 0; i < genres.length(); i++) ids.add(genres.getJSONObject(i).optInt("id"));
            }
            applyGenres(m, ids);

            // Sinopsis Bahasa Indonesia sering kosong untuk film tertentu -> cadangan Bahasa Inggris
            if (m.overview.isEmpty()) {
                Uri.Builder en = Uri.parse(BASE_URL + "/movie/" + movieId).buildUpon()
                        .appendQueryParameter("api_key", BuildConfig.TMDB_API_KEY.trim())
                        .appendQueryParameter("language", "en-US");
                m.overview = getJson(en.build().toString()).optString("overview", "").trim();
            }
            return m;
        } catch (JSONException e) {
            throw new IOException("Format data TMDB tidak dikenali", e);
        }
    }

    // =====================================================================
    // INTERNAL
    // =====================================================================

    private static Uri.Builder baseUri(String path) throws IOException {
        if (!hasApiKey()) throw new IOException(MSG_NO_KEY);
        return Uri.parse(BASE_URL + path).buildUpon()
                .appendQueryParameter("api_key", BuildConfig.TMDB_API_KEY.trim())
                .appendQueryParameter("language", LANGUAGE);
    }

    private static TmdbMovie parseListItem(JSONObject o) throws JSONException {
        if (o.optInt("id", 0) == 0) return null;
        TmdbMovie m = parseCommon(o);
        JSONArray ids = o.optJSONArray("genre_ids");
        List<Integer> list = new ArrayList<>();
        if (ids != null) {
            for (int i = 0; i < ids.length(); i++) list.add(ids.getInt(i));
        }
        applyGenres(m, list);
        return m;
    }

    private static TmdbMovie parseCommon(JSONObject o) {
        TmdbMovie m = new TmdbMovie();
        m.id = o.optInt("id");
        m.title = o.optString("title", "").trim();
        m.overview = o.optString("overview", "").trim();
        m.voteAverage = o.optDouble("vote_average", 0);
        String date = o.optString("release_date", "");
        if (date.length() >= 4) {
            try {
                m.year = Integer.parseInt(date.substring(0, 4));
            } catch (NumberFormatException ignored) {
                m.year = 0;
            }
        }
        // optString("poster_path") mengembalikan "null" jika nilainya JSON null -> pakai isNull
        if (!o.isNull("poster_path")) {
            String path = o.optString("poster_path", "");
            if (!path.isEmpty()) m.posterUrl = POSTER_BASE + path;
        }
        return m;
    }

    private static void applyGenres(TmdbMovie m, List<Integer> ids) {
        StringBuilder label = new StringBuilder();
        for (int id : ids) {
            String name = GENRE_NAMES.get(id);
            if (name == null) continue;
            if (label.length() > 0) label.append(", ");
            label.append(name);
            if (APP_GENRE_IDS.containsKey(name) && !m.appGenres.contains(name)) m.appGenres.add(name);
        }
        m.genreLabel = label.toString();
    }

    private static JSONObject getJson(String urlString) throws IOException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlString).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Accept", "application/json");

            int code = conn.getResponseCode();
            if (code == 401) {
                throw new IOException("API key TMDB tidak valid. Periksa TMDB_API_KEY di local.properties.");
            }
            if (code == 429) {
                throw new IOException("Terlalu banyak permintaan ke TMDB. Coba lagi sebentar lagi.");
            }
            if (code < 200 || code >= 300) {
                throw new IOException("Server TMDB mengembalikan kode " + code);
            }
            try (InputStream in = conn.getInputStream();
                 BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
                return new JSONObject(sb.toString());
            }
        } catch (JSONException e) {
            throw new IOException("Respons TMDB tidak valid", e);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String friendlyMessage(IOException e) {
        if (e instanceof UnknownHostException) return "Tidak ada koneksi internet.";
        if (e instanceof SocketTimeoutException) return "Koneksi ke TMDB timeout. Coba lagi.";
        return e.getMessage() != null ? e.getMessage() : "Gagal mengambil data film.";
    }
}
