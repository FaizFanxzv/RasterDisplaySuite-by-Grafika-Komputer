package com.grafkom.raster;

import com.grafkom.raster.PixmapBuffer.BlendMode;
import com.grafkom.raster.RasterAlgorithms.Connectivity;

import java.util.*;

/** Uji perhitungan tanpa jendela grafis untuk keenam indikator. Dijalankan oleh SELFTEST.bat. */
public class RasterSelfTest {
    private static int pass = 0, fail = 0;
    private static final Map<String, int[]> groups = new LinkedHashMap<>();
    private static String group = "";

    private static void begin(String g) { group = g; groups.putIfAbsent(g, new int[2]); System.out.println("\n[" + g + "]"); }

    private static void check(String name, boolean ok) {
        if (ok) { pass++; groups.get(group)[0]++; } else { fail++; groups.get(group)[1]++; }
        System.out.println("  " + (ok ? "PASS" : "FAIL") + "  " + name);
    }

    private static int rgb(int r, int g, int b) { return PixmapBuffer.packARGB(255, r, g, b); }

    private static PixmapBuffer blank(int w, int h) { PixmapBuffer p = new PixmapBuffer(w, h); p.clear(SceneRenderer.BG); return p; }

    private static Set<Long> lineSet(int x0, int y0, int x1, int y1) {
        PixmapBuffer b = new PixmapBuffer(64, 64);
        b.clear(0xFF000000);
        RasterAlgorithms.drawLineBresenham(b, x0, y0, x1, y1, 0xFFFFFFFF);
        Set<Long> s = new HashSet<>();
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) if (b.getPixel(x, y) == 0xFFFFFFFF) s.add((long) y * 64 + x);
        return s;
    }

    // Titik di dalam poligon menurut aturan ganjil-genap (acuan independen)
    private static boolean insideEvenOdd(int[][] poly, double px, double py) {
        boolean in = false;
        for (int i = 0, j = poly.length - 1; i < poly.length; j = i++) {
            double xi = poly[i][0], yi = poly[i][1], xj = poly[j][0], yj = poly[j][1];
            if (((yi > py) != (yj > py)) && (px < (xj - xi) * (py - yi) / (yj - yi) + xi)) in = !in;
        }
        return in;
    }

    private static double distToEdges(int[][] poly, double px, double py) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < poly.length; i++) {
            int[] a = poly[i], b = poly[(i + 1) % poly.length];
            double dx = b[0] - a[0], dy = b[1] - a[1];
            double t = Math.max(0, Math.min(1, ((px - a[0]) * dx + (py - a[1]) * dy) / (dx * dx + dy * dy)));
            best = Math.min(best, Math.hypot(px - (a[0] + t * dx), py - (a[1] + t * dy)));
        }
        return best;
    }

    public static void main(String[] args) {
        System.out.println("=== SELF-TEST RasterDisplaySuite (Minggu 14) ===");

        // ------------------------------------------------------------------ Indikator 1
        begin("Indikator 1 - Manipulasi Pixmap");
        PixmapBuffer p = new PixmapBuffer(200, 150);
        check("Alamat linear Row-Major (x=7, y=3, W=200) = 607", p.linearIndex(7, 3) == 3 * 200 + 7);
        p.setPixel(10, 20, rgb(1, 2, 3));
        check("setPixel/getPixel pada (10,20)", p.getPixel(10, 20) == rgb(1, 2, 3));
        p.setPixel(-1, 0, rgb(9, 9, 9)); p.setPixel(200, 0, rgb(9, 9, 9)); p.setPixel(0, 150, rgb(9, 9, 9));
        check("Bounds checking: tulis di luar kanvas diabaikan", p.getPixel(-1, 0) == 0xFF000000 && p.getPixel(200, 0) == 0xFF000000);
        PixmapBuffer q = blank(40, 30);
        q.setPixel(3, 4, rgb(200, 100, 50)); q.setPixel(39, 29, rgb(10, 20, 30));
        PixmapBuffer orig = q.copy();
        q.applyInvertFilter();
        check("Invert: (200,100,50) -> (55,155,205)", (q.getPixel(3, 4) & 0xFFFFFF) == ((55 << 16) | (155 << 8) | 205));
        q.applyInvertFilter();
        check("Invert dua kali = identitas", q.sameContent(orig));
        q.applyGrayscaleFilter();
        int gray = q.getPixel(3, 4) & 0xFF;
        check("Grayscale: 0,299*200+0,587*100+0,114*50 = 124", gray == 124 && ((q.getPixel(3, 4) >> 8) & 0xFF) == 124);
        q = orig.copy();
        q.flipHorizontal();
        check("FlipH: piksel (3,4) pindah ke (36,4)", q.getPixel(36, 4) == orig.getPixel(3, 4));
        q.flipHorizontal();
        check("FlipH dua kali = identitas", q.sameContent(orig));
        q.rotate180();
        check("Rotate180: (39,29) pindah ke (0,0)", q.getPixel(0, 0) == orig.getPixel(39, 29));
        q.rotate180();
        check("Rotate180 dua kali = identitas", q.sameContent(orig));
        q.adjustBrightness(300);
        check("Kecerahan +300 dijepit pada 255", (q.getPixel(3, 4) & 0xFFFFFF) == 0xFFFFFF);

        // ------------------------------------------------------------------ Indikator 2
        begin("Indikator 2 - Kombinasi Pixmap");
        PixmapBuffer dst = new PixmapBuffer(4, 4); dst.clear(rgb(100, 150, 200));
        PixmapBuffer src = new PixmapBuffer(2, 2); src.clear(PixmapBuffer.packARGB(255, 240, 15, 60));
        PixmapBuffer d0 = dst.copy();
        dst.compositeFrom(src, 1, 1, BlendMode.XOR);
        check("XOR: 100 ^ 240 = 148 pada kanal merah", ((dst.getPixel(1, 1) >> 16) & 0xFF) == (100 ^ 240));
        dst.compositeFrom(src, 1, 1, BlendMode.XOR);
        check("XOR dua kali mengembalikan latar belakang", dst.sameContent(d0));
        dst = d0.copy(); dst.compositeFrom(src, 1, 1, BlendMode.AND);
        check("AND: 150 & 15 = 6 pada kanal hijau", ((dst.getPixel(1, 1) >> 8) & 0xFF) == (150 & 15));
        dst = d0.copy(); dst.compositeFrom(src, 1, 1, BlendMode.OR);
        check("OR: 200 | 60 = 252 pada kanal biru", (dst.getPixel(1, 1) & 0xFF) == (200 | 60));
        dst = d0.copy(); dst.compositeFrom(src, 1, 1, BlendMode.REPLACE);
        check("REPLACE: piksel tujuan = piksel sumber", dst.getPixel(2, 2) == src.getPixel(0, 0) && dst.getPixel(0, 0) == d0.getPixel(0, 0));
        PixmapBuffer s0 = new PixmapBuffer(1, 1); s0.setPixel(0, 0, PixmapBuffer.packARGB(0, 255, 0, 0));
        dst = d0.copy(); dst.compositeFrom(s0, 0, 0, BlendMode.ALPHA_BLEND);
        check("Alpha = 0: latar belakang tidak berubah", dst.getPixel(0, 0) == d0.getPixel(0, 0));
        s0.setPixel(0, 0, PixmapBuffer.packARGB(255, 255, 0, 0));
        dst = d0.copy(); dst.compositeFrom(s0, 0, 0, BlendMode.ALPHA_BLEND);
        check("Alpha = 1: hasil = warna sumber", (dst.getPixel(0, 0) & 0xFFFFFF) == 0xFF0000);
        s0.setPixel(0, 0, PixmapBuffer.packARGB(128, 200, 100, 0));
        dst = new PixmapBuffer(1, 1); dst.setPixel(0, 0, rgb(0, 0, 200));
        dst.compositeFrom(s0, 0, 0, BlendMode.ALPHA_BLEND);
        int o = dst.getPixel(0, 0);
        check("Alpha 128/255: (100, 50, 99) sesuai C = a*S + (1-a)*D",
                ((o >> 16) & 0xFF) == 100 && ((o >> 8) & 0xFF) == 50 && (o & 0xFF) == 99);
        dst = d0.copy(); dst.compositeFrom(src, 3, 3, BlendMode.XOR);
        check("Clipping: sprite melewati tepi kanvas tidak error", dst.getPixel(3, 3) != d0.getPixel(3, 3));

        // ------------------------------------------------------------------ Indikator 3
        begin("Indikator 3 - Algoritma Bresenham");
        int[][] octants = {{10, 10, 40, 20}, {10, 10, 20, 40}, {40, 10, 10, 20}, {40, 10, 30, 40},
                {40, 40, 10, 30}, {40, 40, 30, 10}, {10, 40, 40, 30}, {10, 40, 20, 10}};
        boolean all = true, adj = true;
        for (int[] l : octants) {
            Set<Long> s = lineSet(l[0], l[1], l[2], l[3]);
            all &= s.size() == Math.max(Math.abs(l[2] - l[0]), Math.abs(l[3] - l[1])) + 1;
            all &= s.contains((long) l[1] * 64 + l[0]) && s.contains((long) l[3] * 64 + l[2]);
        }
        check("Delapan oktan: jumlah piksel = max(dx,dy)+1 dan titik ujung ikut digambar", all);
        check("Garis horizontal (5,5)-(25,5) = 21 piksel", lineSet(5, 5, 25, 5).size() == 21);
        check("Garis vertikal (5,5)-(5,25) = 21 piksel", lineSet(5, 5, 5, 25).size() == 21);
        check("Garis diagonal (5,5)-(25,25) = 21 piksel", lineSet(5, 5, 25, 25).size() == 21);
        check("Titik tunggal (7,7)-(7,7) = 1 piksel", lineSet(7, 7, 7, 7).size() == 1);
        List<Integer> pk = new ArrayList<>();
        List<int[]> tr = RasterAlgorithms.bresenhamDecisionTrace(2, 2, 13, 7, pk);
        check("p0 = 2dy - dx = 2*5 - 11 = -1", pk.get(0) == -1);
        int[] expPk = {-1, 9, -3, 7, -5, 5, -7, 3, -9, 1, -11};
        check("Deret p_k manual (-1, 9, -3, 7, -5, 5, -7, 3, -9, 1, -11)", pk.equals(toList(expPk)));
        Set<Long> manual = new HashSet<>();
        for (int[] pt : tr) manual.add((long) pt[1] * 64 + pt[0]);
        check("Piksel lintasan p_k identik dengan drawLineBresenham", manual.equals(lineSet(2, 2, 13, 7)));
        boolean equalAll = true; int tested = 0;
        for (int dx = 1; dx <= 41; dx += 2)            // dx ganjil: p_k tidak pernah 0 (tanpa kasus seri)
            for (int dy = 0; dy <= dx; dy++) {
                tested++;
                List<int[]> t2 = RasterAlgorithms.bresenhamDecisionTrace(3, 3, 3 + dx, 3 + dy, null);
                Set<Long> m2 = new HashSet<>();
                for (int[] pt : t2) m2.add((long) pt[1] * 64 + pt[0]);
                equalAll &= m2.equals(lineSet(3, 3, 3 + dx, 3 + dy));
            }
        check("Ekuivalensi p_k vs err-integer pada " + tested + " garis oktan pertama (dx ganjil)", equalAll);

        // ------------------------------------------------------------------ Indikator 4
        begin("Indikator 4 - Region Fill");
        for (Connectivity c : Connectivity.values()) {
            PixmapBuffer b = blank(200, 150);
            SceneRenderer.drawRect(b, 110, 20, 35, 35, SceneRenderer.WHITE);
            int n = RasterAlgorithms.boundaryFill(b, 125, 35, SceneRenderer.EMERALD, SceneRenderer.WHITE, c);
            check("Boundary-Fill " + c.neighbors() + "-conn pada persegi 35x35: 34*34 = 1156 piksel", n == 34 * 34);
            check("Boundary-Fill " + c.neighbors() + "-conn: batas putih tidak tertimpa", b.getPixel(110, 20) == SceneRenderer.WHITE);
            b = blank(200, 150);
            SceneRenderer.drawRect(b, 155, 20, 35, 35, SceneRenderer.CYAN);
            n = RasterAlgorithms.floodFill(b, 170, 35, SceneRenderer.CORAL, c);
            check("Flood-Fill " + c.neighbors() + "-conn pada persegi 35x35: 1156 piksel", n == 1156);
        }
        PixmapBuffer dia4 = blank(200, 150), dia8 = blank(200, 150);
        for (PixmapBuffer b : new PixmapBuffer[]{dia4, dia8}) {
            SceneRenderer.drawRect(b, 8, 12, 90, 126, SceneRenderer.WHITE);
            int[][] d = {{53, 37}, {91, 75}, {53, 113}, {15, 75}};
            for (int i = 0; i < 4; i++)
                RasterAlgorithms.drawLineBresenham(b, d[i][0], d[i][1], d[(i + 1) % 4][0], d[(i + 1) % 4][1], SceneRenderer.WHITE);
        }
        int n4 = RasterAlgorithms.boundaryFill(dia4, 53, 75, SceneRenderer.CORAL, SceneRenderer.WHITE, Connectivity.FOUR);
        int n8 = RasterAlgorithms.boundaryFill(dia8, 53, 75, SceneRenderer.CORAL, SceneRenderer.WHITE, Connectivity.EIGHT);
        check("Batas diagonal: 4-conn tertahan di dalam belah ketupat (" + n4 + " piksel)", dia4.getPixel(20, 20) == SceneRenderer.BG);
        check("Batas diagonal: 8-conn bocor ke seluruh wadah (" + n8 + " > " + n4 + ")", n8 > n4 && dia8.getPixel(20, 20) == SceneRenderer.CORAL);
        check("8-conn tetap tertahan di batas wadah persegi", dia8.getPixel(5, 5) == SceneRenderer.BG);
        int[] counts = new int[2];
        for (Connectivity c : Connectivity.values()) {
            PixmapBuffer b = blank(200, 150);
            SceneRenderer.fillRect(b, 112, 80, 30, 24, SceneRenderer.GRAY);
            SceneRenderer.fillRect(b, 142, 104, 30, 24, SceneRenderer.GRAY);
            counts[c.ordinal()] = RasterAlgorithms.floodFill(b, 127, 92, SceneRenderer.CYAN, c);
        }
        check("Dua blok bersentuhan diagonal: 4-conn = 720 piksel (satu blok)", counts[0] == 720);
        check("Dua blok bersentuhan diagonal: 8-conn = 1440 piksel (kedua blok)", counts[1] == 1440);
        // Kondisi berhenti: pulau berwarna lain di dalam region
        PixmapBuffer isl1 = blank(60, 60), isl2 = blank(60, 60);
        for (PixmapBuffer b : new PixmapBuffer[]{isl1, isl2}) {
            SceneRenderer.drawRect(b, 5, 5, 50, 50, SceneRenderer.WHITE);
            SceneRenderer.fillRect(b, 25, 25, 10, 10, SceneRenderer.EMERALD);
        }
        RasterAlgorithms.floodFill(isl1, 10, 10, SceneRenderer.CORAL, Connectivity.FOUR);
        RasterAlgorithms.boundaryFill(isl2, 10, 10, SceneRenderer.CORAL, SceneRenderer.WHITE, Connectivity.FOUR);
        check("Flood-Fill berhenti di pulau (warna interior berbeda): pulau tetap hijau", isl1.getPixel(30, 30) == SceneRenderer.EMERALD);
        check("Boundary-Fill hanya berhenti di warna batas: pulau ikut tertimpa", isl2.getPixel(30, 30) == SceneRenderer.CORAL);
        check("Titik awal di luar kanvas: tidak ada piksel diwarnai", RasterAlgorithms.floodFill(blank(10, 10), -3, 4, SceneRenderer.CORAL, Connectivity.EIGHT) == 0);

        // ------------------------------------------------------------------ Indikator 5
        begin("Indikator 5 - Scan-Line Polygon Fill");
        PixmapBuffer rb = blank(100, 100);
        RasterAlgorithms.fillPolygonScanLine(rb, new int[][]{{10, 10}, {30, 10}, {30, 20}, {10, 20}}, SceneRenderer.CORAL);
        int cnt = 0;
        for (int y = 0; y < 100; y++) for (int x = 0; x < 100; x++) if (rb.getPixel(x, y) == SceneRenderer.CORAL) cnt++;
        check("Persegi panjang: 10 baris x 21 piksel = 210 (y_max tidak diisi, x inklusif)", cnt == 210);
        check("Sisi horizontal tidak masuk Edge Table (persegi: 2 sisi)", RasterAlgorithms.edgeTableRows(new int[][]{{10, 10}, {30, 10}, {30, 20}, {10, 20}}).size() == 2);
        check("Edge Table huruf F: 5 sisi non-horizontal", RasterAlgorithms.edgeTableRows(SceneRenderer.POLY_LETTER_F).size() == 5);
        check("Edge Table panah: 6 sisi, semuanya non-horizontal", RasterAlgorithms.edgeTableRows(SceneRenderer.POLY_ARROW).size() == 6);
        check("AET huruf F pada y=25 berisi 2 sisi (batang atas)", RasterAlgorithms.activeEdgesAt(SceneRenderer.POLY_LETTER_F, 25).size() == 2);
        check("AET huruf F pada y=50 berisi 2 sisi (hanya batang)", RasterAlgorithms.activeEdgesAt(SceneRenderer.POLY_LETTER_F, 50).size() == 2);
        double ex = RasterAlgorithms.activeEdgesAt(SceneRenderer.POLY_ARROW, 100).get(0)[2];
        check("x pada scanline 100 diperbarui x + (1/m)*(y - ymin) = " + String.format(Locale.US, "%.2f", ex), Math.abs(ex - 129.26) < 0.01);
        int[][][] polys = {SceneRenderer.POLY_LETTER_F, SceneRenderer.POLY_PENTAGRAM, SceneRenderer.POLY_ARROW};
        String[] names = {"huruf F (konkaf)", "bintang 5 sisi (self-intersecting)", "panah (konkaf)"};
        for (int k = 0; k < 3; k++) {
            PixmapBuffer pb = blank(200, 150);
            RasterAlgorithms.fillPolygonScanLine(pb, polys[k], SceneRenderer.CORAL);
            int tot = 0, bad = 0;
            for (int y = 0; y < 150; y++)
                for (int x = 0; x < 200; x++) {
                    if (distToEdges(polys[k], x, y) < 1.5) continue;       // abaikan piksel dekat tepi
                    tot++;
                    if ((pb.getPixel(x, y) == SceneRenderer.CORAL) != insideEvenOdd(polys[k], x, y)) bad++;
                }
            check("Aturan ganjil-genap " + names[k] + ": " + tot + " piksel diuji, selisih " + bad, bad == 0);
        }
        PixmapBuffer pg = blank(200, 150);
        RasterAlgorithms.fillPolygonScanLine(pg, SceneRenderer.POLY_PENTAGRAM, SceneRenderer.CORAL);
        check("Pusat bintang berongga (paritas genap), lengan terisi", pg.getPixel(150, 38) == SceneRenderer.BG && pg.getPixel(150, 12) == SceneRenderer.CORAL);
        PixmapBuffer tiny = blank(20, 20);
        RasterAlgorithms.fillPolygonScanLine(tiny, new int[][]{{1, 1}, {5, 5}}, SceneRenderer.CORAL);
        check("Poligon < 3 titik diabaikan", tiny.sameContent(blank(20, 20)));

        // ------------------------------------------------------------------ Indikator 6
        begin("Indikator 6 - Aliasing dan Anti-Aliasing");
        PixmapBuffer wh = blank(60, 30);
        RasterAlgorithms.drawLineAntiAliasedWu(wh, 5, 10, 50, 10, SceneRenderer.WHITE);
        int onRow = 0, offRow = 0;
        for (int x = 8; x < 48; x++) { if (wh.getPixel(x, 10) == SceneRenderer.WHITE) onRow++; if (wh.getPixel(x, 11) != SceneRenderer.BG) offRow++; }
        check("Wu: garis horizontal pada y bulat = tepat satu baris piksel penuh", onRow == 40 && offRow == 0);
        PixmapBuffer wl = blank(80, 40);
        RasterAlgorithms.drawLineAntiAliasedWu(wl, 5, 5, 70, 25, SceneRenderer.WHITE);
        Set<Integer> levels = new HashSet<>();
        for (int y = 0; y < 40; y++) for (int x = 0; x < 80; x++) levels.add(wl.getPixel(x, y) & 0xFF);
        check("Wu: garis miring menghasilkan banyak level intensitas (" + levels.size() + " > 8)", levels.size() > 8);
        PixmapBuffer bl = blank(80, 40);
        RasterAlgorithms.drawLineBresenham(bl, 5, 5, 70, 25, SceneRenderer.WHITE);
        Set<Integer> lv2 = new HashSet<>();
        for (int y = 0; y < 40; y++) for (int x = 0; x < 80; x++) lv2.add(bl.getPixel(x, y) & 0xFF);
        check("Bresenham: hanya 2 level intensitas (latar + garis)", lv2.size() == 2);
        // Jumlah intensitas per kolom dipertahankan (dua piksel bertetangga menjumlah ke bobot 1)
        double lumBg = SceneRenderer.BG & 0xFF, lumFg = SceneRenderer.WHITE & 0xFF;
        double maxErr = 0;
        for (int x = 12; x < 62; x++) {
            double sum = 0;
            for (int y = 0; y < 40; y++) sum += ((wl.getPixel(x, y) & 0xFF) - lumBg) / (lumFg - lumBg);
            maxErr = Math.max(maxErr, Math.abs(sum - 1.0));
        }
        check("Wu: jumlah cakupan per kolom = 1 (galat maks " + String.format(Locale.US, "%.3f", maxErr) + " < 0,05)", maxErr < 0.05);
        PixmapBuffer hi = new PixmapBuffer(4, 4); hi.clear(0xFF000000);
        hi.setPixel(0, 0, 0xFFFFFFFF); hi.setPixel(1, 0, 0xFFFFFFFF);
        PixmapBuffer lo = RasterAlgorithms.downsample2xSSAA(hi);
        check("SSAA 2x2: separuh sub-piksel putih -> abu-abu 127", lo.getWidth() == 2 && (lo.getPixel(0, 0) & 0xFF) == 127);
        check("SSAA 2x2: blok hitam tetap hitam", (lo.getPixel(1, 1) & 0xFFFFFF) == 0);
        PixmapBuffer uni = new PixmapBuffer(8, 8); uni.clear(rgb(40, 80, 120));
        check("SSAA 2x2: citra seragam tidak berubah", (RasterAlgorithms.downsample2xSSAA(uni).getPixel(3, 3) & 0xFFFFFF) == ((40 << 16) | (80 << 8) | 120));
        SceneRenderer sr = new SceneRenderer();
        sr.activeScene = 1; sr.aaMode = 2;
        PixmapBuffer ss = new PixmapBuffer(200, 150); sr.render(ss);
        check("SSAA pada bintang: lebih dari 3 level warna (" + ReportCapture.distinctColors(ss, 5, 30, 90, 90) + ")", ReportCapture.distinctColors(ss, 5, 30, 90, 90) > 3);
        sr.aaMode = 0; PixmapBuffer aliased = new PixmapBuffer(200, 150); sr.render(aliased);
        check("Bresenham pada bintang: 2 warna saja", ReportCapture.distinctColors(aliased, 5, 30, 90, 90) == 2);

        // ------------------------------------------------------------------ Integrasi
        begin("Integrasi Scene");
        boolean allOk = true;
        SceneRenderer all5 = new SceneRenderer();
        for (int sc = 1; sc <= 6; sc++)
            for (int m = 0; m < SceneRenderer.MANIP_NAMES.length; m++) {
                all5.activeScene = sc; all5.manipMode = m;
                try { all5.render(new PixmapBuffer(200, 150)); } catch (Exception e) { allOk = false; }
            }
        check("Semua scene (1-6) x semua mode manipulasi dirender tanpa exception", allOk);
        all5.reset(); all5.activeScene = 4;
        for (BlendMode bm : BlendMode.values()) { all5.blendMode = bm; try { all5.render(new PixmapBuffer(200, 150)); } catch (Exception e) { allOk = false; } }
        check("Semua mode blend dirender pada scene 4", allOk);
        check("Buffer RGBA GPU = 200 x 150 x 4 = 120000 byte", new PixmapBuffer(200, 150).toRGBAByteBuffer().remaining() == 120000);

        // ------------------------------------------------------------------ Ringkasan
        System.out.println("\n=== RINGKASAN ===");
        for (Map.Entry<String, int[]> e : groups.entrySet())
            System.out.printf("  %-38s lulus %2d  gagal %d%n", e.getKey(), e.getValue()[0], e.getValue()[1]);
        System.out.println("TOTAL: " + pass + " lulus, " + fail + " gagal");
        System.out.println(fail == 0 ? "SEMUA UJI LULUS" : "ADA UJI GAGAL");
        System.exit(fail == 0 ? 0 : 1);
    }

    private static List<Integer> toList(int[] a) { List<Integer> l = new ArrayList<>(); for (int v : a) l.add(v); return l; }
}
