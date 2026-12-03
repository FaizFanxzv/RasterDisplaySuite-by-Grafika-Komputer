package com.grafkom.raster;

import java.util.*;

/**
 * Algoritma rasterisasi inti: Bresenham (Indikator 3), Boundary/Flood Fill 4 dan 8 arah
 * (Indikator 4), Scan-Line Polygon Fill (Indikator 5), Xiaolin Wu dan SSAA 2x2 (Indikator 6).
 */
public class RasterAlgorithms {

    // =========================================================================
    // INDIKATOR 3: Algoritma Garis Bresenham (Seluruh 8 Oktan - Pure Integer)
    // =========================================================================
    public static void drawLineBresenham(PixmapBuffer buf, int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = (x0 < x1) ? 1 : -1;
        int sy = (y0 < y1) ? 1 : -1;
        int err = dx - dy;
        while (true) {
            buf.setPixel(x0, y0, color);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                x0 += sx;
            }
            if (e2 < dx) {
                err += dx;
                y0 += sy;
            }
        }
    }

    /**
     * Penelusuran parameter keputusan p_k (oktan pertama: 0 <= m <= 1, x0 < x1).
     * p_0 = 2dy - dx; p_k < 0 => E (p_k+1 = p_k + 2dy); p_k >= 0 => NE (p_k+1 = p_k + 2dy - 2dx).
     * Daftar pk diisi dengan p_0 ... p_(dx-1); hasilnya berupa daftar piksel [x, y].
     */
    public static List<int[]> bresenhamDecisionTrace(int x0, int y0, int x1, int y1, List<Integer> pk) {
        int dx = x1 - x0, dy = y1 - y0;
        if (dx <= 0 || dy < 0 || dy > dx) throw new IllegalArgumentException("Hanya oktan pertama (0<=m<=1, x0<x1)");
        List<int[]> pts = new ArrayList<>();
        int p = 2 * dy - dx;
        int x = x0, y = y0;
        pts.add(new int[]{x, y});
        for (int k = 0; k < dx; k++) {
            if (pk != null) pk.add(p);
            if (p < 0) {
                x++;
                p += 2 * dy;
            } else {
                x++;
                y++;
                p += 2 * dy - 2 * dx;
            }
            pts.add(new int[]{x, y});
        }
        return pts;
    }

    // =========================================================================
    // INDIKATOR 6: Anti-Aliasing Line (Algoritma Prefiltering Xiaolin Wu)
    // =========================================================================
    public static void drawLineAntiAliasedWu(PixmapBuffer buf, float x0, float y0, float x1, float y1, int color) {
        boolean steep = Math.abs(y1 - y0) > Math.abs(x1 - x0);
        if (steep) {
            float t = x0; x0 = y0; y0 = t;
            t = x1; x1 = y1; y1 = t;
        }
        if (x0 > x1) {
            float t = x0; x0 = x1; x1 = t;
            t = y0; y0 = y1; y1 = t;
        }
        float dx = x1 - x0;
        float dy = y1 - y0;
        float gradient = (dx == 0.0f) ? 1.0f : dy / dx;
        int xStart = Math.round(x0);
        int xEnd = Math.round(x1);
        float intery = y0 + gradient * (xStart - x0);
        for (int x = xStart; x <= xEnd; x++) {
            int yInt = (int) Math.floor(intery);
            float fPart = intery - yInt;
            float rfPart = 1.0f - fPart;
            if (steep) {
                blendPixelIntensity(buf, yInt, x, color, rfPart);
                blendPixelIntensity(buf, yInt + 1, x, color, fPart);
            } else {
                blendPixelIntensity(buf, x, yInt, color, rfPart);
                blendPixelIntensity(buf, x, yInt + 1, color, fPart);
            }
            intery += gradient;
        }
    }

    private static void blendPixelIntensity(PixmapBuffer buf, int x, int y, int fgColor, float weight) {
        if (weight <= 0.0f) return;
        int bgColor = buf.getPixel(x, y);
        int fr = (fgColor >>> 16) & 0xFF, fg = (fgColor >>> 8) & 0xFF, fb = fgColor & 0xFF;
        int br = (bgColor >>> 16) & 0xFF, bg = (bgColor >>> 8) & 0xFF, bb = bgColor & 0xFF;
        int r = (int) (fr * weight + br * (1.0f - weight));
        int g = (int) (fg * weight + bg * (1.0f - weight));
        int b = (int) (fb * weight + bb * (1.0f - weight));
        buf.setPixel(x, y, PixmapBuffer.packARGB(255, r, g, b));
    }

    // =========================================================================
    // INDIKATOR 4: Define and Fill Region of Pixels (Flood-Fill & Boundary-Fill)
    // =========================================================================
    /** Konektivitas tetangga: 4 arah (atas, bawah, kiri, kanan) atau 8 arah (+ 4 diagonal). */
    public enum Connectivity {
        FOUR(new int[]{1, -1, 0, 0}, new int[]{0, 0, 1, -1}),
        EIGHT(new int[]{1, -1, 0, 0, 1, 1, -1, -1}, new int[]{0, 0, 1, -1, 1, -1, 1, -1});

        final int[] dx;
        final int[] dy;

        Connectivity(int[] dx, int[] dy) {
            this.dx = dx;
            this.dy = dy;
        }

        public Connectivity toggle() { return this == FOUR ? EIGHT : FOUR; }
        public int neighbors() { return dx.length; }
    }

    /** Flood-Fill iteratif berbasis Queue. Mengembalikan jumlah piksel yang diwarnai. */
    public static int floodFill(PixmapBuffer buf, int startX, int startY, int fillColor, Connectivity conn) {
        if (startX < 0 || startX >= buf.getWidth() || startY < 0 || startY >= buf.getHeight()) return 0;
        int targetColor = buf.getPixel(startX, startY);
        if (targetColor == fillColor) return 0;
        Queue<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{startX, startY});
        buf.setPixel(startX, startY, fillColor);
        int count = 1;
        while (!queue.isEmpty()) {
            int[] curr = queue.poll();
            for (int i = 0; i < conn.neighbors(); i++) {
                int nx = curr[0] + conn.dx[i];
                int ny = curr[1] + conn.dy[i];
                if (nx >= 0 && nx < buf.getWidth() && ny >= 0 && ny < buf.getHeight()) {
                    if (buf.getPixel(nx, ny) == targetColor) {
                        buf.setPixel(nx, ny, fillColor);
                        queue.add(new int[]{nx, ny});
                        count++;
                    }
                }
            }
        }
        return count;
    }

    /** Boundary-Fill iteratif berbasis Queue. Mengembalikan jumlah piksel yang diwarnai. */
    public static int boundaryFill(PixmapBuffer buf, int startX, int startY, int fillColor, int boundaryColor,
                                   Connectivity conn) {
        if (startX < 0 || startX >= buf.getWidth() || startY < 0 || startY >= buf.getHeight()) return 0;
        int startCol = buf.getPixel(startX, startY);
        if (startCol == boundaryColor || startCol == fillColor) return 0;
        Queue<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{startX, startY});
        buf.setPixel(startX, startY, fillColor);
        int count = 1;
        while (!queue.isEmpty()) {
            int[] curr = queue.poll();
            for (int i = 0; i < conn.neighbors(); i++) {
                int nx = curr[0] + conn.dx[i];
                int ny = curr[1] + conn.dy[i];
                if (nx >= 0 && nx < buf.getWidth() && ny >= 0 && ny < buf.getHeight()) {
                    int c = buf.getPixel(nx, ny);
                    if (c != boundaryColor && c != fillColor) {
                        buf.setPixel(nx, ny, fillColor);
                        queue.add(new int[]{nx, ny});
                        count++;
                    }
                }
            }
        }
        return count;
    }

    // Versi 4-connected sesuai modul (dipertahankan agar kompatibel)
    public static void floodFill4(PixmapBuffer buf, int startX, int startY, int fillColor) {
        floodFill(buf, startX, startY, fillColor, Connectivity.FOUR);
    }

    public static void boundaryFill4(PixmapBuffer buf, int startX, int startY, int fillColor, int boundaryColor) {
        boundaryFill(buf, startX, startY, fillColor, boundaryColor, Connectivity.FOUR);
    }

    // Versi 8-connected (modifikasi tugas Minggu 14)
    public static void floodFill8(PixmapBuffer buf, int startX, int startY, int fillColor) {
        floodFill(buf, startX, startY, fillColor, Connectivity.EIGHT);
    }

    public static void boundaryFill8(PixmapBuffer buf, int startX, int startY, int fillColor, int boundaryColor) {
        boundaryFill(buf, startX, startY, fillColor, boundaryColor, Connectivity.EIGHT);
    }

    // =========================================================================
    // INDIKATOR 5: Filling Polygon (Scan-Line Edge Table & Active Edge Table)
    // =========================================================================
    private static class Edge {
        int yMax;
        float xCurrent;
        float invSlope;

        Edge(int yMax, float xCurrent, float invSlope) {
            this.yMax = yMax;
            this.xCurrent = xCurrent;
            this.invSlope = invSlope;
        }
    }

    public static void fillPolygonScanLine(PixmapBuffer buf, int[][] vertices, int fillColor) {
        int n = vertices.length;
        if (n < 3) return;
        int yMinGlobal = Integer.MAX_VALUE;
        int yMaxGlobal = Integer.MIN_VALUE;
        for (int[] v : vertices) {
            yMinGlobal = Math.min(yMinGlobal, v[1]);
            yMaxGlobal = Math.max(yMaxGlobal, v[1]);
        }
        // 1. Bangun Edge Table (ET)
        Map<Integer, List<Edge>> edgeTable = new HashMap<>();
        for (int i = 0; i < n; i++) {
            int[] p1 = vertices[i];
            int[] p2 = vertices[(i + 1) % n];
            if (p1[1] == p2[1]) continue; // Abaikan sisi horizontal
            int yMin = Math.min(p1[1], p2[1]);
            int yMax = Math.max(p1[1], p2[1]);
            float xAtYMin = (p1[1] < p2[1]) ? p1[0] : p2[0];
            float invSlope = (float) (p2[0] - p1[0]) / (float) (p2[1] - p1[1]);
            edgeTable.computeIfAbsent(yMin, k -> new ArrayList<>())
                    .add(new Edge(yMax, xAtYMin, invSlope));
        }
        // 2. Proses Scanline dari yMinGlobal hingga yMaxGlobal menggunakan AET
        List<Edge> activeEdgeTable = new ArrayList<>();
        for (int y = yMinGlobal; y <= yMaxGlobal; y++) {
            if (edgeTable.containsKey(y)) {
                activeEdgeTable.addAll(edgeTable.get(y));
            }
            final int currentY = y;
            activeEdgeTable.removeIf(e -> e.yMax <= currentY);
            // Urutkan AET berdasarkan perpotongan X
            activeEdgeTable.sort(Comparator.comparingDouble(e -> e.xCurrent));
            // Isi pasangan perpotongan (Odd-Even Rule)
            for (int i = 0; i + 1 < activeEdgeTable.size(); i += 2) {
                int xStart = Math.round(activeEdgeTable.get(i).xCurrent);
                int xEnd = Math.round(activeEdgeTable.get(i + 1).xCurrent);
                for (int x = xStart; x <= xEnd; x++) {
                    buf.setPixel(x, y, fillColor);
                }
            }
            // Perbarui xCurrent untuk scanline berikutnya
            for (Edge e : activeEdgeTable) {
                e.xCurrent += e.invSlope;
            }
        }
    }

    /** Baris Edge Table untuk laporan: [yMin, yMax, xPadaYMin, 1/m], diurutkan menurut yMin lalu x. */
    public static List<double[]> edgeTableRows(int[][] v) {
        List<double[]> rows = new ArrayList<>();
        int n = v.length;
        for (int i = 0; i < n; i++) {
            int[] p1 = v[i];
            int[] p2 = v[(i + 1) % n];
            if (p1[1] == p2[1]) continue;
            int yMin = Math.min(p1[1], p2[1]);
            int yMax = Math.max(p1[1], p2[1]);
            double xAtYMin = (p1[1] < p2[1]) ? p1[0] : p2[0];
            double inv = (double) (p2[0] - p1[0]) / (double) (p2[1] - p1[1]);
            rows.add(new double[]{yMin, yMax, xAtYMin, inv});
        }
        rows.sort(Comparator.<double[]>comparingDouble(r -> r[0]).thenComparingDouble(r -> r[2]));
        return rows;
    }

    /** Isi AET (pasangan x yang diisi) pada scanline tertentu, untuk penelusuran manual di laporan. */
    public static List<double[]> activeEdgesAt(int[][] v, int scanY) {
        List<double[]> act = new ArrayList<>();
        for (double[] r : edgeTableRows(v)) {
            if (r[0] <= scanY && scanY < r[1]) {
                act.add(new double[]{r[0], r[1], r[2] + (scanY - r[0]) * r[3], r[3]});
            }
        }
        act.sort(Comparator.comparingDouble(a -> a[2]));
        return act;
    }

    // =========================================================================
    // INDIKATOR 6 (Lanjutan): Supersampling Anti-Aliasing (SSAA 2x2)
    // =========================================================================
    public static PixmapBuffer downsample2xSSAA(PixmapBuffer hiResBuf) {
        int outW = hiResBuf.getWidth() / 2;
        int outH = hiResBuf.getHeight() / 2;
        PixmapBuffer out = new PixmapBuffer(outW, outH);
        for (int y = 0; y < outH; y++) {
            for (int x = 0; x < outW; x++) {
                int c00 = hiResBuf.getPixel(x * 2, y * 2);
                int c10 = hiResBuf.getPixel(x * 2 + 1, y * 2);
                int c01 = hiResBuf.getPixel(x * 2, y * 2 + 1);
                int c11 = hiResBuf.getPixel(x * 2 + 1, y * 2 + 1);
                int r = (((c00 >>> 16) & 0xFF) + ((c10 >>> 16) & 0xFF) + ((c01 >>> 16) & 0xFF) + ((c11 >>> 16) & 0xFF)) / 4;
                int g = (((c00 >>> 8) & 0xFF) + ((c10 >>> 8) & 0xFF) + ((c01 >>> 8) & 0xFF) + ((c11 >>> 8) & 0xFF)) / 4;
                int b = ((c00 & 0xFF) + (c10 & 0xFF) + (c01 & 0xFF) + (c11 & 0xFF)) / 4;
                out.setPixel(x, y, PixmapBuffer.packARGB(255, r, g, b));
            }
        }
        return out;
    }
}
