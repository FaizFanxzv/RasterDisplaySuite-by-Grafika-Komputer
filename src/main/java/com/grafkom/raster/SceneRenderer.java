package com.grafkom.raster;

import com.grafkom.raster.PixmapBuffer.BlendMode;
import com.grafkom.raster.RasterAlgorithms.Connectivity;

/**
 * Menyusun isi kanvas raster 200 x 150 untuk keenam indikator. Kelas ini tidak bergantung pada
 * OpenGL, sehingga dipakai bersama oleh jendela interaktif (RasterDisplayApp) dan oleh
 * ekspor screenshot / self-test / benchmark tanpa jendela grafis.
 */
public class SceneRenderer {
    public static final int RASTER_W = 200, RASTER_H = 150;

    public static final int BG = PixmapBuffer.packARGB(255, 22, 28, 38);
    public static final int WHITE = PixmapBuffer.packARGB(255, 240, 245, 255);
    public static final int CYAN = PixmapBuffer.packARGB(255, 45, 210, 235);
    public static final int CORAL = PixmapBuffer.packARGB(255, 240, 85, 75);
    public static final int EMERALD = PixmapBuffer.packARGB(255, 50, 200, 120);
    public static final int GRAY = PixmapBuffer.packARGB(255, 90, 100, 120);

    public static final String[] SCENE_NAMES = {"", "1:Bresenham/AA", "2:RegionFill", "3:PolygonFill",
            "4:PixmapOps", "5:FullSuite", "6:AA-Compare"};
    public static final String[] MANIP_NAMES = {"Normal", "Invert", "Grayscale", "FlipH", "Rotate180"};
    public static final String[] AA_NAMES = {"OFF(Bresenham)", "ON(Wu)", "ON(SSAA2x2)"};

    // Poligon kustom (Tugas Minggu 14): huruf "F" konkaf, bintang 5 sisi (self-intersecting), dan panah modul
    public static final int[][] POLY_ARROW = {{120, 75}, {185, 95}, {145, 110}, {175, 138}, {110, 125}, {130, 102}};
    public static final int[][] POLY_LETTER_F = {{16, 20}, {76, 20}, {76, 36}, {34, 36}, {34, 64}, {66, 64},
            {66, 80}, {34, 80}, {34, 130}, {16, 130}};
    public static final int[][] POLY_PENTAGRAM = pentagram(150, 36, 30);

    // Status mode interaktif
    public int activeScene = 1;
    public int manipMode = 0;
    public BlendMode blendMode = BlendMode.ALPHA_BLEND;
    public int aaMode = 0;                         // 0=Bresenham, 1=Wu, 2=SSAA 2x2
    public Connectivity connectivity = Connectivity.FOUR;
    public int spriteX = 85, spriteY = 55;

    private final PixmapBuffer spritePixmap = createSprite();
    private PixmapBuffer hiRes;

    public static int[][] pentagram(int cx, int cy, int r) {
        int[][] v = new int[5][2];
        for (int k = 0; k < 5; k++) {
            double ang = Math.toRadians(-90 + 144.0 * k);
            v[k][0] = (int) Math.round(cx + r * Math.cos(ang));
            v[k][1] = (int) Math.round(cy + r * Math.sin(ang));
        }
        return v;
    }

    /** Sprite 36x36 bergradasi semi-transparan (alpha 215 di tengah menuju 110 di tepi). */
    public static PixmapBuffer createSprite() {
        PixmapBuffer sp = new PixmapBuffer(36, 36);
        for (int y = 0; y < 36; y++) {
            for (int x = 0; x < 36; x++) {
                int dx = x - 18, dy = y - 18;
                double d = Math.sqrt(dx * dx + dy * dy);
                if (d <= 16) {
                    double t = d / 16.0;
                    int alpha = (int) Math.round(215 - 105 * t);
                    int g = (int) Math.round(235 - 95 * t);
                    int b = (int) Math.round(60 - 30 * t);
                    sp.setPixel(x, y, PixmapBuffer.packARGB(alpha, 255, g, b));
                } else {
                    sp.setPixel(x, y, PixmapBuffer.packARGB(0, 0, 0, 0));
                }
            }
        }
        return sp;
    }

    public void reset() {
        activeScene = 1; manipMode = 0; blendMode = BlendMode.ALPHA_BLEND; aaMode = 0;
        connectivity = Connectivity.FOUR; spriteX = 85; spriteY = 55;
    }

