package com.example.movietracker;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.movietracker.ui.CinemaMapView;
import com.example.movietracker.utils.AdsHelper;
import com.example.movietracker.utils.Constants;
import com.example.movietracker.utils.SessionManager;
import com.google.android.material.card.MaterialCardView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Halaman bioskop terdekat dengan penyesuaian wilayah pengguna & peta gaya Google Maps.
 */
public class NearbyCinemaActivity extends AppCompatActivity {

    private static final int REQ_LOCATION = 701;

    // Default lokasi: Semarang (UIN Walisongo / Ngaliyan - sesuai gambar contoh)
    private static final double DEFAULT_LAT = -6.984500;
    private static final double DEFAULT_LNG = 110.347000;

    private int userId;
    private TextView tvStatus;
    private TextView tvCinemaHint;
    private TextView tvCinemaEmpty;
    private LinearLayout llCinemaList;
    private CinemaMapView cinemaMapView;

    private double lat = DEFAULT_LAT;
    private double lng = DEFAULT_LNG;
    private boolean usingDefaultLocation = true;
    private String detectedRegionName = "Semarang & Sekitarnya";
    private String regionCode = "SEMARANG";
    private android.location.LocationListener locationListener;

    private static final class Cinema {
        String name = "";
        String address = "";
        double lat;
        double lng;
        double rating;
        double distanceMeters = -1;
    }

    private static final class CinemaSeed {
        final String name;
        final String address;
        final double lat;
        final double lng;
        final double rating;

        CinemaSeed(String name, String address, double lat, double lng, double rating) {
            this.name = name;
            this.address = address;
            this.lat = lat;
            this.lng = lng;
            this.rating = rating;
        }
    }

    // 1. Seed Bioskop Semarang & Sekitarnya (Default / Gambar User)
    private static final CinemaSeed[] SEEDS_SEMARANG = {
            new CinemaSeed("DP Mall XXI Semarang",
                    "Jl. Pemuda No. 150, Sekayu, Semarang Tengah", -6.9836, 110.4102, 4.7),
            new CinemaSeed("Citra XXI Semarang",
                    "Mall Citraland Lt. 3, Simpang Lima, Semarang", -6.9904, 110.4227, 4.6),
            new CinemaSeed("Paragon XXI Semarang",
                    "Pollux Paragon Mall Lt. 3, Jl. Pemuda, Semarang", -6.9818, 110.4140, 4.7),
            new CinemaSeed("XXI The Park Semarang",
                    "The Park Mall, Jl. Madukoro Raya, Semarang Barat", -6.9720, 110.3950, 4.6),
            new CinemaSeed("Tentrem Mall XXI",
                    "Tentrem Mall Lt. 2, Jl. Gajah Mada, Semarang", -6.9865, 110.4208, 4.7),
            new CinemaSeed("Queen City XXI",
                    "Queen City Mall Lt. 3, Jl. Pemuda, Semarang", -6.9748, 110.4225, 4.6),
            new CinemaSeed("Cinépolis Java Supermall",
                    "Java Supermall Lt. 3, Jl. MT Haryono, Semarang", -6.9982, 110.4348, 4.5),
            new CinemaSeed("CGV Transmart Setiabudi",
                    "Transmart Srondol, Jl. Setiabudi, Banyumanik", -7.0592, 110.4178, 4.5),
            new CinemaSeed("Transmart Majapahit XXI",
                    "Jl. Brigjen Sudiarto No. 761, Pedurungan", -6.9997, 110.4632, 4.5),
            new CinemaSeed("Central City XXI Semarang",
                    "Central City Mall, Jl. Majapahit, Pedurungan", -7.0012, 110.4785, 4.4)
    };

