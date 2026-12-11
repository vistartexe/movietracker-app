package com.example.movietracker.utils;

import android.net.Uri;

import java.util.Locale;

/**
 * Tautan pencarian resmi platform streaming.
 * Dipakai oleh halaman detail dan rekomendasi AI agar "Tonton di mana" selalu punya tujuan.
 */
public final class StreamingLinks {

    private StreamingLinks() {
    }

    /**
     * Halaman pencarian resmi untuk nama penyedia TMDB.
     * Mengembalikan null jika penyedia belum dikenal.
     */
    public static String officialUrl(String providerName, String movieTitle) {
        String name = providerName == null ? "" : providerName.toLowerCase(Locale.ROOT);
        String title = Uri.encode(movieTitle == null ? "" : movieTitle.trim());

        if (name.contains("netflix")) {
            return "https://www.netflix.com/search?q=" + title;
        }
        if (name.contains("prime") || name.contains("amazon")) {
            return "https://www.primevideo.com/search?phrase=" + title;
        }
        if (name.contains("disney") || name.contains("hotstar")) {
            return "https://www.hotstar.com/id/search?q=" + title;
        }
        if (name.contains("apple")) {
            return "https://tv.apple.com/search?term=" + title;
        }
        if (name.contains("youtube")) {
            return "https://www.youtube.com/results?search_query=" + title + "+movie";
        }
        if (name.contains("google play")) {
            return "https://play.google.com/store/search?q=" + title + "&c=movies";
        }
        if (name.contains("vidio")) {
            return "https://www.vidio.com/search?q=" + title;
        }
        if (name.contains("viu")) {
            return "https://www.viu.com/ott/id/id/search?q=" + title;
        }
        if (name.contains("wetv")) {
            return "https://wetv.vip/id/search?q=" + title;
        }
        if (name.contains("iqiyi") || name.contains("iq.com")) {
            return "https://www.iq.com/search?query=" + title;
        }
        if (name.contains("catchplay")) {
            return "https://www.catchplay.com/search?q=" + title;
        }
        if (name.contains("hbo go")) {
            return "https://www.hbogoasia.id/search?q=" + title;
        }
        if (name.contains("hbo") || name.contains("max")) {
            return "https://www.max.com/search?q=" + title;
        }
        if (name.contains("mubi")) {
            return "https://mubi.com/id/search/films?query=" + title;
        }
        return null;
    }

    /** Pencarian agregator legal untuk menemukan semua platform yang tersedia. */
    public static String justWatchUrl(String movieTitle) {
        return "https://www.justwatch.com/id/search?q="
                + Uri.encode(movieTitle == null ? "" : movieTitle.trim());
    }

    /** Cadangan terakhir: pencarian Google. */
    public static String googleSearchUrl(String movieTitle) {
        return "https://www.google.com/search?q="
                + Uri.encode((movieTitle == null ? "" : movieTitle.trim()) + " tonton streaming resmi");
    }

    /** Jadwal film di jaringan bioskop tertentu (pencarian terarah ke nama bioskop + judul). */
    public static String cinemaScheduleUrl(String cinemaName, String movieTitle) {
        String t = movieTitle == null ? "" : movieTitle.trim();
        return "https://www.google.com/search?q=" + Uri.encode("jadwal " + t + " " + cinemaName);
    }

    /** Peta: bioskop terdekat dari jaringan tertentu. */
    public static String cinemaMapsUrl(String cinemaName) {
        return "https://www.google.com/maps/search/?api=1&query=" + Uri.encode(cinemaName);
    }

    public static String mapsSearchUrl(String query, double lat, double lng) {
        return "https://www.google.com/maps/search/?api=1&query="
                + Uri.encode(query + " " + lat + "," + lng);
    }
}
