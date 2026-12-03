package com.grafkom.raster;

import com.grafkom.raster.PixmapBuffer.BlendMode;
import com.grafkom.raster.RasterAlgorithms.Connectivity;

import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Mengukur waktu render CPU per frame (software rasterizer saja, tanpa unggah ke GPU) untuk tiap
 * konfigurasi scene. Hasil ditulis ke benchmark_hasil.txt. Dijalankan oleh SCREENSHOT_LAPORAN.bat.
 */
public class RasterBenchmark {
    private static final int WARMUP = 1500, FRAMES = 300, RUNS = 7;

    private static double measure(SceneRenderer s, PixmapBuffer canvas) {
        for (int i = 0; i < WARMUP; i++) s.render(canvas);
        double[] runs = new double[RUNS];
        for (int r = 0; r < RUNS; r++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < FRAMES; i++) s.render(canvas);
            runs[r] = (System.nanoTime() - t0) / 1e6 / FRAMES;
        }
        java.util.Arrays.sort(runs);
        return runs[RUNS / 2];            // median agar tahan terhadap derau JIT/GC
    }

    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "screenshots/benchmark_hasil.txt");
        if (out.getParentFile() != null) out.getParentFile().mkdirs();
        PixmapBuffer canvas = new PixmapBuffer(SceneRenderer.RASTER_W, SceneRenderer.RASTER_H);
        StringBuilder sb = new StringBuilder();
        sb.append("# konfigurasi | ms/frame | FPS setara\n");
        String javaInfo = System.getProperty("java.runtime.name", "Java") + " " + System.getProperty("java.version")
                + " | " + System.getProperty("os.name") + " | CPU inti: " + Runtime.getRuntime().availableProcessors();
        sb.append("# lingkungan: ").append(javaInfo).append('\n');
        sb.append(String.format(Locale.US, "# %d frame pemanasan + median dari %d putaran x %d frame per konfigurasi%n", WARMUP, RUNS, FRAMES));

        Object[][] cfg = {
                {"Scene 1 - Bresenham (aliased)", 1, 0, 0, BlendMode.ALPHA_BLEND, Connectivity.FOUR},
                {"Scene 1 - Xiaolin Wu", 1, 1, 0, BlendMode.ALPHA_BLEND, Connectivity.FOUR},
                {"Scene 1 - SSAA 2x2", 1, 2, 0, BlendMode.ALPHA_BLEND, Connectivity.FOUR},
                {"Scene 2 - Region fill 4-conn", 2, 0, 0, BlendMode.ALPHA_BLEND, Connectivity.FOUR},
                {"Scene 2 - Region fill 8-conn", 2, 0, 0, BlendMode.ALPHA_BLEND, Connectivity.EIGHT},
                {"Scene 3 - Scan-line polygon (3 bentuk)", 3, 0, 0, BlendMode.ALPHA_BLEND, Connectivity.FOUR},
                {"Scene 4 - Sprite ALPHA_BLEND", 4, 0, 0, BlendMode.ALPHA_BLEND, Connectivity.FOUR},
                {"Scene 4 - Sprite XOR", 4, 0, 0, BlendMode.XOR, Connectivity.FOUR},
                {"Scene 4 - Sprite REPLACE", 4, 0, 0, BlendMode.REPLACE, Connectivity.FOUR},
                {"Scene 4 + filter Invert", 4, 0, 1, BlendMode.ALPHA_BLEND, Connectivity.FOUR},
                {"Scene 4 + filter Grayscale", 4, 0, 2, BlendMode.ALPHA_BLEND, Connectivity.FOUR},
                {"Scene 4 + FlipH", 4, 0, 3, BlendMode.ALPHA_BLEND, Connectivity.FOUR},
                {"Scene 5 - Seluruh algoritma", 5, 0, 0, BlendMode.ALPHA_BLEND, Connectivity.FOUR},
                {"Scene 6 - Perbandingan AA", 6, 0, 0, BlendMode.ALPHA_BLEND, Connectivity.FOUR},
        };
        System.out.println("=== BENCHMARK RasterDisplaySuite ===");
        for (Object[] c : cfg) {
            SceneRenderer s = new SceneRenderer();
            s.activeScene = (Integer) c[1];
            s.aaMode = (Integer) c[2];
            s.manipMode = (Integer) c[3];
            s.blendMode = (BlendMode) c[4];
            s.connectivity = (Connectivity) c[5];
            double ms = measure(s, canvas);
            String line = String.format(Locale.US, "%s | %.4f | %.0f", c[0], ms, 1000.0 / ms);
            System.out.println(line);
            sb.append(line).append('\n');
        }
        try (PrintWriter w = new PrintWriter(out, StandardCharsets.UTF_8)) { w.print(sb); }
        System.out.println("Disimpan: " + out.getAbsolutePath());
    }
}
