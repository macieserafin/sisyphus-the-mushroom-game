package world.render;

import java.awt.*;
import java.awt.image.BufferedImage;

final class DayEffects {
    static final Color HAZE_MORNING = new Color(0xE6E2CF);
    static final Color HAZE_AFTERNOON = new Color(0xF4C779);
    static final Color SUN_MORNING = new Color(0xFFE3AE);
    static final Color SUN_AFTERNOON = new Color(0xFFA845);
    static final Color RAY = new Color(0xFFE9B0);
    static final Color LEAF_SHADE = new Color(0x0C2730);
    static final Color SUN_SPOT = new Color(0xFFE29A);
    static final Color SUN_SHADOW = new Color(0x132536);

    private static final int RAY_PERIOD = 160;
    private static final int RAY_PERIOD_WIDE = 236;
    private static final int DAPPLE = 128;

    record Look(float morning, float afternoon, float side) {
        float lowSun() {
            return Math.max(morning, afternoon);
        }
    }

    private final int width;
    private final int height;
    private final BufferedImage rays;
    private final BufferedImage raysWide;
    private final BufferedImage leafShade;
    private final BufferedImage sunSpots;
    private final BufferedImage shadowLayer;

    private int rayOffset;
    private int rayWideOffset;
    private boolean rayMirror;
    private float rayAlpha;
    private float rayWideAlpha;

    DayEffects(int width, int height) {
        this.width = width;
        this.height = height;
        rays = makeRays(RAY_PERIOD, height, new float[][]{{30, 14, 0.9f}, {104, 22, 0.6f}});
        raysWide = makeRays(RAY_PERIOD_WIDE, height, new float[][]{{50, 34, 0.55f}, {170, 18, 0.7f}});
        leafShade = makeDapple(true);
        sunSpots = makeDapple(false);
        shadowLayer = new BufferedImage(width / 2, height / 2, BufferedImage.TYPE_INT_ARGB_PRE);
    }

    static Look look(long ticks) {
        double hour = Math.floorMod(ticks, 86400) / 3600.0;
        float morning = (float) smooth((12 - hour) / 3.5);
        float afternoon = (float) smooth((hour - 12.5) / 4.5);
        if (hour < 4 || hour > 22) {
            morning = 0;
            afternoon = 0;
        }
        float side = (float) Math.max(-1, Math.min(1, (hour - 12.5) / 3.5));
        return new Look(morning, afternoon, side);
    }

