package com.grafkom.raster;

import java.util.HashMap;
import java.util.Map;

/** Font bitmap 3x5 mini untuk memberi label pada kanvas raster (tanpa library font). */
public class PixelFont {
    private static final Map<Character, String> G = new HashMap<>();
    static {
        G.put('A', "010101111101101"); G.put('B', "110101110101110"); G.put('C', "011100100100011");
        G.put('E', "111100110100111"); G.put('H', "101101111101101"); G.put('M', "101111111101101");
        G.put('N', "110101101101101"); G.put('O', "010101101101010"); G.put('R', "110101110101101"); G.put('S', "011100010001110");
        G.put('U', "101101101101111"); G.put('W', "101101111111101"); G.put('4', "101101111001001");
        G.put('8', "111101111101111"); G.put('-', "000000111000000"); G.put(' ', "000000000000000");
    }

    public static void drawText(PixmapBuffer buf, int x, int y, String text, int color) {
        int cx = x;
        for (char ch : text.toUpperCase().toCharArray()) {
            String g = G.getOrDefault(ch, G.get(' '));
            for (int i = 0; i < 15; i++) {
                if (g.charAt(i) == '1') buf.setPixel(cx + (i % 3), y + (i / 3), color);
            }
            cx += 4;
        }
    }
}