    public String title() {
        return String.format("Minggu 14 Raster | Scene[%s] | [A] AA:%s | [B] Blend:%s | [M] Manip:%s | [C] Fill:%d-conn",
                SCENE_NAMES[activeScene], AA_NAMES[aaMode], blendMode.name(), MANIP_NAMES[manipMode],
                connectivity.neighbors());
    }

    // ------------------------------------------------------------------
    public void render(PixmapBuffer canvas) {
        canvas.clear(BG);
        if (activeScene == 1 || activeScene == 5) renderLines(canvas);
        if (activeScene == 2 || activeScene == 5) renderRegions(canvas);
        if (activeScene == 3 || activeScene == 5) renderPolygons(canvas);
        if (activeScene == 4 || activeScene == 5) renderPixmaps(canvas);
        if (activeScene == 6) renderAaCompare(canvas);
        applyManipulation(canvas);
    }

    public void applyManipulation(PixmapBuffer canvas) {
        // INDIKATOR 1: Manipulasi Pixmaps pada keseluruhan Frame Buffer
        if (manipMode == 1) canvas.applyInvertFilter();
        else if (manipMode == 2) canvas.applyGrayscaleFilter();
        else if (manipMode == 3) canvas.flipHorizontal();
        else if (manipMode == 4) canvas.rotate180();
    }

    // ---- INDIKATOR 3 & 6: Bintang garis -----------------------------------------
    public void drawStar(PixmapBuffer canvas, int cx, int cy, int r, int mode, int color) {
        if (mode == 2) {
            if (hiRes == null) hiRes = new PixmapBuffer(RASTER_W * 2, RASTER_H * 2);
            hiRes.clear(BG);
            for (int deg = 0; deg < 360; deg += 20) {
                double rad = Math.toRadians(deg);
                int x1 = cx * 2 + (int) (2 * r * Math.cos(rad));
                int y1 = cy * 2 + (int) (2 * r * Math.sin(rad));
                // garis setebal 2 piksel pada resolusi 2x agar setara 1 piksel setelah di-downsample
                for (int o = 0; o < 4; o++) {
                    RasterAlgorithms.drawLineBresenham(hiRes, cx * 2 + (o & 1), cy * 2 + (o >> 1),
                            x1 + (o & 1), y1 + (o >> 1), color);
                }
            }
            PixmapBuffer low = RasterAlgorithms.downsample2xSSAA(hiRes);
            canvas.copyRegionFrom(low, cx - r - 3, cy - r - 3, 2 * r + 7, 2 * r + 7, cx - r - 3, cy - r - 3);
            return;
        }
        for (int deg = 0; deg < 360; deg += 20) {
            double rad = Math.toRadians(deg);
            int x1 = cx + (int) (r * Math.cos(rad));
            int y1 = cy + (int) (r * Math.sin(rad));
            if (mode == 1) RasterAlgorithms.drawLineAntiAliasedWu(canvas, cx, cy, x1, y1, color);
            else RasterAlgorithms.drawLineBresenham(canvas, cx, cy, x1, y1, color);
        }
    }

    private void renderLines(PixmapBuffer canvas) {
        int color = (aaMode == 0) ? WHITE : CYAN;
        drawStar(canvas, 50, 75, 42, aaMode, color);
    }

    // ---- INDIKATOR 4: Region fill ------------------------------------------------
    public static void drawRect(PixmapBuffer b, int x, int y, int w, int h, int color) {
        RasterAlgorithms.drawLineBresenham(b, x, y, x + w, y, color);
        RasterAlgorithms.drawLineBresenham(b, x + w, y, x + w, y + h, color);
        RasterAlgorithms.drawLineBresenham(b, x + w, y + h, x, y + h, color);
        RasterAlgorithms.drawLineBresenham(b, x, y + h, x, y, color);
    }

