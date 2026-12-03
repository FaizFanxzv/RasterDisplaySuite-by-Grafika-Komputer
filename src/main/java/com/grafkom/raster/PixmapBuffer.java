package com.grafkom.raster;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/**
 * Kanvas memori RGBA 2D (pixmap) dengan format ARGB 32-bit per piksel.
 * INDIKATOR 1: manipulasi pixmap (warna dan spasial).
 * INDIKATOR 2: kombinasi pixmap (operasi bitwise dan alpha blending).
 */
public class PixmapBuffer {
    public enum BlendMode {
        REPLACE, XOR, AND, OR, ALPHA_BLEND
    }

    private final int width;
    private final int height;
    private final int[] pixels; // Format ARGB 32-bit per piksel
    private ByteBuffer rgbaCache; // dipakai ulang agar tidak membuat buffer baru tiap frame

    public PixmapBuffer(int width, int height) {
        this.width = width;
        this.height = height;
        this.pixels = new int[width * height];
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }

    /** Alamat linear Row-Major: (y * Width + x). Dikalikan BytesPerPixel bila dipakai pada ByteBuffer. */
    public int linearIndex(int x, int y) { return y * width + x; }

    public void clear(int argbColor) {
        Arrays.fill(pixels, argbColor);
    }

    public void setPixel(int x, int y, int argbColor) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            pixels[y * width + x] = argbColor;
        }
    }

    public int getPixel(int x, int y) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            return pixels[y * width + x];
        }
        return 0xFF000000;
    }

    /** Salinan penuh pixmap (dipakai untuk membandingkan sebelum/sesudah operasi). */
    public PixmapBuffer copy() {
        PixmapBuffer c = new PixmapBuffer(width, height);
        System.arraycopy(pixels, 0, c.pixels, 0, pixels.length);
        return c;
    }

    public boolean sameContent(PixmapBuffer other) {
        return width == other.width && height == other.height && Arrays.equals(pixels, other.pixels);
    }

    // ------------------------------------------------------------------
    // INDIKATOR 1: Manipulasi Pixmap (Inversi, Grayscale, Pencerminan, Rotasi, Kecerahan)
    // ------------------------------------------------------------------
    public void applyInvertFilter() {
        for (int i = 0; i < pixels.length; i++) {
            int a = (pixels[i] >>> 24) & 0xFF;
            int r = 255 - ((pixels[i] >>> 16) & 0xFF);
            int g = 255 - ((pixels[i] >>> 8) & 0xFF);
            int b = 255 - (pixels[i] & 0xFF);
            pixels[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
    }

    public void applyGrayscaleFilter() {
        for (int i = 0; i < pixels.length; i++) {
            int a = (pixels[i] >>> 24) & 0xFF;
            int r = (pixels[i] >>> 16) & 0xFF;
            int g = (pixels[i] >>> 8) & 0xFF;
            int b = pixels[i] & 0xFF;
            int lum = (int) (0.299 * r + 0.587 * g + 0.114 * b);
            pixels[i] = (a << 24) | (lum << 16) | (lum << 8) | lum;
        }
    }

    public void adjustBrightness(int delta) {
        for (int i = 0; i < pixels.length; i++) {
            int a = (pixels[i] >>> 24) & 0xFF;
            int r = clamp(((pixels[i] >>> 16) & 0xFF) + delta);
            int g = clamp(((pixels[i] >>> 8) & 0xFF) + delta);
            int b = clamp((pixels[i] & 0xFF) + delta);
            pixels[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    public void flipHorizontal() {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width / 2; x++) {
                int leftIdx = y * width + x;
                int rightIdx = y * width + (width - 1 - x);
                int temp = pixels[leftIdx];
                pixels[leftIdx] = pixels[rightIdx];
                pixels[rightIdx] = temp;
            }
        }
    }

    public void flipVertical() {
        for (int y = 0; y < height / 2; y++) {
            for (int x = 0; x < width; x++) {
                int topIdx = y * width + x;
                int botIdx = (height - 1 - y) * width + x;
                int temp = pixels[topIdx];
                pixels[topIdx] = pixels[botIdx];
                pixels[botIdx] = temp;
            }
        }
    }

    /** Rotasi 180 derajat di tempat: piksel (x, y) berpindah ke (W-1-x, H-1-y). */
    public void rotate180() {
        for (int i = 0, j = pixels.length - 1; i < j; i++, j--) {
            int temp = pixels[i];
            pixels[i] = pixels[j];
            pixels[j] = temp;
        }
    }

    // ------------------------------------------------------------------
    // INDIKATOR 2: Kombinasi Pixmaps (Bitwise ROP & Alpha Blending)
    // ------------------------------------------------------------------
    public void compositeFrom(PixmapBuffer src, int dstX, int dstY, BlendMode mode) {
        for (int sy = 0; sy < src.getHeight(); sy++) {
            for (int sx = 0; sx < src.getWidth(); sx++) {
                int tx = dstX + sx;
                int ty = dstY + sy;
                if (tx < 0 || tx >= width || ty < 0 || ty >= height) continue;
                int sCol = src.getPixel(sx, sy);
                int dCol = getPixel(tx, ty);
                int outCol;
                switch (mode) {
                    case XOR:
                        outCol = 0xFF000000 | ((sCol ^ dCol) & 0x00FFFFFF);
                        break;
                    case AND:
                        outCol = 0xFF000000 | ((sCol & dCol) & 0x00FFFFFF);
                        break;
                    case OR:
                        outCol = 0xFF000000 | ((sCol | dCol) & 0x00FFFFFF);
                        break;
                    case ALPHA_BLEND:
                        float alpha = ((sCol >>> 24) & 0xFF) / 255.0f;
                        int sr = (sCol >>> 16) & 0xFF, sg = (sCol >>> 8) & 0xFF, sb = sCol & 0xFF;
                        int dr = (dCol >>> 16) & 0xFF, dg = (dCol >>> 8) & 0xFF, db = dCol & 0xFF;
                        int r = (int) (alpha * sr + (1.0f - alpha) * dr);
                        int g = (int) (alpha * sg + (1.0f - alpha) * dg);
                        int b = (int) (alpha * sb + (1.0f - alpha) * db);
                        outCol = (0xFF << 24) | (r << 16) | (g << 8) | b;
                        break;
                    case REPLACE:
                    default:
                        outCol = sCol;
                        break;
                }
                setPixel(tx, ty, outCol);
            }
        }
    }

    /** Menyalin sub-area src ke posisi (dstX, dstY) tanpa blending (BitBlt murni). */
    public void copyRegionFrom(PixmapBuffer src, int sx, int sy, int w, int h, int dstX, int dstY) {
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int tx = dstX + i, ty = dstY + j;
                if (tx < 0 || tx >= width || ty < 0 || ty >= height) continue;
                pixels[ty * width + tx] = src.getPixel(sx + i, sy + j);
            }
        }
    }

    // ------------------------------------------------------------------
    // Konversi ke ByteBuffer RGBA untuk diunggah ke GPU OpenGL
    // ------------------------------------------------------------------
    public ByteBuffer toRGBAByteBuffer() {
        if (rgbaCache == null) {
            rgbaCache = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder());
        }
        ByteBuffer buf = rgbaCache;
        buf.clear();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int c = pixels[y * width + x];
                buf.put((byte) ((c >>> 16) & 0xFF)); // R
                buf.put((byte) ((c >>> 8) & 0xFF));  // G
                buf.put((byte) (c & 0xFF));          // B
                buf.put((byte) ((c >>> 24) & 0xFF)); // A
            }
        }
        buf.flip();
        return buf;
    }

    public static int packARGB(int a, int r, int g, int b) {
        return ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }
}
