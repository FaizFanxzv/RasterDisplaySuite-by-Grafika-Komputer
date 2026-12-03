package com.grafkom.raster;

import com.grafkom.raster.PixmapBuffer.BlendMode;
import com.grafkom.raster.RasterAlgorithms.Connectivity;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Ekspor screenshot laporan tanpa jendela grafis. Isi framebuffer raster 200 x 150 diperbesar 4x
 * tanpa interpolasi (sama dengan tampilan GL_NEAREST pada jendela 800 x 600), lalu disimpan sebagai PNG.
 * Juga menulis data pendukung laporan (stats.txt dan trace_bresenham.txt).
 * Dijalankan oleh SCREENSHOT_LAPORAN.bat.
 */
public class ReportCapture {
    public static final int SCALE = 4;

    public static BufferedImage toImage(PixmapBuffer p, int scale) {
        BufferedImage img = new BufferedImage(p.getWidth() * scale, p.getHeight() * scale, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < p.getHeight(); y++) {
            for (int x = 0; x < p.getWidth(); x++) {
                int c = p.getPixel(x, y) | 0xFF000000;
                for (int j = 0; j < scale; j++)
                    for (int i = 0; i < scale; i++) img.setRGB(x * scale + i, y * scale + j, c);
            }
        }
        return img;
    }

