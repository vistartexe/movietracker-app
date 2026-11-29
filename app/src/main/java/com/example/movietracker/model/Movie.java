package com.example.movietracker.model;

public class Movie {
    private final int id;            // sama dengan ID film di TMDB
    private final String title;
    private final String genre;      // semua genre, mis. "Action, Sci-Fi"
    private final int year;          // 0 jika tidak diketahui
    private final String synopsis;
    private final String poster;     // URL poster TMDB; kosong jika tidak ada
    private final int runtime;       // menit; 0 jika belum diketahui
    private final double voteAverage; // skor TMDB (0-10); 0 jika belum ada
    private final double averageRating; // rata-rata rating pengguna aplikasi; 0 jika belum ada
    private final int ratingCount;

    public Movie(int id, String title, String genre, int year, String synopsis,
                 String poster, int runtime, double voteAverage,
                 double averageRating, int ratingCount) {
        this.id = id;
        this.title = title;
        this.genre = genre;
        this.year = year;
        this.synopsis = synopsis;
        this.poster = poster;
        this.runtime = runtime;
        this.voteAverage = voteAverage;
        this.averageRating = averageRating;
        this.ratingCount = ratingCount;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getGenre() { return genre; }
    public int getYear() { return year; }
    public String getSynopsis() { return synopsis; }
    public String getPoster() { return poster; }
    public int getRuntime() { return runtime; }
    public double getVoteAverage() { return voteAverage; }
    public double getAverageRating() { return averageRating; }
    public int getRatingCount() { return ratingCount; }
}
