package com.example.movietracker;

import android.app.Application;

import com.example.movietracker.utils.AdsHelper;

public class MovieTrackerApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        AdsHelper.initialize(this);
    }
}
