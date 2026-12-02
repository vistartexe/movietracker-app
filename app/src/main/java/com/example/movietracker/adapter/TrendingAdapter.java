package com.example.movietracker.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.movietracker.R;
import com.example.movietracker.network.TmdbMovie;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Carousel film tren di halaman Home. */
public class TrendingAdapter extends RecyclerView.Adapter<TrendingAdapter.Holder> {

    public interface OnMovieClick {
        void onClick(TmdbMovie movie);
    }

    private final Context context;
    private final List<TmdbMovie> items = new ArrayList<>();
    private final OnMovieClick listener;

    public TrendingAdapter(Context context, OnMovieClick listener) {
        this.context = context;
        this.listener = listener;
    }

    public void submit(List<TmdbMovie> movies) {
        items.clear();
        if (movies != null) {
            items.addAll(movies);
        }
        notifyDataSetChanged();
    }

    public int size() {
        return items.size();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_trending, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        TmdbMovie movie = items.get(position);
        holder.tvTitle.setText(movie.title);
        holder.tvRating.setText(String.format(Locale.getDefault(), "★ %.1f", movie.voteAverage));

        String meta = movie.year > 0 ? String.valueOf(movie.year) : "";
        String genres = movie.genreLabel == null ? "" : movie.genreLabel.trim();
        if (!genres.isEmpty()) {
            meta += (meta.isEmpty() ? "" : " · ") + genres.split(",")[0].trim();
        }
        holder.tvMeta.setText(meta);

        if (movie.posterUrl != null && movie.posterUrl.startsWith("http")) {
            Glide.with(context).load(movie.posterUrl)
                    .placeholder(R.drawable.poster_action)
                    .error(R.drawable.poster_action)
                    .centerCrop()
                    .into(holder.ivPoster);
        } else {
            Glide.with(context).clear(holder.ivPoster);
            holder.ivPoster.setImageResource(R.drawable.poster_action);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(movie);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ImageView ivPoster;
        final TextView tvTitle;
        final TextView tvMeta;
        final TextView tvRating;

        Holder(@NonNull View itemView) {
            super(itemView);
            ivPoster = itemView.findViewById(R.id.ivTrendingPoster);
            tvTitle = itemView.findViewById(R.id.tvTrendingTitle);
            tvMeta = itemView.findViewById(R.id.tvTrendingMeta);
            tvRating = itemView.findViewById(R.id.tvTrendingRating);
        }
    }
}