    static Color blend(Color a, Color b, float t) {
        return new Color(Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    void drawSun(Graphics2D g, Color base, float alpha, float shadeAlpha, Color shade, Look look) {
        Color sun = look.side() < 0 ? blend(base, SUN_MORNING, look.morning()) : blend(base, SUN_AFTERNOON, look.afternoon() * 0.6f);
        float x = width * (float) Math.max(0, Math.min(1, 0.5 - look.side() * 0.5));
        g.setComposite(AlphaComposite.SrcOver);
        g.setPaint(new GradientPaint(x, 0, alpha(sun, alpha), width - x, height, alpha(shade, shadeAlpha)));
        g.fillRect(0, 0, width, height);
    }

    void drawRays(Graphics2D g, int cameraX, int div, int tick, float alpha, Look look) {
        rayMirror = look.side() < 0;
        float pulse = (float) (0.82 + 0.18 * Math.sin(tick * 0.011));
        float pulseWide = (float) (0.8 + 0.2 * Math.sin(tick * 0.007 + 2.1));
        rayAlpha = alpha * pulse;
        rayWideAlpha = alpha * 0.8f * pulseWide;
        rayOffset = Math.floorMod((int) Math.round(tick * 0.035 - cameraX * 0.3 / div), RAY_PERIOD);
        rayWideOffset = Math.floorMod((int) Math.round(-tick * 0.022 - cameraX * 0.22 / div), RAY_PERIOD_WIDE);
        drawTiled(g, raysWide, rayWideOffset, rayWideAlpha);
        drawTiled(g, rays, rayOffset, rayAlpha);
    }

    float beamAt(int layerX, int layerY) {
        if (rayAlpha <= 0 || layerY < 0 || layerY >= height) {
            return 0;
        }
        return rayAlpha * sample(rays, layerX, layerY, rayOffset) + rayWideAlpha * sample(raysWide, layerX, layerY, rayWideOffset);
    }

    void clearRays() {
        rayAlpha = 0;
        rayWideAlpha = 0;
    }

    private float sample(BufferedImage sprite, int x, int y, int offset) {
        int period = sprite.getWidth();
        int u = Math.floorMod(x - offset, period);
        if (rayMirror) {
            u = period - 1 - u;
        }
        return (sprite.getRGB(u, y) >>> 24) / 255f;
    }

    private void drawTiled(Graphics2D g, BufferedImage sprite, int offset, float alpha) {
        if (alpha <= 0.002f) {
            return;
        }
        int period = sprite.getWidth();
        g.setComposite(AlphaComposite.SrcOver.derive(Math.min(1f, alpha)));
        for (int x = offset - period; x < width; x += period) {
            if (rayMirror) {
                g.drawImage(sprite, x + period, 0, x, height, 0, 0, period, height, null);
            } else {
                g.drawImage(sprite, x, 0, null);
            }
        }
    }

    void drawDapple(Graphics2D g, boolean[] shadedByTile, int[][] ground, int cols, int rows,
                    int cameraX, int cameraY, int tileSize, int div, int tick, float shadeAlpha, float spotAlpha) {
        int size = tileSize / div;
        int startCol = Math.max(0, cameraX / tileSize - 1);
        int startRow = Math.max(0, cameraY / tileSize - 1);
        int endCol = Math.min(cols - 1, startCol + width * div / tileSize + 2);
        int endRow = Math.min(rows - 1, startRow + height * div / tileSize + 2);
        int swayX = (int) Math.round(2.5 * Math.sin(tick * 0.013));
        int swayY = (int) Math.round(1.5 * Math.sin(tick * 0.009 + 1.1));
        for (int pass = 0; pass < 2; pass++) {
            BufferedImage sprite = pass == 0 ? leafShade : sunSpots;
            float alpha = pass == 0 ? shadeAlpha : spotAlpha;
            if (alpha <= 0.002f) {
                continue;
            }
            g.setComposite(AlphaComposite.SrcOver.derive(Math.min(1f, alpha)));
            int sx = pass == 0 ? swayX : -swayX;
            int sy = pass == 0 ? swayY : -swayY;
            for (int row = startRow; row <= endRow; row++) {
                for (int col = startCol; col <= endCol; col++) {
                    if (!shadedByTile[ground[col][row]]) {
                        continue;
                    }
                    int wx = col * size;
                    int wy = row * size;
                    int u = Math.floorMod(wx + sx, DAPPLE);
                    int v = Math.floorMod(wy + sy, DAPPLE);
                    int dx = (col * tileSize - cameraX) / div;
                    int dy = (row * tileSize - cameraY) / div;
                    g.drawImage(sprite, dx, dy, dx + size, dy + size, u, v, u + size, v + size, null);
                }
            }
        }
    }

    interface Occluders {
        boolean at(int col, int row);
    }

    void drawSunShadows(Graphics2D g, Occluders occluders, int cols, int rows, int cameraX, int cameraY,
                        int tileSize, int div, float alpha, Look look) {
        if (alpha <= 0.002f) {
            return;
        }
        double length = tileSize * (0.3 + 1.05 * look.lowSun()) / div;
        double dirX = look.side() * 0.85;
        double dirY = 0.55;
        double norm = Math.sqrt(dirX * dirX + dirY * dirY);
        int dx = (int) Math.round(dirX / norm * length);
        int dy = (int) Math.round(dirY / norm * length);
        int sdiv = div * 2;
        dx /= 2;
        dy /= 2;
        int size = tileSize / sdiv;
        int reach = (int) Math.ceil(length / (tileSize / (double) div)) + 1;
        int startCol = Math.max(0, cameraX / tileSize - 1 - reach);
        int startRow = Math.max(0, cameraY / tileSize - 1 - reach);
        int endCol = Math.min(cols - 1, cameraX / tileSize + width * div / tileSize + 2);
        int endRow = Math.min(rows - 1, cameraY / tileSize + height * div / tileSize + 2);

        Graphics2D s = shadowLayer.createGraphics();
        s.setComposite(AlphaComposite.Clear);
        s.fillRect(0, 0, shadowLayer.getWidth(), shadowLayer.getHeight());
        s.setComposite(AlphaComposite.Src);
        s.setColor(SUN_SHADOW);
        int[] px = new int[4];
        int[] py = new int[4];
        boolean any = false;
        for (int row = startRow; row <= endRow; row++) {
            for (int col = startCol; col <= endCol; col++) {
                if (!occluders.at(col, row)) {
                    continue;
                }
                any = true;
                int x = Math.floorDiv(col * tileSize - cameraX, sdiv);
                int y = Math.floorDiv(row * tileSize - cameraY, sdiv);
                s.fillRect(x + dx, y + dy, size, size);
                edge(s, px, py, x, y + size, x + size, y + size, dx, dy);
                edge(s, px, py, dx >= 0 ? x + size : x, y, dx >= 0 ? x + size : x, y + size, dx, dy);
            }
        }
        if (!any) {
            s.dispose();
            return;
        }
        s.setComposite(AlphaComposite.Clear);
        for (int row = startRow; row <= endRow; row++) {
            for (int col = startCol; col <= endCol; col++) {
                if (occluders.at(col, row)) {
                    s.fillRect(Math.floorDiv(col * tileSize - cameraX, sdiv), Math.floorDiv(row * tileSize - cameraY, sdiv), size, size);
                }
            }
        }
        s.dispose();
        g.setComposite(AlphaComposite.SrcOver.derive(Math.min(1f, alpha)));
        Object hint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(shadowLayer, 0, 0, width, height, null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                hint == null ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : hint);
    }

    private static void edge(Graphics2D s, int[] px, int[] py, int x1, int y1, int x2, int y2, int dx, int dy) {
        px[0] = x1;
        py[0] = y1;
        px[1] = x2;
        py[1] = y2;
        px[2] = x2 + dx;
        py[2] = y2 + dy;
        px[3] = x1 + dx;
        py[3] = y1 + dy;
        s.fillPolygon(px, py, 4);
    }

    private static Color alpha(Color c, float a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, Math.round(a * 255))));
    }

    private static BufferedImage makeRays(int period, int height, float[][] beams) {
        BufferedImage image = new BufferedImage(period, height, BufferedImage.TYPE_INT_ARGB);
        int rgb = RAY.getRGB() & 0xFFFFFF;
        for (int y = 0; y < height; y++) {
            double fade = 0.3 + 0.7 * (1 - y / (double) height);
            for (int x = 0; x < period; x++) {
                double u = Math.floorMod((int) Math.round(x - y * 0.55), period);
                double value = 0;
                for (float[] b : beams) {
                    double d = Math.abs(u - b[0]);
                    d = Math.min(d, period - d);
                    value += b[2] * Math.exp(-(d / b[1]) * (d / b[1]));
                }
                int alpha = (int) Math.round(255 * Math.min(1, value * fade));
                image.setRGB(x, y, alpha << 24 | rgb);
            }
        }
        return image;
    }

    private static BufferedImage makeDapple(boolean shade) {
        int size = DAPPLE * 2;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        int rgb = (shade ? LEAF_SHADE : SUN_SPOT).getRGB() & 0xFFFFFF;
        double k = 2 * Math.PI / DAPPLE;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double n = Math.sin(3 * k * x + 1.7 * Math.sin(2 * k * y))
                        + Math.sin(4 * k * y + 1.3 * Math.sin(3 * k * x + 0.5))
                        + 0.6 * Math.sin(5 * k * (x + y) + 0.8);
                double f = shade ? (n - 0.25) / 0.9 : (-1.45 - n) / 0.55;
                double a = smooth(f);
                image.setRGB(x, y, (int) Math.round(255 * a) << 24 | rgb);
            }
        }
        return image;
    }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }
}
