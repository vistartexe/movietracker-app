package com.example.movietracker.network;

import java.util.ArrayList;
import java.util.List;

/** Data film hasil parsing dari API TMDB (sebelum disimpan ke SQLite). */
public class TmdbMovie {
    public int id;
    public String title = "";
    public int year;
    public String overview = "";
    /** URL poster lengkap, atau string kosong jika film tidak punya poster. */
    public String posterUrl = "";
    public double voteAverage;
    /** Durasi dalam menit; 0 jika belum diketahui (endpoint daftar tidak menyertakan durasi). */
    public int runtime;
    /** Semua genre film, mis. "Action, Sci-Fi, Adventure". */
    public String genreLabel = "";
    /** Hanya genre aplikasi (Action, Comedy, Horror, Romance, Sci-Fi) yang dimiliki film ini. */
    public List<String> appGenres = new ArrayList<>();
}
