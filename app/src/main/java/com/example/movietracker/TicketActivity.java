package com.example.movietracker;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.movietracker.utils.AdsHelper;
import com.example.movietracker.utils.Constants;
import com.example.movietracker.utils.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

public class TicketActivity extends AppCompatActivity {

    private int userId;
    private String movieTitle = "";
    private EditText etMovie;
    private TextView tvMovieTitle;

    private static final String[][] PARTNERS = {
            {"TIX ID", "Platform resmi pembelian tiket Cinema XXI, CGV, dan jaringan bioskop lain.", "https://www.tix.id/"},
            {"Cinema XXI", "Jadwal dan informasi bioskop Cinema XXI di seluruh Indonesia.", "https://www.cinema21.co.id/"},
            {"CGV Indonesia", "Jadwal film dan pembelian tiket resmi CGV.", "https://www.cgv.id/"},
            {"Cinépolis Indonesia", "Jadwal film dan tiket resmi Cinépolis.", "https://www.cinepolis.co.id/"}
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        userId = getIntent().getIntExtra(Constants.EXTRA_USER_ID, -1);
        if (userId == -1) {
            SessionManager.redirectToLogin(this);
            return;
        }

        movieTitle = getIntent().getStringExtra(Constants.EXTRA_MOVIE_TITLE);
        if (movieTitle == null) movieTitle = "";

        setContentView(R.layout.activity_ticket);

        findViewById(R.id.ibBack).setOnClickListener(v -> finish());
        etMovie = findViewById(R.id.etTicketMovie);
        tvMovieTitle = findViewById(R.id.tvTicketMovieTitle);
        etMovie.setText(movieTitle);
        updateTitleLabel(movieTitle);

        etMovie.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateTitleLabel(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        findViewById(R.id.btnCopyTitle).setOnClickListener(v -> copyTitle(true));
        findViewById(R.id.btnSearchSchedule).setOnClickListener(v -> searchSchedule());
        findViewById(R.id.btnNearbyFromTickets).setOnClickListener(v -> {
            Intent i = new Intent(this, NearbyCinemaActivity.class);
            i.putExtra(Constants.EXTRA_USER_ID, userId);
            startActivity(i);
        });

        buildPartners();
        AdsHelper.attachBanner(this, findViewById(R.id.adContainerTickets), userId);
    }

    private void updateTitleLabel(String title) {
        String trimmed = title == null ? "" : title.trim();
        tvMovieTitle.setText(trimmed.isEmpty() ? "Belum memilih film" : "Film: " + trimmed);
    }

    private void buildPartners() {
        LinearLayout container = findViewById(R.id.llTicketPartners);
        container.removeAllViews();

        for (String[] partner : PARTNERS) {
            String name = partner[0];
            String description = partner[1];
            String url = partner[2];

            MaterialCardView card = new MaterialCardView(this);
            card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.surface));
            card.setRadius(dp(18));
            card.setCardElevation(0);
            card.setStrokeColor(ContextCompat.getColor(this, R.color.divider));
            card.setStrokeWidth(dp(1));
            card.setClickable(true);
            card.setFocusable(true);
            card.setForeground(ContextCompat.getDrawable(this, R.drawable.ui_touch_ripple));

            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = dp(10);
            card.setLayoutParams(cardLp);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(14), dp(12), dp(14));

            ImageView icon = new ImageView(this);
            icon.setImageResource(R.drawable.ui_ticket);
            icon.setBackgroundResource(R.drawable.ui_icon_bg);
            icon.setPadding(dp(8), dp(8), dp(8), dp(8));
            icon.setColorFilter(ContextCompat.getColor(this, R.color.accent_orange));
            row.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));

            LinearLayout textBox = new LinearLayout(this);
            textBox.setOrientation(LinearLayout.VERTICAL);
            textBox.setPadding(dp(12), 0, dp(8), 0);
            LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            textBox.setLayoutParams(textLp);

            TextView tvName = new TextView(this);
            tvName.setText(name);
            tvName.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvName.setTextSize(15);
            tvName.setTypeface(null, android.graphics.Typeface.BOLD);
            textBox.addView(tvName);

            TextView tvDesc = new TextView(this);
            tvDesc.setText(description);
            tvDesc.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            tvDesc.setTextSize(11);
            tvDesc.setLineSpacing(0, 1.05f);
            textBox.addView(tvDesc);

            row.addView(textBox);

            TextView open = new TextView(this);
            open.setText("Buka");
            open.setTextColor(ContextCompat.getColor(this, R.color.accent_orange));
            open.setTextSize(12);
            open.setTypeface(null, android.graphics.Typeface.BOLD);
            row.addView(open);

            card.addView(row);
            card.setOnClickListener(v -> openPartner(name, url));
            container.addView(card);
        }
    }

    private void openPartner(String name, String url) {
        String title = etMovie.getText() == null ? "" : etMovie.getText().toString().trim();
        if (!title.isEmpty()) {
            copyToClipboard(title);
            Toast.makeText(this,
                    "Judul film disalin. Tempel di pencarian " + name + ".",
                    Toast.LENGTH_LONG).show();
        }
        openUrl(url);
    }

    private void searchSchedule() {
        String title = etMovie.getText() == null ? "" : etMovie.getText().toString().trim();
        String query;
        if (title.isEmpty()) {
            query = "jadwal film bioskop terdekat";
        } else {
            query = "jadwal film " + title + " bioskop";
        }
        openUrl("https://www.google.com/search?q=" + Uri.encode(query));
    }

    private void copyTitle(boolean showToast) {
        String title = etMovie.getText() == null ? "" : etMovie.getText().toString().trim();
        if (title.isEmpty()) {
            Toast.makeText(this, "Isi judul film dulu", Toast.LENGTH_SHORT).show();
            return;
        }
        copyToClipboard(title);
        if (showToast) {
            Toast.makeText(this, "Judul film disalin", Toast.LENGTH_SHORT).show();
        }
    }

    private void copyToClipboard(String text) {
        ClipboardManager clipboard =
                (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Judul film", text));
        }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "Browser tidak tersedia", Toast.LENGTH_SHORT).show();
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}