    public static void fillRect(PixmapBuffer b, int x, int y, int w, int h, int color) {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) b.setPixel(x + i, y + j, color);
    }

    private void renderRegions(PixmapBuffer canvas) {
        // Region 1 diisi Boundary-Fill (berhenti pada warna batas putih)
        drawRect(canvas, 110, 20, 35, 35, WHITE);
        RasterAlgorithms.boundaryFill(canvas, 125, 35, EMERALD, WHITE, connectivity);
        // Region 2 diisi Flood-Fill (berhenti saat warna berbeda dari warna awal interior)
        drawRect(canvas, 155, 20, 35, 35, CYAN);
        RasterAlgorithms.floodFill(canvas, 170, 35, CORAL, connectivity);

        if (activeScene == 2) {
            // Uji kebocoran 8-connected: belah ketupat (batas diagonal) di dalam wadah persegi
            drawRect(canvas, 8, 12, 90, 126, WHITE);
            int[][] dia = {{53, 37}, {91, 75}, {53, 113}, {15, 75}};
            for (int i = 0; i < 4; i++) {
                int[] p = dia[i], q = dia[(i + 1) % 4];
                RasterAlgorithms.drawLineBresenham(canvas, p[0], p[1], q[0], q[1], WHITE);
            }
            RasterAlgorithms.boundaryFill(canvas, 53, 75, CORAL, WHITE, connectivity);
            // Uji flood-fill: dua blok abu-abu yang hanya bersentuhan di sudut (diagonal)
            fillRect(canvas, 112, 80, 30, 24, GRAY);
            fillRect(canvas, 142, 104, 30, 24, GRAY);
            RasterAlgorithms.floodFill(canvas, 127, 92, CYAN, connectivity);
            PixelFont.drawText(canvas, 112, 133, connectivity.neighbors() + "-CONN", WHITE);
        }
    }

    // ---- INDIKATOR 5: Polygon fill -----------------------------------------------
    private void outline(PixmapBuffer canvas, int[][] poly, int color) {
        for (int i = 0; i < poly.length; i++) {
            int[] p1 = poly[i];
            int[] p2 = poly[(i + 1) % poly.length];
            RasterAlgorithms.drawLineBresenham(canvas, p1[0], p1[1], p2[0], p2[1], color);
        }
    }

    private void renderPolygons(PixmapBuffer canvas) {
        RasterAlgorithms.fillPolygonScanLine(canvas, POLY_ARROW, CORAL);
        outline(canvas, POLY_ARROW, WHITE);
        if (activeScene == 3) {
            RasterAlgorithms.fillPolygonScanLine(canvas, POLY_LETTER_F, EMERALD);
            outline(canvas, POLY_LETTER_F, WHITE);
            RasterAlgorithms.fillPolygonScanLine(canvas, POLY_PENTAGRAM, CYAN);
            outline(canvas, POLY_PENTAGRAM, WHITE);
        }
    }

    // ---- INDIKATOR 1 & 2: Pixmap -------------------------------------------------
    public void drawBackdropScene4(PixmapBuffer canvas) {
        int[][] bgPoly = {{30, 30}, {170, 30}, {170, 120}, {30, 120}};
        RasterAlgorithms.fillPolygonScanLine(canvas, bgPoly, PixmapBuffer.packARGB(255, 45, 95, 155));
        int[] stripes = {
                PixmapBuffer.packARGB(255, 200, 50, 50), PixmapBuffer.packARGB(255, 50, 180, 80),
                PixmapBuffer.packARGB(255, 240, 240, 240), PixmapBuffer.packARGB(255, 20, 20, 20),
                PixmapBuffer.packARGB(255, 230, 190, 40)};
        for (int i = 0; i < stripes.length; i++) fillRect(canvas, 30 + 28 * i, 50, 28, 50, stripes[i]);
    }

    private void renderPixmaps(PixmapBuffer canvas) {
        if (activeScene == 4) drawBackdropScene4(canvas);
        canvas.compositeFrom(spritePixmap, spriteX, spriteY, blendMode);
    }

    // ---- INDIKATOR 6: perbandingan Bresenham vs Wu vs SSAA + pembesaran piksel -----
    private void renderAaCompare(PixmapBuffer canvas) {
        int[] cxs = {33, 100, 167};
        int cy = 42, r = 28;
        for (int i = 0; i < 3; i++) drawStar(canvas, cxs[i], cy, r, i, WHITE);
        PixelFont.drawText(canvas, 4, 76, "BRESENHAM", WHITE);
        PixelFont.drawText(canvas, 88, 76, "WU", WHITE);
        PixelFont.drawText(canvas, 150, 76, "SSAA", WHITE);
        PixmapBuffer snap = canvas.copy();
        for (int i = 0; i < 3; i++) {
            int srcX = cxs[i] + 9, srcY = cy + 1;           // area 14 x 10 di sekitar garis 20 derajat
            int px = cxs[i] - 28, py = 86, scale = 4;
            for (int y = 0; y < 10; y++) {
                for (int x = 0; x < 14; x++) {
                    int c = snap.getPixel(srcX + x, srcY + y);
                    fillRect(canvas, px + x * scale, py + y * scale, scale, scale, c);
                }
            }
            drawRect(canvas, px - 1, py - 1, 14 * scale + 1, 10 * scale + 1, CYAN);
        }
    }
}
