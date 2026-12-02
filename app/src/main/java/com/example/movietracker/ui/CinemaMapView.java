package com.example.movietracker.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Peta gaya Google Maps (light theme vector vector style) tanpa API key.
 * Menggambar elemen vektor berupa jalan tol, jalan raya, sungai, kawasan bangunan,
 * ikon tempat penting (RSUD, UIN Walisongo, Indofood, Kafe, dll), serta pin bioskop bertitik.
 */
public class CinemaMapView extends View {

    public static class Marker {
        public final float x; // 0..1
        public final float y; // 0..1
        public final String label;
        public final Object tag;

        public Marker(float x, float y, String label, Object tag) {
            this.x = x;
            this.y = y;
            this.label = label;
            this.tag = tag;
        }
    }

    public interface OnMarkerClickListener {
        void onMarkerClick(Object tag);
    }

    private final List<Marker> markers = new ArrayList<>();
    @Nullable
    private OnMarkerClickListener markerClickListener;

    private String regionCode = "SEMARANG";

    // Paints
    private Paint bgPaint;
    private Paint blockFillPaint;
    private Paint blockBorderPaint;
    private Paint parkPaint;
    private Paint riverPaint;
    private Paint riverEdgePaint;

    private Paint tollRoadBasePaint;
    private Paint tollRoadCorePaint;
    private Paint tollRoadDashPaint;

    private Paint mainRoadBasePaint;
    private Paint mainRoadCorePaint;
    private Paint yellowRoadBasePaint;
    private Paint yellowRoadCorePaint;
    private Paint localRoadPaint;

    private Paint poiBgPaint;
    private Paint poiIconPaint;
    private Paint textHaloPaint;
    private Paint textPaint;

    private Paint pinBodyPaint;
    private Paint pinInnerPaint;
    private Paint pinShadowPaint;
    private Paint pinPulsePaint;
    private Paint pinTextPaint;

    private float density;

    public CinemaMapView(Context context) {
        super(context);
        init();
    }

    public CinemaMapView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public CinemaMapView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        density = getResources().getDisplayMetrics().density;
        setClickable(true);
        setLayerType(LAYER_TYPE_SOFTWARE, null);

        // Latar & blok (Google Maps light theme style)
        bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setColor(0xFFF4F3ED);

        blockFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        blockFillPaint.setColor(0xFFECEAE2);

        blockBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        blockBorderPaint.setColor(0xFFDDD9CF);
        blockBorderPaint.setStyle(Paint.Style.STROKE);
        blockBorderPaint.setStrokeWidth(dp(1));

        parkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        parkPaint.setColor(0xFFCCE5B7);

        riverEdgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        riverEdgePaint.setColor(0xFF5BB3F4);
        riverEdgePaint.setStyle(Paint.Style.STROKE);
        riverEdgePaint.setStrokeCap(Paint.Cap.ROUND);

        riverPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        riverPaint.setColor(0xFF7CC5F8);
        riverPaint.setStyle(Paint.Style.STROKE);
        riverPaint.setStrokeCap(Paint.Cap.ROUND);

        // Jalan Tol (Jalan Tol Semarang-Batang)
        tollRoadBasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        tollRoadBasePaint.setColor(0xFF4C6E94);
        tollRoadBasePaint.setStyle(Paint.Style.STROKE);
        tollRoadBasePaint.setStrokeCap(Paint.Cap.ROUND);

        tollRoadCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        tollRoadCorePaint.setColor(0xFF6387B0);
        tollRoadCorePaint.setStyle(Paint.Style.STROKE);
        tollRoadCorePaint.setStrokeCap(Paint.Cap.ROUND);

        tollRoadDashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        tollRoadDashPaint.setColor(Color.WHITE);
        tollRoadDashPaint.setStyle(Paint.Style.STROKE);
        tollRoadDashPaint.setStrokeCap(Paint.Cap.ROUND);
        tollRoadDashPaint.setPathEffect(new DashPathEffect(new float[]{dp(6), dp(4)}, 0));