    public static File saveFrame(PixmapBuffer p, String prefix) throws IOException {
        File dir = new File("screenshots");
        dir.mkdirs();
        File f = new File(dir, prefix + "_" + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()) + ".png");
        ImageIO.write(toImage(p, SCALE), "png", f);
        return f;
    }

    private static void save(PixmapBuffer p, File dir, String name) throws IOException {
        ImageIO.write(toImage(p, SCALE), "png", new File(dir, name + ".png"));
        System.out.println("  [OK] " + name + ".png");
    }

    private static PixmapBuffer shot(SceneRenderer s) {
        PixmapBuffer c = new PixmapBuffer(SceneRenderer.RASTER_W, SceneRenderer.RASTER_H);
        s.render(c);
        return c;
    }

    /** Jumlah warna berbeda pada area persegi (x, y, w, h). */
    public static int distinctColors(PixmapBuffer p, int x, int y, int w, int h) {
        Set<Integer> set = new HashSet<>();
        for (int j = y; j < y + h; j++) for (int i = x; i < x + w; i++) set.add(p.getPixel(i, j) & 0xFFFFFF);
        return set.size();
    }

    /** Jumlah piksel yang berbeda dari warna latar pada area persegi. */
    public static int nonBackground(PixmapBuffer p, int x, int y, int w, int h) {
        int n = 0;
        for (int j = y; j < y + h; j++)
            for (int i = x; i < x + w; i++) if ((p.getPixel(i, j) & 0xFFFFFF) != (SceneRenderer.BG & 0xFFFFFF)) n++;
        return n;
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "screenshots");
        dir.mkdirs();
        System.out.println("=== SCREENSHOT LAPORAN MINGGU 14 -> " + dir.getAbsolutePath());
        List<String> stats = new ArrayList<>();

        // --- Tampilan awal + Indikator 3 & 6 (scene 1) ---
        SceneRenderer s = new SceneRenderer();
        s.activeScene = 1;
        PixmapBuffer awal = shot(s);
        save(awal, dir, "g3_1_tampilan_awal");
        for (int m = 0; m < 3; m++) {
            s.aaMode = m;
            PixmapBuffer f = shot(s);
            save(f, dir, "g_aa_scene1_mode" + m);
            stats.add("star_colors_mode" + m + "=" + distinctColors(f, 5, 30, 90, 90));
            stats.add("star_nonbg_mode" + m + "=" + nonBackground(f, 5, 30, 90, 90));
        }
        s.aaMode = 0;
        s.activeScene = 6;
        PixmapBuffer cmp = shot(s);
        save(cmp, dir, "g_aa_compare_scene6");

        // --- Indikator 1: manipulasi pixmap (scene 4) ---
        s = new SceneRenderer();
        s.activeScene = 4;
        String[] mn = {"normal", "invert", "gray", "flip", "rot180"};
        for (int m = 0; m < 5; m++) {
            s.manipMode = m;
            save(shot(s), dir, "g_manip_" + mn[m]);
        }
        s.manipMode = 0;

        // --- Indikator 2: kombinasi pixmap ---
        BlendMode[] modes = {BlendMode.ALPHA_BLEND, BlendMode.XOR, BlendMode.AND, BlendMode.OR, BlendMode.REPLACE};
        for (BlendMode bm : modes) {
            s.blendMode = bm;
            save(shot(s), dir, "g_blend_" + bm.name().toLowerCase());
        }
        // XOR dua kali mengembalikan latar belakang
        SceneRenderer s2 = new SceneRenderer();
        PixmapBuffer base = new PixmapBuffer(SceneRenderer.RASTER_W, SceneRenderer.RASTER_H);
        base.clear(SceneRenderer.BG);
        s2.drawBackdropScene4(base);
        PixmapBuffer sprite = SceneRenderer.createSprite();
        PixmapBuffer once = base.copy();
        once.compositeFrom(sprite, 85, 55, BlendMode.XOR);
        PixmapBuffer twice = once.copy();
        twice.compositeFrom(sprite, 85, 55, BlendMode.XOR);
        save(base, dir, "g_xor_0_asli");
        save(once, dir, "g_xor_1_sekali");
        save(twice, dir, "g_xor_2_dua_kali");
        stats.add("xor_twice_restores=" + twice.sameContent(base));

        // --- Indikator 4: region fill ---
        s = new SceneRenderer();
        s.activeScene = 2;
        for (Connectivity c : Connectivity.values()) {
            s.connectivity = c;
            save(shot(s), dir, "g_region_" + c.neighbors());
        }

        // Statistik pengisian (jumlah piksel) untuk tabel laporan
        for (Connectivity c : Connectivity.values()) {
            PixmapBuffer b = new PixmapBuffer(SceneRenderer.RASTER_W, SceneRenderer.RASTER_H);
            b.clear(SceneRenderer.BG);
            SceneRenderer.drawRect(b, 8, 12, 90, 126, SceneRenderer.WHITE);
            int[][] dia = {{53, 37}, {91, 75}, {53, 113}, {15, 75}};
            for (int i = 0; i < 4; i++)
                RasterAlgorithms.drawLineBresenham(b, dia[i][0], dia[i][1], dia[(i + 1) % 4][0], dia[(i + 1) % 4][1], SceneRenderer.WHITE);
            int diamond = RasterAlgorithms.boundaryFill(b, 53, 75, SceneRenderer.CORAL, SceneRenderer.WHITE, c);
            stats.add("fill_diamond_" + c.neighbors() + "=" + diamond);

            PixmapBuffer b2 = new PixmapBuffer(SceneRenderer.RASTER_W, SceneRenderer.RASTER_H);
            b2.clear(SceneRenderer.BG);
            SceneRenderer.fillRect(b2, 112, 80, 30, 24, SceneRenderer.GRAY);
            SceneRenderer.fillRect(b2, 142, 104, 30, 24, SceneRenderer.GRAY);
            int blocks = RasterAlgorithms.floodFill(b2, 127, 92, SceneRenderer.CYAN, c);
            stats.add("fill_blocks_" + c.neighbors() + "=" + blocks);

            PixmapBuffer b3 = new PixmapBuffer(SceneRenderer.RASTER_W, SceneRenderer.RASTER_H);
            b3.clear(SceneRenderer.BG);
            SceneRenderer.drawRect(b3, 110, 20, 35, 35, SceneRenderer.WHITE);
            int box = RasterAlgorithms.boundaryFill(b3, 125, 35, SceneRenderer.EMERALD, SceneRenderer.WHITE, c);
            stats.add("fill_box_" + c.neighbors() + "=" + box);
        }

        // --- Indikator 5: polygon fill ---
        s = new SceneRenderer();
        s.activeScene = 3;
        save(shot(s), dir, "g_polygon_scene3");
        s.activeScene = 5;
        save(shot(s), dir, "g_fullsuite_scene5");

        // --- Data pendukung: Edge Table dan AET ---
        try (PrintWriter w = new PrintWriter(new File(dir, "edge_table.txt"), StandardCharsets.UTF_8)) {
            w.println("# ET poligon panah (yMin yMax xPadaYMin 1/m)");
            for (double[] r : RasterAlgorithms.edgeTableRows(SceneRenderer.POLY_ARROW))
                w.printf(Locale.US, "%d %d %.1f %.4f%n", (int) r[0], (int) r[1], r[2], r[3] + 0.0);
            w.println("# ET huruf F");
            for (double[] r : RasterAlgorithms.edgeTableRows(SceneRenderer.POLY_LETTER_F))
                w.printf(Locale.US, "%d %d %.1f %.4f%n", (int) r[0], (int) r[1], r[2], r[3] + 0.0);
            w.println("# AET panah pada scanline 80 / 100 / 120");
            for (int y : new int[]{80, 100, 120}) {
                StringBuilder sb = new StringBuilder("y=" + y + ":");
                for (double[] a : RasterAlgorithms.activeEdgesAt(SceneRenderer.POLY_ARROW, y))
                    sb.append(String.format(Locale.US, " [ymax=%d x=%.2f]", (int) a[1], a[2]));
                w.println(sb);
            }
            w.println("# AET huruf F pada scanline 25 / 50 / 70 / 100");
            for (int y : new int[]{25, 50, 70, 100}) {
                StringBuilder sb = new StringBuilder("y=" + y + ":");
                for (double[] a : RasterAlgorithms.activeEdgesAt(SceneRenderer.POLY_LETTER_F, y))
                    sb.append(String.format(Locale.US, " [ymax=%d x=%.2f]", (int) a[1], a[2]));
                w.println(sb);
            }
        }

        // --- Data pendukung: penelusuran manual Bresenham ---
        int x0 = 2, y0 = 2, x1 = 13, y1 = 7;
        List<Integer> pk = new ArrayList<>();
        List<int[]> pts = RasterAlgorithms.bresenhamDecisionTrace(x0, y0, x1, y1, pk);
        try (PrintWriter w = new PrintWriter(new File(dir, "trace_bresenham.txt"), StandardCharsets.UTF_8)) {
            w.printf("garis (%d,%d)->(%d,%d) dx=%d dy=%d p0=%d%n", x0, y0, x1, y1, x1 - x0, y1 - y0, pk.get(0));
            for (int k = 0; k < pk.size(); k++)
                w.printf("k=%d pk=%d pilih=%s piksel=(%d,%d)%n", k, pk.get(k), pk.get(k) < 0 ? "E" : "NE",
                        pts.get(k + 1)[0], pts.get(k + 1)[1]);
        }

        try (PrintWriter w = new PrintWriter(new File(dir, "stats.txt"), StandardCharsets.UTF_8)) {
            for (String st : stats) w.println(st);
        }
        System.out.println("Selesai. Statistik: ");
        for (String st : stats) System.out.println("  " + st);
    }
}