    // 2. Seed Bioskop Area Jakarta & Jabodetabek
    private static final CinemaSeed[] SEEDS_JAKARTA = {
            new CinemaSeed("Cinema XXI Grand Indonesia",
                    "Jl. M.H. Thamrin No. 1, Jakarta Pusat", -6.1952, 106.8206, 4.6),
            new CinemaSeed("Plaza Indonesia XXI",
                    "Jl. M.H. Thamrin No. 28-30, Jakarta Pusat", -6.1934, 106.8207, 4.5),
            new CinemaSeed("CGV Grand Indonesia",
                    "West Mall Lt. 5, Jl. M.H. Thamrin, Jakarta Pusat", -6.1950, 106.8210, 4.5),
            new CinemaSeed("Plaza Senayan XXI",
                    "Jl. Asia Afrika No. 8, Jakarta Pusat", -6.2253, 106.7980, 4.6),
            new CinemaSeed("Senayan City XXI",
                    "Jl. Asia Afrika Lot 19, Jakarta Pusat", -6.2271, 106.7975, 4.5),
            new CinemaSeed("FX Sudirman XXI",
                    "Jl. Jend. Sudirman, Jakarta Pusat", -6.2249, 106.8080, 4.4),
            new CinemaSeed("Pacific Place XXI",
                    "Jl. Jend. Sudirman Kav. 52-53, Jakarta Selatan", -6.2254, 106.8090, 4.6),
            new CinemaSeed("Kota Kasablanka XXI",
                    "Jl. Casablanca Raya Kav. 88, Jakarta Selatan", -6.2245, 106.8425, 4.6),
            new CinemaSeed("Central Park XXI",
                    "Jl. Letjen S. Parman Kav. 28, Jakarta Barat", -6.1770, 106.7905, 4.6),
            new CinemaSeed("Mall Taman Anggrek XXI",
                    "Jl. Letjen S. Parman Kav. 21, Jakarta Barat", -6.1785, 106.7920, 4.4),
            new CinemaSeed("Gandaria City XXI",
                    "Jl. Sultan Iskandar Muda, Jakarta Selatan", -6.2415, 106.7834, 4.5),
            new CinemaSeed("Pondok Indah Mall XXI",
                    "Jl. Metro Duta Kav. UE, Jakarta Selatan", -6.2655, 106.7820, 4.5)
    };

    // 3. Seed Bioskop Area Surabaya
    private static final CinemaSeed[] SEEDS_SURABAYA = {
            new CinemaSeed("Tunjungan 3 XXI Surabaya",
                    "Tunjungan Plaza 3 Lt. 5, Jl. Basuki Rahmat, Surabaya", -7.2618, 112.7386, 4.7),
            new CinemaSeed("Pakuwon Mall XXI",
                    "Pakuwon Mall Lt. 2, Jl. Puncak Indah Lontar, Surabaya", -7.2890, 112.6756, 4.7),
            new CinemaSeed("Galaxy XXI Surabaya",
                    "Galaxy Mall 3 Lt. 4, Jl. Dharmahusada Indah, Surabaya", -7.2762, 112.7818, 4.6),
            new CinemaSeed("Grand City XXI Surabaya",
                    "Grand City Mall Lt. 4, Jl. Walikota Mustajab, Surabaya", -7.2625, 112.7505, 4.5),
            new CinemaSeed("Ciputra World XXI Surabaya",
                    "Ciputra World Lt. 4, Jl. Mayjen Sungkono, Surabaya", -7.2915, 112.7212, 4.6),
            new CinemaSeed("CGV Marvell City Surabaya",
                    "Marvell City Lt. 3, Jl. Raya Ngagel, Surabaya", -7.2902, 112.7435, 4.5)
    };

    // 4. Seed Bioskop Area Bandung
    private static final CinemaSeed[] SEEDS_BANDUNG = {
            new CinemaSeed("Paris Van Java XXI Bandung",
                    "PVJ Mall Lt. RL, Jl. Sukajadi, Bandung", -6.8894, 107.5960, 4.7),
            new CinemaSeed("Ciwalk XXI Bandung",
                    "Cihampelas Walk Lt. 2, Jl. Cihampelas, Bandung", -6.8936, 107.6045, 4.6),
            new CinemaSeed("23 Paskal XXI Bandung",
                    "23 Paskal Shopping Center Lt. 3, Pasir Kaliki", -6.9155, 107.5962, 4.7),
            new CinemaSeed("Trans Studio Mall XXI Bandung",
                    "TSM Bandung Lt. 3, Jl. Gatot Subroto, Bandung", -6.9255, 107.6362, 4.6),
            new CinemaSeed("Empire XXI Bandung",
                    "Bandung Indah Plaza, Jl. Merdeka, Bandung", -6.9080, 107.6105, 4.5)
    };