        // Jalan Utama Putih & Kuning
        mainRoadBasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mainRoadBasePaint.setColor(0xFFD4D1C7);
        mainRoadBasePaint.setStyle(Paint.Style.STROKE);
        mainRoadBasePaint.setStrokeCap(Paint.Cap.ROUND);

        mainRoadCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mainRoadCorePaint.setColor(Color.WHITE);
        mainRoadCorePaint.setStyle(Paint.Style.STROKE);
        mainRoadCorePaint.setStrokeCap(Paint.Cap.ROUND);

        yellowRoadBasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        yellowRoadBasePaint.setColor(0xFFE5CE8E);
        yellowRoadBasePaint.setStyle(Paint.Style.STROKE);
        yellowRoadBasePaint.setStrokeCap(Paint.Cap.ROUND);

        yellowRoadCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        yellowRoadCorePaint.setColor(0xFFFDE6B0);
        yellowRoadCorePaint.setStyle(Paint.Style.STROKE);
        yellowRoadCorePaint.setStrokeCap(Paint.Cap.ROUND);

        localRoadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        localRoadPaint.setColor(0xFFE0DDD4);
        localRoadPaint.setStyle(Paint.Style.STROKE);
        localRoadPaint.setStrokeCap(Paint.Cap.ROUND);

        // POI & Teks
        poiBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        poiIconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        poiIconPaint.setColor(Color.WHITE);

        textHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textHaloPaint.setColor(0xFFF4F3ED);
        textHaloPaint.setStyle(Paint.Style.STROKE);
        textHaloPaint.setStrokeWidth(dp(2.5f));
        textHaloPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        // Pin Bioskop
        pinBodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pinBodyPaint.setColor(0xFFEA4335); // Merah Google Maps

        pinInnerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pinInnerPaint.setColor(Color.WHITE);

        pinShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pinShadowPaint.setColor(0x40000000);

        pinPulsePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pinPulsePaint.setColor(0x40EA4335);

        pinTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pinTextPaint.setColor(0xFF202124);
        pinTextPaint.setTextAlign(Paint.Align.CENTER);
        pinTextPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        pinTextPaint.setTextSize(sp(10));
    }

    public void setRegion(String code) {
        if (code != null) {
            this.regionCode = code.toUpperCase();
        }
        invalidate();
    }

    public void setMarkers(List<Marker> items) {
        markers.clear();
        if (items != null) markers.addAll(items);
        invalidate();
    }

    public void setOnMarkerClickListener(@Nullable OnMarkerClickListener listener) {
        markerClickListener = listener;
    }

    @Override
    protected void onDraw(@androidx.annotation.NonNull Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        // 1. Latar Belakang Peta (Google Maps Off-White)
        canvas.drawRect(0, 0, w, h, bgPaint);

        // 2. Blok Bangunan & Pemukiman
        drawBuildingBlocks(canvas, w, h);

        // 3. Taman & Ruang Terbuka Hijau
        drawParks(canvas, w, h);

        // 4. Sungai / Waterbody (misal Kali Gondorio)
        drawRiver(canvas, w, h);

        // 5. Jaringan Jalan (Lokal, Utama, & Jalan Tol)
        drawRoadNetwork(canvas, w, h);

        // 6. Tempat Penting / POI & Label Jalan
        drawLandmarksAndLabels(canvas, w, h);

        // 7. Marker Pin Bioskop
        drawCinemaMarkers(canvas, w, h);
    }

    private void drawBuildingBlocks(Canvas canvas, float w, float h) {
        // Grid blok seperti gambar Google Maps
        float[][][] blocks = {
                // Top section
                {{0.01f, 0.02f, 0.16f, 0.14f}, {0.18f, 0.02f, 0.14f, 0.13f}, {0.33f, 0.01f, 0.12f, 0.15f}, {0.47f, 0.02f, 0.16f, 0.12f}, {0.65f, 0.01f, 0.18f, 0.11f}, {0.85f, 0.02f, 0.13f, 0.14f}},
                // Upper middle
                {{0.03f, 0.18f, 0.15f, 0.15f}, {0.20f, 0.17f, 0.16f, 0.14f}, {0.38f, 0.16f, 0.14f, 0.16f}, {0.54f, 0.16f, 0.15f, 0.13f}, {0.71f, 0.14f, 0.16f, 0.15f}, {0.88f, 0.18f, 0.10f, 0.14f}},
                // Center section (around Walisongo & Tol)
                {{0.02f, 0.36f, 0.17f, 0.14f}, {0.21f, 0.33f, 0.15f, 0.15f}, {0.38f, 0.34f, 0.18f, 0.14f}, {0.58f, 0.31f, 0.16f, 0.16f}, {0.76f, 0.33f, 0.15f, 0.13f}, {0.92f, 0.34f, 0.07f, 0.15f}},
                // Lower middle
                {{0.01f, 0.53f, 0.12f, 0.14f}, {0.15f, 0.52f, 0.16f, 0.13f}, {0.33f, 0.51f, 0.17f, 0.15f}, {0.52f, 0.50f, 0.15f, 0.14f}, {0.69f, 0.49f, 0.16f, 0.16f}, {0.87f, 0.50f, 0.11f, 0.13f}},
                // Bottom section (around Ngaliyan & Permata Medika)
                {{0.03f, 0.70f, 0.14f, 0.15f}, {0.19f, 0.68f, 0.15f, 0.16f}, {0.36f, 0.68f, 0.14f, 0.14f}, {0.52f, 0.67f, 0.17f, 0.16f}, {0.71f, 0.68f, 0.14f, 0.15f}, {0.87f, 0.66f, 0.11f, 0.17f}},
                // Sub-bottom
                {{0.02f, 0.87f, 0.16f, 0.11f}, {0.20f, 0.86f, 0.15f, 0.12f}, {0.37f, 0.84f, 0.16f, 0.13f}, {0.55f, 0.85f, 0.14f, 0.12f}, {0.71f, 0.85f, 0.16f, 0.11f}, {0.89f, 0.85f, 0.09f, 0.12f}}
        };

        for (float[][] row : blocks) {
            for (float[] b : row) {
                RectF rect = new RectF(b[0] * w, b[1] * h, (b[0] + b[2]) * w, (b[1] + b[3]) * h);
                canvas.drawRoundRect(rect, dp(4), dp(4), blockFillPaint);
                canvas.drawRoundRect(rect, dp(4), dp(4), blockBorderPaint);
            }
        }
    }

    private void drawParks(Canvas canvas, float w, float h) {
        canvas.drawCircle(w * 0.12f, h * 0.48f, dp(18), parkPaint);
        canvas.drawRoundRect(new RectF(w * 0.72f, h * 0.26f, w * 0.84f, h * 0.32f), dp(6), dp(6), parkPaint);
        canvas.drawRoundRect(new RectF(w * 0.32f, h * 0.88f, w * 0.44f, h * 0.94f), dp(6), dp(6), parkPaint);
    }

    private void drawRiver(Canvas canvas, float w, float h) {
        // Kali Gondorio / Sungai meander di sebelah kiri
        Path river = new Path();
        river.moveTo(-dp(10), h * 0.32f);
        river.cubicTo(w * 0.12f, h * 0.40f, w * 0.08f, h * 0.60f, w * 0.09f, h * 0.72f);
        river.cubicTo(w * 0.10f, h * 0.82f, w * 0.04f, h * 0.90f, -dp(10), h * 0.96f);

        riverEdgePaint.setStrokeWidth(dp(7));
        canvas.drawPath(river, riverEdgePaint);

        riverPaint.setStrokeWidth(dp(4.5f));
        canvas.drawPath(river, riverPaint);

        // Cabang sungai kecil di tengah
        Path stream = new Path();
        stream.moveTo(w * 0.46f, h * 0.30f);
        stream.cubicTo(w * 0.44f, h * 0.45f, w * 0.47f, h * 0.60f, w * 0.41f, h * 0.85f);
        riverPaint.setStrokeWidth(dp(2.5f));
        canvas.drawPath(stream, riverPaint);
    }

    private void drawRoadNetwork(Canvas canvas, float w, float h) {
        // 1. Jalan Lokal (Garis abu-abu halus tipis)
        localRoadPaint.setStrokeWidth(dp(1.8f));

        // Horizontal local grid
        canvas.drawLine(0, h * 0.10f, w, h * 0.10f, localRoadPaint);
        canvas.drawLine(0, h * 0.24f, w, h * 0.24f, localRoadPaint);
        canvas.drawLine(0, h * 0.43f, w, h * 0.43f, localRoadPaint);
        canvas.drawLine(0, h * 0.64f, w, h * 0.64f, localRoadPaint);
        canvas.drawLine(0, h * 0.80f, w, h * 0.80f, localRoadPaint);

        // Vertical local grid
        canvas.drawLine(w * 0.12f, 0, w * 0.12f, h, localRoadPaint);
        canvas.drawLine(w * 0.30f, 0, w * 0.30f, h, localRoadPaint);
        canvas.drawLine(w * 0.48f, 0, w * 0.48f, h, localRoadPaint);
        canvas.drawLine(w * 0.67f, 0, w * 0.67f, h, localRoadPaint);
        canvas.drawLine(w * 0.82f, 0, w * 0.82f, h, localRoadPaint);

        // 2. Jalan Utama Putih & Kuning (Jl. Raya Ngaliyan, Prof. Dr. Hamka, Tambak Aji)
        // Jl. Prof Dr. Hamka (Diagonal kanan atas ke tengah)
        drawRoadLine(canvas, w * 0.60f, h * 0.52f, w * 0.98f, h * 0.18f, yellowRoadBasePaint, yellowRoadCorePaint, dp(7), dp(5));

        // Jl. Raya Ngaliyan (Serong tengah ke bawah)
        drawRoadLine(canvas, w * 0.10f, h * 0.76f, w * 0.60f, h * 0.52f, yellowRoadBasePaint, yellowRoadCorePaint, dp(7), dp(5));

        // Jl. Tambak Aji I (Kiri atas vertikal)
        drawRoadLine(canvas, w * 0.21f, 0, w * 0.20f, h * 0.54f, mainRoadBasePaint, mainRoadCorePaint, dp(6), dp(4));

        // Jl. Tapak Raya (Tengah atas vertikal)
        drawRoadLine(canvas, w * 0.48f, 0, w * 0.47f, h * 0.38f, mainRoadBasePaint, mainRoadCorePaint, dp(6), dp(4));

        // Jl. Beringin Raya & Bukit Barisan (Bawah kiri)
        drawRoadLine(canvas, 0, h * 0.77f, w * 0.45f, h * 0.77f, mainRoadBasePaint, mainRoadCorePaint, dp(5), dp(3.5f));
        drawRoadLine(canvas, w * 0.18f, h * 0.77f, w * 0.34f, h * 0.98f, mainRoadBasePaint, mainRoadCorePaint, dp(5), dp(3.5f));

        // 3. Jalan Tol Semarang-Batang (Lengkung Biru Utama)
        Path tollPath = new Path();
        tollPath.moveTo(-dp(10), h * 0.22f);
        tollPath.cubicTo(w * 0.25f, h * 0.10f, w * 0.60f, h * 0.38f, w + dp(10), h * 0.26f);

        Path tollPathLower = new Path();
        tollPathLower.moveTo(-dp(10), h * 0.65f);
        tollPathLower.cubicTo(w * 0.35f, h * 0.72f, w * 0.70f, h * 0.61f, w + dp(10), h * 0.85f);

        // Gambarkan Tol Atas (Jl. Tol Semarang-Batang / pantura)
        tollRoadBasePaint.setStrokeWidth(dp(11));
        canvas.drawPath(tollPath, tollRoadBasePaint);

        tollRoadCorePaint.setStrokeWidth(dp(7.5f));
        canvas.drawPath(tollPath, tollRoadCorePaint);

        tollRoadDashPaint.setStrokeWidth(dp(1.2f));
        canvas.drawPath(tollPath, tollRoadDashPaint);

        // Gambarkan Tol Bawah
        tollRoadBasePaint.setStrokeWidth(dp(10));
        canvas.drawPath(tollPathLower, tollRoadBasePaint);

        tollRoadCorePaint.setStrokeWidth(dp(6.5f));
        canvas.drawPath(tollPathLower, tollRoadCorePaint);

        tollRoadDashPaint.setStrokeWidth(dp(1.2f));
        canvas.drawPath(tollPathLower, tollRoadDashPaint);
    }

    private void drawRoadLine(Canvas canvas, float x1, float y1, float x2, float y2,
                              Paint basePaint, Paint corePaint, float baseWidth, float coreWidth) {
        basePaint.setStrokeWidth(baseWidth);
        canvas.drawLine(x1, y1, x2, y2, basePaint);

        corePaint.setStrokeWidth(coreWidth);
        canvas.drawLine(x1, y1, x2, y2, corePaint);
    }

    private void drawLandmarksAndLabels(Canvas canvas, float w, float h) {
        // Label Sungai
        drawMapLabel(canvas, "Kali Gondorio", w * 0.05f, h * 0.69f, 0xFF49A0E3, 8.5f, Paint.Align.LEFT);

        // Label Jalan Utama
        drawMapLabel(canvas, "Jl. Tol Semarang - Batang", w * 0.46f, h * 0.69f, 0xFF4A688B, 8.5f, Paint.Align.CENTER);
        drawMapLabel(canvas, "Jl. Prof. Dr. Hamka", w * 0.82f, h * 0.38f, 0xFF555555, 8.5f, Paint.Align.CENTER);
        drawMapLabel(canvas, "Jl. Raya Ngaliyan", w * 0.51f, h * 0.75f, 0xFF555555, 8.5f, Paint.Align.CENTER);
        drawMapLabel(canvas, "Jl. Tambak Aji I", w * 0.20f, h * 0.44f, 0xFF666666, 8.0f, Paint.Align.CENTER);
        drawMapLabel(canvas, "Jl. Tapak Raya", w * 0.47f, h * 0.09f, 0xFF666666, 8.0f, Paint.Align.CENTER);
        drawMapLabel(canvas, "Jl. Beringin Raya", w * 0.31f, h * 0.76f, 0xFF666666, 7.8f, Paint.Align.CENTER);
        drawMapLabel(canvas, "Jl. Bukit Barisan", w * 0.26f, h * 0.93f, 0xFF666666, 7.8f, Paint.Align.CENTER);
        drawMapLabel(canvas, "Jl. Wismasari Sel.", w * 0.55f, h * 0.94f, 0xFF666666, 7.8f, Paint.Align.CENTER);

        // POI - Tempat penting seperti pada screenshot gambar user
        if ("SEMARANG".equals(regionCode)) {
            // 1. Indofood CBP Sukses Makmur (Ikon Biru)
            drawPoiItem(canvas, w * 0.41f, h * 0.20f, "PT. Indofood CBP\nSukses Makmur...", 0xFF1A73E8, POIType.BUSINESS);

            // 2. RSUD dr Adhyatma MPH / Tugurejo (Ikon Merah H)
            drawPoiItem(canvas, w * 0.68f, h * 0.17f, "RSUD dr Adhyatma\nMPH (RSUD Tugurejo...)", 0xFFD93025, POIType.HOSPITAL);

            // 3. State Islamic University of Walisongo (Ikon Abjad Tepi Kanan)
            drawPoiItem(canvas, w * 0.84f, h * 0.28f, "State Islamic\nUniversity of\nWalisongo", 0xFF5F6368, POIType.UNIVERSITY);

            // 4. UIN Walisongo Semarang (Tengah)
            drawPoiItem(canvas, w * 0.53f, h * 0.53f, "Universitas Islam Negeri\nWalisongo Semarang", 0xFF5F6368, POIType.UNIVERSITY);

            // 5. Transportation Department Semarang
            drawPoiItem(canvas, w * 0.42f, h * 0.43f, "Transportation\nDepartment Semarang", 0xFF5F6368, POIType.SERVICE);

            // 6. Mie Ayam AAA Ngaliyan (Ikon Oranye Makanan)
            drawPoiItem(canvas, w * 0.19f, h * 0.68f, "Mie Ayam\nAAA Ngaliyan", 0xFFE65100, POIType.FOOD);

            // 7. RS Permata Medika (Ikon Merah H Bawah)
            drawPoiItem(canvas, w * 0.33f, h * 0.87f, "Rumah Sakit RS\nPermata Medika", 0xFFD93025, POIType.HOSPITAL);

            // 8. Kafe & Kuliner (Saroengan Cafe, Kairos coffee, Bebek)
            drawPoiItem(canvas, w * 0.64f, h * 0.88f, "Saroengan Cafe", 0xFFE65100, POIType.CAFE);
            drawPoiItem(canvas, w * 0.74f, h * 0.95f, "Kairos coffee", 0xFFE65100, POIType.CAFE);
            drawPoiItem(canvas, w * 0.90f, h * 0.74f, "Bebek & Kampung\n\"MAS...\"", 0xFFE65100, POIType.FOOD);

            // 9. Permata Puri (Kiri Bawah)
            drawPoiItem(canvas, w * 0.08f, h * 0.92f, "Permata puri", 0xFF5F6368, POIType.SERVICE);
        } else {
            // Landmark alternatif untuk wilayah lain (Jakarta/Surabaya/Bandung/DLL)
            drawPoiItem(canvas, w * 0.45f, h * 0.25f, "Pusat Kota & Stasiun Utama", 0xFF1A73E8, POIType.SERVICE);
            drawPoiItem(canvas, w * 0.70f, h * 0.30f, "Rumah Sakit Umum Daerah", 0xFFD93025, POIType.HOSPITAL);
            drawPoiItem(canvas, w * 0.52f, h * 0.55f, "Universitas & Kampus Utama", 0xFF5F6368, POIType.UNIVERSITY);
            drawPoiItem(canvas, w * 0.25f, h * 0.72f, "Pusat Kuliner & Restoran", 0xFFE65100, POIType.FOOD);
        }
    }

    private enum POIType {
        HOSPITAL, UNIVERSITY, FOOD, CAFE, BUSINESS, SERVICE
    }

    private void drawPoiItem(Canvas canvas, float cx, float cy, String label, int color, POIType type) {
        float radius = dp(8f);

        // 1. Lingkaran Latar POI
        poiBgPaint.setColor(color);
        canvas.drawCircle(cx, cy, radius, poiBgPaint);

        // 2. Simbol Ikon Di Dalam Lingkaran
        if (type == POIType.HOSPITAL) {
            // Huruf H Putih
            textPaint.setColor(Color.WHITE);
            textPaint.setTextSize(sp(8.5f));
            textPaint.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float baseline = cy - (fm.ascent + fm.descent) / 2f;
            canvas.drawText("H", cx, baseline, textPaint);
        } else if (type == POIType.UNIVERSITY) {
            // Toga / Cap Graduation
            Path cap = new Path();
            cap.moveTo(cx - dp(4), cy - dp(1));
            cap.lineTo(cx, cy - dp(3.5f));
            cap.lineTo(cx + dp(4), cy - dp(1));
            cap.lineTo(cx, cy + dp(1.5f));
            cap.close();
            canvas.drawPath(cap, poiIconPaint);
        } else if (type == POIType.FOOD || type == POIType.CAFE) {
            // Sendok Garpu / Cangkir
            canvas.drawCircle(cx, cy, dp(3f), poiIconPaint);
        } else {
            // Kotak Layanan / Business
            canvas.drawRect(cx - dp(3), cy - dp(3), cx + dp(3), cy + dp(3), poiIconPaint);
        }

        // 3. Teks Nama POI di Samping / Bawah
        textHaloPaint.setTextSize(sp(8.0f));
        textPaint.setColor(color);
        textPaint.setTextSize(sp(8.0f));
        textPaint.setTextAlign(Paint.Align.LEFT);

        String[] lines = label.split("\n");
        float tx = cx + radius + dp(4);
        float ty = cy - (lines.length - 1) * dp(4.5f);

        for (String line : lines) {
            canvas.drawText(line, tx, ty, textHaloPaint);
            canvas.drawText(line, tx, ty, textPaint);
            ty += dp(10);
        }
    }

    private void drawMapLabel(Canvas canvas, String text, float cx, float cy, int color, float sizeSp, Paint.Align align) {
        textHaloPaint.setTextSize(sp(sizeSp));
        textPaint.setColor(color);
        textPaint.setTextSize(sp(sizeSp));
        textPaint.setTextAlign(align);

        canvas.drawText(text, cx, cy, textHaloPaint);
        canvas.drawText(text, cx, cy, textPaint);
    }

    private void drawCinemaMarkers(Canvas canvas, float w, float h) {
        float pad = dp(24);
        for (int i = 0; i < markers.size(); i++) {
            Marker m = markers.get(i);
            float mx = pad + m.x * (w - 2 * pad);
            float my = pad + m.y * (h - 2 * pad);
            drawGoogleMapsPin(canvas, mx, my, m.label, i == 0);
        }
    }

    private void drawGoogleMapsPin(Canvas canvas, float cx, float cy, String label, boolean isFirst) {
        float radius = dp(11f);

        if (isFirst) {
            // Pulse ring untuk bioskop terdekat #1
            canvas.drawCircle(cx, cy - dp(7), dp(19), pinPulsePaint);
        }

        // Bayangan Oval di Tanah
        RectF shadowRect = new RectF(cx - dp(10), cy + dp(3), cx + dp(10), cy + dp(7));
        canvas.drawOval(shadowRect, pinShadowPaint);

        // Pin Teardrop Google Maps
        Path pinPath = new Path();
        pinPath.moveTo(cx, cy + dp(7)); // Ujung lancip bawah
        pinPath.cubicTo(cx - dp(12), cy - dp(2), cx - dp(12), cy - dp(17), cx, cy - dp(17));
        pinPath.cubicTo(cx + dp(12), cy - dp(17), cx + dp(12), cy - dp(2), cx, cy + dp(7));
        pinPath.close();

        // Badan Pin Merah
        pinBodyPaint.setColor(isFirst ? 0xFFEA4335 : 0xFFF97316);
        canvas.drawPath(pinPath, pinBodyPaint);

        // Lingkaran Putih Di Dalam Pin
        canvas.drawCircle(cx, cy - dp(8.5f), radius * 0.65f, pinInnerPaint);

        // Nomor Bioskop di Tengah Lingkaran Putih
        Paint.FontMetrics fm = pinTextPaint.getFontMetrics();
        float baseline = (cy - dp(8.5f)) - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(label, cx, baseline, pinTextPaint);
    }

    @Nullable
    private Marker findMarker(float touchX, float touchY) {
        float pad = dp(24);
        float hitRadius = dp(26);
        float w = getWidth();
        float h = getHeight();
        for (Marker m : markers) {
            float mx = pad + m.x * (w - 2 * pad);
            float my = pad + m.y * (h - 2 * pad);
            float dx = touchX - mx;
            float dy = touchY - (my - dp(6));
            if (dx * dx + dy * dy <= hitRadius * hitRadius) return m;
        }
        return null;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP) {
            Marker marker = findMarker(event.getX(), event.getY());
            if (marker != null) {
                performClick();
                if (markerClickListener != null) {
                    markerClickListener.onMarkerClick(marker.tag);
                }
                return true;
            }
        }
        return event.getAction() == MotionEvent.ACTION_DOWN || super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private float dp(float value) {
        return value * density;
    }

    private float sp(float value) {
        return value * getResources().getDisplayMetrics().scaledDensity;
    }
}
