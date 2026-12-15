package dev.spectre;

import net.minecraft.client.gui.GuiGraphics;

/** Pixel-art hooded phantom, drawn with plain rectangles (no texture needed). */
public final class Logo {
    private static final String[] SHAPE = {
            "......#......",
            "....#####....",
            "...#######...",
            "..#########..",
            "..###...###..",
            ".###.....###.",
            ".###.#.#.###.",
            ".###.....###.",
            ".####...####.",
            "..#########..",
            "..#########..",
            ".###########.",
            ".##.##.##.##.",
            ".#...#..#...#",
    };
    public static final int W = 13, H = SHAPE.length;

    private Logo() {}

    private static boolean body(int c, int r) {
        return r >= 0 && r < H && c >= 0 && c < W && SHAPE[r].charAt(c) == '#';
    }

    /** body = main color, outline = 1px edge so a dark logo stays readable, eyes = the two dots. */
    public static void draw(GuiGraphics g, int x, int y, int scale, int body, int outline, int eyes) {
        for (int r = -1; r <= H; r++) {
            for (int c = -1; c <= W; c++) {
                int px = x + c * scale, py = y + r * scale;
                if (body(c, r)) {
                    boolean eye = r == 6 && (c == 5 || c == 7);
                    g.fill(px, py, px + scale, py + scale, eye ? eyes : body);
                } else if (body(c - 1, r) || body(c + 1, r) || body(c, r - 1) || body(c, r + 1)) {
                    g.fill(px, py, px + scale, py + scale, outline);
                }
            }
        }
    }
}