    // 5. Seed Bioskop Area Yogyakarta
    private static final CinemaSeed[] SEEDS_YOGYAKARTA = {
            new CinemaSeed("Empire XXI Jogja",
                    "Jl. Urip Sumoharjo No. 104, Gondokusuman, Yogyakarta", -7.7826, 110.3804, 4.6),
            new CinemaSeed("Jogja City XXI",
                    "Jogja City Mall Lt. 2, Jl. Magelang, Sleman", -7.7558, 110.3602, 4.6),
            new CinemaSeed("Sleman City Hall XXI",
                    "Sleman City Hall Lt. 2, Jl. Magelang, Sleman", -7.7275, 110.3605, 4.5),
            new CinemaSeed("CGV Sahid J-Walk",
                    "Sahid J-Walk Lt. 3, Jl. Babarsari, Depok, Sleman", -7.7812, 110.4075, 4.4),
            new CinemaSeed("CGV Transmart Maguwo",
                    "Transmart Carrefour Maguwo, Jl. Solo, Sleman", -7.7845, 110.4302, 4.5)
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        userId = getIntent().getIntExtra(Constants.EXTRA_USER_ID, -1);
        if (userId == -1) {
            SessionManager.redirectToLogin(this);
            return;
        }

        setContentView(R.layout.activity_nearby_cinema);

        tvStatus = findViewById(R.id.tvLocationStatus);
        tvCinemaHint = findViewById(R.id.tvCinemaHint);
        tvCinemaEmpty = findViewById(R.id.tvCinemaEmpty);
        llCinemaList = findViewById(R.id.llCinemaList);
        cinemaMapView = findViewById(R.id.cinemaMapView);

        cinemaMapView.setOnMarkerClickListener(tag -> {
            if (tag instanceof Cinema) openCinema((Cinema) tag);
        });

        findViewById(R.id.ibBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnRefreshLocation).setOnClickListener(v -> requestLocation());
        findViewById(R.id.btnOpenMaps).setOnClickListener(v -> openMapsApp());
        findViewById(R.id.btnSearchCinema).setOnClickListener(v -> openMapsWeb());

        AdsHelper.attachBanner(this, findViewById(R.id.adContainerNearby), userId);

        if (hasLocationPermission()) {
            readLocationAndLoad();
            startLocationUpdates();
        } else {
            tvStatus.setText("Peta & contoh bioskop disesuaikan dengan area Semarang. Izinkan lokasi untuk menghitung jarak presisi.");
            loadNearbyCinemas();
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION},
                    REQ_LOCATION);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasLocationPermission()) {
            readLocationAndLoad();
            startLocationUpdates();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopLocationUpdates();
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestLocation() {
        if (!hasLocationPermission()) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION},
                    REQ_LOCATION);
            return;
        }
        readLocationAndLoad();
        startLocationUpdates();
    }

    @SuppressWarnings("MissingPermission")
    private void startLocationUpdates() {
        if (!hasLocationPermission()) return;
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (lm == null) return;

        if (locationListener == null) {
            locationListener = new android.location.LocationListener() {
                @Override
                public void onLocationChanged(@NonNull Location location) {
                    lat = location.getLatitude();
                    lng = location.getLongitude();
                    usingDefaultLocation = false;
                    detectRegionName(lat, lng);
                    tvStatus.setText(String.format(Locale.getDefault(),
                            "Wilayah: %s (%.4f, %.4f). Jarak dihitung dari posisimu.",
                            detectedRegionName, lat, lng));
                    loadNearbyCinemas();
                }

                @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
                @Override public void onProviderEnabled(@NonNull String provider) {}
                @Override public void onProviderDisabled(@NonNull String provider) {}
            };
        }

        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5000, 10, locationListener);
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000, 10, locationListener);
            }
        } catch (SecurityException | IllegalArgumentException ignored) {
        }
    }

    private void stopLocationUpdates() {
        if (locationListener != null) {
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            if (lm != null) {
                try {
                    lm.removeUpdates(locationListener);
                } catch (SecurityException | IllegalArgumentException ignored) {
                }
            }
        }
    }

    @SuppressWarnings("MissingPermission")
    private void readLocationAndLoad() {
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        Location best = null;
        if (lm != null) {
            String[] providers = {LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER};
            for (String provider : providers) {
                try {
                    Location candidate = lm.getLastKnownLocation(provider);
                    if (candidate == null) continue;
                    if (best == null || candidate.getTime() > best.getTime()) best = candidate;
                } catch (SecurityException | IllegalArgumentException ignored) {
                }
            }
        }

        if (best != null) {
            lat = best.getLatitude();
            lng = best.getLongitude();
            usingDefaultLocation = false;

            // Deteksi nama kota / wilayah via Geocoder jika tersedia
            detectRegionName(lat, lng);

            tvStatus.setText(String.format(Locale.getDefault(),
                    "Wilayah: %s (%.4f, %.4f). Jarak dihitung dari posisimu.",
                    detectedRegionName, lat, lng));
        } else {
            usingDefaultLocation = true;
            detectedRegionName = "Semarang & Sekitarnya";
            regionCode = "SEMARANG";
            tvStatus.setText("Lokasi perangkat belum tersedia. Menampilkan peta & bioskop area Semarang (sesuai contoh). Tekan Perbarui.");
        }
        loadNearbyCinemas();
    }

    private void detectRegionName(double latitude, double longitude) {
        if (!Geocoder.isPresent()) {
            determineRegionFromCoords(latitude, longitude);
            return;
        }

        try {
            Geocoder geocoder = new Geocoder(this, Locale.getDefault());
            List<Address> addresses = geocoder.getFromLocation(latitude, longitude, 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address addr = addresses.get(0);
                String city = addr.getLocality();
                if (city == null || city.isEmpty()) city = addr.getSubAdminArea();
                if (city == null || city.isEmpty()) city = addr.getAdminArea();
                if (city != null && !city.isEmpty()) {
                    detectedRegionName = city;
                } else {
                    determineRegionFromCoords(latitude, longitude);
                }
            } else {
                determineRegionFromCoords(latitude, longitude);
            }
        } catch (IOException | IllegalArgumentException e) {
            determineRegionFromCoords(latitude, longitude);
        }
    }

    private void determineRegionFromCoords(double latitude, double longitude) {
        // Hitung jarak ke pusat kota-kota utama
        double distSemarang = getDistanceKm(latitude, longitude, -6.9845, 110.3470);
        double distJakarta = getDistanceKm(latitude, longitude, -6.2000, 106.8166);
        double distSurabaya = getDistanceKm(latitude, longitude, -7.2575, 112.7521);
        double distBandung = getDistanceKm(latitude, longitude, -6.9175, 107.6191);
        double distJogja = getDistanceKm(latitude, longitude, -7.7956, 110.3695);

        if (distSemarang <= 60) {
            detectedRegionName = "Semarang & Sekitarnya";
            regionCode = "SEMARANG";
        } else if (distJakarta <= 60) {
            detectedRegionName = "Jakarta & Jabodetabek";
            regionCode = "JAKARTA";
        } else if (distSurabaya <= 60) {
            detectedRegionName = "Surabaya";
            regionCode = "SURABAYA";
        } else if (distBandung <= 60) {
            detectedRegionName = "Bandung";
            regionCode = "BANDUNG";
        } else if (distJogja <= 60) {
            detectedRegionName = "Yogyakarta";
            regionCode = "YOGYAKARTA";
        } else {
            detectedRegionName = "Area Sekitarmu";
            regionCode = "GENERIC";
        }
    }

    private double getDistanceKm(double lat1, double lng1, double lat2, double lng2) {
        float[] res = new float[1];
        Location.distanceBetween(lat1, lng1, lat2, lng2, res);
        return res[0] / 1000.0;
    }

    private CinemaSeed[] selectSeedPool() {
        double distSemarang = getDistanceKm(lat, lng, -6.9845, 110.3470);
        double distJakarta = getDistanceKm(lat, lng, -6.2000, 106.8166);
        double distSurabaya = getDistanceKm(lat, lng, -7.2575, 112.7521);
        double distBandung = getDistanceKm(lat, lng, -6.9175, 107.6191);
        double distJogja = getDistanceKm(lat, lng, -7.7956, 110.3695);

        if (distSemarang <= 60 || usingDefaultLocation) {
            regionCode = "SEMARANG";
            return SEEDS_SEMARANG;
        } else if (distJakarta <= 60) {
            regionCode = "JAKARTA";
            return SEEDS_JAKARTA;
        } else if (distSurabaya <= 60) {
            regionCode = "SURABAYA";
            return SEEDS_SURABAYA;
        } else if (distBandung <= 60) {
            regionCode = "BANDUNG";
            return SEEDS_BANDUNG;
        } else if (distJogja <= 60) {
            regionCode = "YOGYAKARTA";
            return SEEDS_YOGYAKARTA;
        } else {
            // Generasi dinamis untuk lokasi lain di seluruh Indonesia / Dunia
            regionCode = "GENERIC";
            return createDynamicSeeds(detectedRegionName, lat, lng);
        }
    }

    private CinemaSeed[] createDynamicSeeds(String cityName, double centerLat, double centerLng) {
        String baseName = cityName.replaceAll("^(Kota|Kabupaten)\\s+", "");
        return new CinemaSeed[]{
                new CinemaSeed("Cinema XXI " + baseName + " Grand Plaza",
                        "Jl. Utama No. 1, Pusat Kota " + baseName, centerLat + 0.012, centerLng + 0.015, 4.7),
                new CinemaSeed("CGV " + baseName + " City Center",
                        "Mall Central Lt. 3, " + baseName, centerLat - 0.015, centerLng + 0.010, 4.6),
                new CinemaSeed("Cinépolis " + baseName + " Square",
                        "Plaza Square Lt. 2, " + baseName, centerLat + 0.008, centerLng - 0.018, 4.5),
                new CinemaSeed("XXI Transmart " + baseName,
                        "Transmart Center, " + baseName, centerLat - 0.022, centerLng - 0.012, 4.5),
                new CinemaSeed("Cinema XXI " + baseName + " Park",
                        "Park Mall, " + baseName, centerLat + 0.025, centerLng - 0.005, 4.6)
        };
    }

    private void loadNearbyCinemas() {
        CinemaSeed[] seeds = selectSeedPool();
        cinemaMapView.setRegion(regionCode);

        List<Cinema> cinemas = new ArrayList<>();
        for (CinemaSeed seed : seeds) {
            Cinema cinema = new Cinema();
            cinema.name = seed.name;
            cinema.address = seed.address;
            cinema.lat = seed.lat;
            cinema.lng = seed.lng;
            cinema.rating = seed.rating;

            float[] distance = new float[1];
            Location.distanceBetween(lat, lng, cinema.lat, cinema.lng, distance);
            cinema.distanceMeters = distance[0];
            cinemas.add(cinema);
        }

        Collections.sort(cinemas, (a, b) -> Double.compare(a.distanceMeters, b.distanceMeters));
        List<Cinema> shown = new ArrayList<>(cinemas.subList(0, Math.min(12, cinemas.size())));

        tvCinemaEmpty.setVisibility(View.GONE);
        if (shown.isEmpty()) {
            tvCinemaEmpty.setVisibility(View.VISIBLE);
            tvCinemaHint.setText("Belum ada bioskop yang bisa ditampilkan.");
            cinemaMapView.setMarkers(Collections.emptyList());
            return;
        }

        tvCinemaHint.setText(usingDefaultLocation
                ? "Disesuaikan dengan wilayah Semarang (seperti pada pratinjau). Aktifkan GPS untuk posisi presisi."
                : "Diurutkan dari yang terdekat dengan posisimu saat ini. Ketuk bioskop untuk rute.");

        renderCinemaList(shown);
        renderMap(shown);
    }

    private void renderCinemaList(List<Cinema> cinemas) {
        llCinemaList.removeAllViews();
        for (int i = 0; i < cinemas.size(); i++) {
            llCinemaList.addView(cinemaCard(cinemas.get(i), i + 1));
        }
    }

    private void renderMap(List<Cinema> cinemas) {
        // Hitung posisi relatif titik-titik bioskop pada canvas peta (0..1)
        double centerLat = 0;
        double centerLng = 0;
        for (Cinema c : cinemas) {
            centerLat += c.lat;
            centerLng += c.lng;
        }
        centerLat /= cinemas.size();
        centerLng /= cinemas.size();

        double cos = Math.cos(Math.toRadians(centerLat));
        double maxX = 0;
        double maxY = 0;
        for (Cinema c : cinemas) {
            maxX = Math.max(maxX, Math.abs((c.lng - centerLng) * 111320 * cos));
            maxY = Math.max(maxY, Math.abs((c.lat - centerLat) * 110540));
        }
        double spanX = Math.max(maxX * 1.3, 300);
        double spanY = Math.max(maxY * 1.3, 300);

        List<CinemaMapView.Marker> markers = new ArrayList<>();
        for (int i = 0; i < cinemas.size(); i++) {
            Cinema c = cinemas.get(i);
            double xMeters = (c.lng - centerLng) * 111320 * cos;
            double yMeters = (c.lat - centerLat) * 110540;
            float nx = (float) (0.5 + xMeters / (2 * spanX));
            float ny = (float) (0.5 - yMeters / (2 * spanY));
            nx = Math.max(0.08f, Math.min(0.92f, nx));
            ny = Math.max(0.08f, Math.min(0.92f, ny));
            markers.add(new CinemaMapView.Marker(nx, ny, String.valueOf(i + 1), c));
        }
        cinemaMapView.setContentDescription("Peta ilustrasi gaya Google Maps berisi " + markers.size()
                + " titik bioskop terdekat.");
        cinemaMapView.setMarkers(markers);
    }

    private View cinemaCard(Cinema cinema, int number) {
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
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(10);
        card.setLayoutParams(cardLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(10), dp(10), dp(10));

        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setPadding(dp(18), dp(18), dp(18), dp(18));
        icon.setBackgroundResource(R.drawable.ui_icon_bg);
        icon.setImageResource(R.drawable.ui_ticket);
        icon.setColorFilter(ContextCompat.getColor(this, R.color.accent_orange));
        row.addView(icon, new LinearLayout.LayoutParams(dp(68), dp(68)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(4), 0);
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView name = new TextView(this);
        name.setText((number > 0 ? number + ". " : "") + cinema.name);
        name.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        name.setTextSize(14);
        name.setTypeface(null, Typeface.BOLD);
        name.setMaxLines(2);
        texts.addView(name);

        if (!cinema.address.isEmpty()) {
            TextView address = new TextView(this);
            address.setText(cinema.address);
            address.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            address.setTextSize(11);
            address.setMaxLines(2);
            address.setPadding(0, dp(3), 0, 0);
            texts.addView(address);
        }

        TextView meta = new TextView(this);
        StringBuilder metaText = new StringBuilder();
        if (cinema.rating > 0) {
            metaText.append(String.format(Locale.getDefault(), "★ %.1f", cinema.rating));
        }
        if (cinema.distanceMeters >= 0) {
            if (metaText.length() > 0) metaText.append("  •  ");
            metaText.append(formatDistance(cinema.distanceMeters));
        }
        if (metaText.length() > 0) {
            meta.setText(metaText.toString());
            meta.setTextColor(ContextCompat.getColor(this, R.color.accent_orange));
            meta.setTextSize(11);
            meta.setTypeface(null, Typeface.BOLD);
            meta.setPadding(0, dp(5), 0, 0);
            texts.addView(meta);
        }

        TextView action = new TextView(this);
        action.setText("Rute");
        action.setTextColor(ContextCompat.getColor(this, R.color.accent_orange));
        action.setTextSize(11);
        action.setTypeface(null, Typeface.BOLD);
        row.addView(action);

        card.addView(row);
        card.setOnClickListener(v -> openCinema(cinema));
        return card;
    }

    private String formatDistance(double meters) {
        if (meters < 1000) {
            return String.format(Locale.getDefault(), "%.0f m", meters);
        }
        return String.format(Locale.getDefault(), "%.1f km", meters / 1000.0);
    }

    private void openCinema(Cinema cinema) {
        String url = "https://www.google.com/maps/dir/?api=1&destination="
                + Uri.encode(cinema.lat + "," + cinema.lng);
        openUrl(url);
    }

    private void openMapsApp() {
        String geo = "geo:" + lat + "," + lng + "?q=" + Uri.encode("bioskop terdekat");
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(geo)));
        } catch (android.content.ActivityNotFoundException e) {
            openMapsWeb();
        }
    }

    private void openMapsWeb() {
        String url = "https://www.google.com/maps/search/?api=1&query="
                + Uri.encode("bioskop terdekat " + lat + "," + lng);
        openUrl(url);
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "Aplikasi peta/browser tidak tersedia", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION) {
            if (hasLocationPermission()) {
                readLocationAndLoad();
            } else {
                tvStatus.setText("Izin lokasi tidak aktif. Menampilkan peta & bioskop area Semarang (sesuai gambar contoh).");
                usingDefaultLocation = true;
                detectedRegionName = "Semarang & Sekitarnya";
                regionCode = "SEMARANG";
                loadNearbyCinemas();
            }
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}
