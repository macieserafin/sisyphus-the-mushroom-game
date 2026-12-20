package ui;

import java.awt.*;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.PathIterator;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

final class SkillTreeArt {
    static final int P = UiSkin.P;
    static final int GROUND = 40;
    static final int BULB = 21;

    enum Bulb { LEARNED, READY, OPEN, LOCKED, SEALED }

    record Dot(int x, int y) {
    }

    record Strand(List<Dot> core, List<List<Dot>> hairs) {
    }

    private record BulbColors(int light, int mid, int dark, int inner, int innerLight) {
    }

    private static final Map<Bulb, BulbColors> COLORS = Map.of(
            Bulb.LEARNED, new BulbColors(0xFFE7A0, 0xE8B048, 0x8E5A20, 0x3A2416, 0x5A3A1E),
            Bulb.READY, new BulbColors(0xC8F4E0, 0x5CC0A4, 0x2A6A62, 0x14282C, 0x1E3C40),
            Bulb.OPEN, new BulbColors(0xB89878, 0x866A54, 0x4C3A34, 0x1C1518, 0x2A2022),
            Bulb.LOCKED, new BulbColors(0x6A5A58, 0x4A3E40, 0x2E2629, 0x161114, 0x1F181B),
            Bulb.SEALED, new BulbColors(0x4A4450, 0x363240, 0x24212C, 0x17151E, 0x1E1B27));

    private static final Map<String, BufferedImage> GLOWS = new HashMap<>();
    private static final Map<Bulb, BufferedImage> BULBS = new HashMap<>();
    private static BufferedImage background;
    private static BufferedImage mushroom;

    private SkillTreeArt() {
    }

    static void draw(Graphics2D g, BufferedImage image, int x, int y) {
        g.drawImage(image, x, y, image.getWidth() * P, image.getHeight() * P, null);
    }

    static BufferedImage background(int width, int height) {
        int w = (width + P - 1) / P, h = (height + P - 1) / P;
        if (background == null || background.getWidth() != w || background.getHeight() != h) {
            background = buildBackground(w, h);
        }
        return background;
    }

    private static BufferedImage buildBackground(int w, int h) {
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(1907);
        int[] surface = new int[w];
        for (int x = 0; x < w; x++) {
            surface[x] = GROUND + (int) Math.round(Math.sin(x * 0.09) * 1.4 + Math.sin(x * 0.23 + 2) * 0.8);
        }
        int[] sky = {0x0D1520, 0x111D29, 0x162733, 0x1C323C, 0x234044};
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (y < surface[x]) {
                    double glow = 1 - Math.min(1, Math.hypot((x - w / 2.0) / 95, (y - GROUND) / 46.0));
                    image.setRGB(x, y, sky[band(y / (double) GROUND * 2.2 + glow * 2.6, x, y, sky.length)]);
                } else {
                    image.setRGB(x, y, soil(x, y, w, h, surface[x]));
                }
            }
        }
        for (int i = 0; i < 26; i++) {
            put(image, random.nextInt(w), random.nextInt(18), i % 4 == 0 ? 0x8FB0A8 : 0x43606A);
        }
        int[] trees = {6, 21, 37, 55, 74, 182, 201, 219, 236, 250};
        for (int tree : trees) {
            int half = 1 + random.nextInt(3), color = half > 2 ? 0x0B1219 : 0x101B23;
            for (int y = 0; y < surface[Math.min(w - 1, tree)]; y++) {
                int lean = (int) Math.round(Math.sin(y * 0.12 + tree) * 1.2);
                int flare = y > GROUND - 5 ? y - GROUND + 6 : 0;
                for (int x = tree - half - flare / 2; x <= tree + half + flare / 2; x++) {
                    put(image, x + lean, y, color);
                }
            }
        }
        for (int i = 0; i < 46; i++) {
            stone(image, random.nextInt(w), GROUND + 14 + random.nextInt(Math.max(1, h - GROUND - 16)), 1 + random.nextInt(4), random);
        }
        for (int i = 0; i < 22; i++) {
            rootlet(image, random.nextInt(w), surface, random);
        }
        for (int x = 0; x < w; x++) {
            int top = surface[x];
            put(image, x, top, 0x4E7048);
            put(image, x, top + 1, 0x34523A);
            put(image, x, top + 2, hash(x, 3) % 3 == 0 ? 0x34523A : 0x243A2C);
            if (hash(x, 9) % 3 != 0) {
                put(image, x, top - 1, 0x5E8250);
            }
            if (hash(x, 11) % 7 == 0) {
                put(image, x, top - 2, 0x6E9458);
            }
        }
        for (int side : new int[]{30, 47, 88, 171, 206, 229}) {
            if (side < w) {
                sprout(image, side, surface[side] - 1, hash(side, 5) % 2 == 0);
            }
        }
        return image;
    }

    private static int soil(int x, int y, int w, int h, int top) {
        int[] earth = {0x0E0B11, 0x140F14, 0x1B1418, 0x23191B, 0x2C1F1E, 0x35261F};
        double depth = (y - top) / (double) (h - top);
        double side = Math.abs(x - w / 2.0) / (w / 2.0);
        double layer = Math.sin(y * 0.21 + Math.sin(x * 0.05) * 2.2) * 0.35;
        double value = 4.6 - depth * 3.4 - side * side * 1.5 + layer;
        int color = earth[band(value, x, y, earth.length)];
        int grain = hash(x, y) % 97;
        if (grain == 0) {
            return shade(color, 1.5);
        }
        return grain < 4 ? shade(color, 0.72) : color;
    }

    private static int band(double value, int x, int y, int count) {
        int[] bayer = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
        double threshold = (bayer[(y & 3) * 4 + (x & 3)] + 0.5) / 16 * 0.6 + 0.2;
        int index = (int) Math.floor(value);
        if (value - index > threshold) {
            index++;
        }
        return Math.max(0, Math.min(count - 1, index));
    }

    private static void stone(BufferedImage image, int cx, int cy, int radius, Random random) {
        double wide = radius * (1.1 + random.nextDouble() * 0.7);
        for (int y = -radius; y <= radius; y++) {
            for (int x = (int) -wide; x <= wide; x++) {
                if (x * x / (wide * wide + 0.5) + y * y / (radius * radius + 0.5) > 1) {
                    continue;
                }
                int color = y < -radius / 3 ? 0x40363A : y > radius / 3 ? 0x1D171B : 0x2D2529;
                put(image, cx + x, cy + y, color);
            }
        }
    }

    private static void rootlet(BufferedImage image, int x, int[] surface, Random random) {
        double at = x;
        int length = 6 + random.nextInt(16);
        for (int i = 0; i < length; i++) {
            int col = Math.max(0, Math.min(surface.length - 1, (int) Math.round(at)));
            put(image, col, surface[col] + 3 + i, i < length / 2 ? 0x4A3528 : 0x382822);
            at += (random.nextDouble() - 0.5) * 1.6;
        }
    }

    private static void sprout(BufferedImage image, int x, int y, boolean red) {
        int cap = red ? 0x8A2C28 : 0x7A6248, light = red ? 0xB44438 : 0xA08460;
        put(image, x, y, 0xB8A582);
        put(image, x, y - 1, 0xD8C8A0);
        for (int i = -2; i <= 2; i++) {
            put(image, x + i, y - 2, cap);
        }
        for (int i = -1; i <= 1; i++) {
            put(image, x + i, y - 3, light);
        }
    }

    static BufferedImage mushroom() {
        if (mushroom != null) {
            return mushroom;
        }
        int w = 55, h = 38, middle = w / 2, rim = 20;
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] stem = {0x7E6C58, 0xA8957A, 0xCDBB98, 0xE8DBBC};
        for (int y = rim - 2; y < h; y++) {
            double half = 4.5 + Math.pow((y - rim) / 17.0, 2) * 3.4;
            for (int x = (int) Math.ceil(-half); x <= half; x++) {
                double light = 2.6 - Math.abs(x + 1.2) / half * 2.2 - (y < rim + 4 ? 1.1 : 0);
                putSolid(image, middle + x, y, stem[band(light, x + 50, y, stem.length)]);
            }
        }
        int[] cap = {0x4A1014, 0x701A1C, 0x982824, 0xBE3A30, 0xDC5C48};
        for (int y = 0; y <= rim; y++) {
            double rise = (rim - y) / (double) rim;
            double half = 26.5 * Math.sqrt(Math.max(0, 1 - rise * rise));
            for (int x = (int) Math.ceil(-half); x <= half; x++) {
                double light = 1.2 + rise * 3.1 - Math.pow(Math.abs(x + 5) / 27.0, 2) * 2.4;
                putSolid(image, middle + x, y, cap[band(light, x + 50, y, cap.length)]);
            }
        }
        for (int x = -22; x <= 22; x++) {
            putSolid(image, middle + x, rim + 1, Math.abs(x) % 3 == 0 ? 0x6A5848 : 0xA8957A);
            if (Math.abs(x) < 18) {
                putSolid(image, middle + x, rim + 2, Math.abs(x) % 3 == 0 ? 0x4C3E36 : 0x7E6C58);
            }
        }
        int[][] spots = {{-9, 6, 3}, {4, 4, 2}, {13, 10, 3}, {-18, 14, 2}, {-2, 13, 3}, {21, 16, 1}, {7, 16, 1}};
        for (int[] spot : spots) {
            for (int y = -spot[2]; y <= spot[2]; y++) {
                for (int x = -spot[2] - 1; x <= spot[2] + 1; x++) {
                    double span = spot[2] + 0.6;
                    if (x * x / (span * span * 1.4) + y * y / (span * span) < 1) {
                        putSolid(image, middle + spot[0] + x, spot[1] + y, y > spot[2] / 3 ? 0xB8A582 : 0xF0E4C4);
                    }
                }
            }
        }
        outline(image, 0x1A0B0E);
        mushroom = image;
        return image;
    }

    static BufferedImage bulb(Bulb state) {
        return BULBS.computeIfAbsent(state, SkillTreeArt::buildBulb);
    }

    private static BufferedImage buildBulb(Bulb state) {
        BulbColors colors = COLORS.get(state);
        BufferedImage image = new BufferedImage(BULB, BULB, BufferedImage.TYPE_INT_ARGB);
        double middle = (BULB - 1) / 2.0;
        for (int y = 0; y < BULB; y++) {
            for (int x = 0; x < BULB; x++) {
                double dx = x - middle, dy = y - middle, distance = Math.hypot(dx, dy);
                double edge = BULB / 2.0 - distance;
                if (edge <= 0.2) {
                    continue;
                }
                int color;
                if (edge < 1.2) {
                    color = 0x0C080A;
                } else if (edge < 3.2) {
                    double tilt = (-dx * 0.5 - dy) / Math.max(1, distance);
                    color = tilt > 0.45 ? colors.light() : tilt > -0.4 ? colors.mid() : colors.dark();
                } else if (edge < 4.2) {
                    color = 0x0C080A;
                } else {
                    color = dy > 2 && distance < 6.2 ? colors.innerLight() : colors.inner();
                }
                image.setRGB(x, y, 0xFF000000 | color);
            }
        }
        if (state == Bulb.SEALED) {
            for (int i = 0; i < 3; i++) {
                for (int x = -8 + i; x <= 8 - i; x++) {
                    int y = (int) Math.round(middle - 5 + i * 5 + Math.sin(x * 0.45 + i * 2) * 1.6);
                    if (Math.hypot(x, y - middle) < 8.5) {
                        image.setRGB((int) middle + x, y, 0xFF000000 | (x % 4 == 0 ? 0x6A6478 : 0x4A4456));
                    }
                }
            }
        }
        return image;
    }

    static BufferedImage glow(Color color, int radius) {
        return GLOWS.computeIfAbsent(color.getRGB() + ":" + radius, key -> {
            int size = radius * 2 + 1;
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    double near = 1 - Math.hypot(x - radius, y - radius) / radius;
                    if (near <= 0) {
                        continue;
                    }
                    int level = band(near * near * 9, x, y, 9);
                    image.setRGB(x, y, (level * 20) << 24 | color.getRGB() & 0xFFFFFF);
                }
            }
            return image;
        });
    }

    static Strand strand(int x1, int y1, int x2, int y2, int seed) {
        Random random = new Random(seed * 7919L + 17);
        double drop = Math.max(8, y2 - y1);
        CubicCurve2D curve = new CubicCurve2D.Double(x1, y1, x1 + (random.nextDouble() - 0.5) * 8, y1 + drop * 0.62,
                x2 + (random.nextDouble() - 0.5) * 10, y2 - drop * 0.7, x2, y2);
        List<Dot> core = new ArrayList<>();
        double[] point = new double[6];
        double lastX = x1, lastY = y1;
        double phase = random.nextDouble() * 6;
        for (PathIterator it = curve.getPathIterator(null, 0.2); !it.isDone(); it.next()) {
            if (it.currentSegment(point) == PathIterator.SEG_LINETO) {
                int steps = (int) Math.ceil(Math.max(Math.abs(point[0] - lastX), Math.abs(point[1] - lastY)));
                for (int i = 1; i <= steps; i++) {
                    double x = lastX + (point[0] - lastX) * i / steps, y = lastY + (point[1] - lastY) * i / steps;
                    double sway = Math.sin(core.size() * 0.19 + phase) * Math.min(1.3, core.size() * 0.08);
                    Dot dot = new Dot((int) Math.round(x + sway * 0.5), (int) Math.round(y + sway));
                    if (core.isEmpty() || !core.getLast().equals(dot)) {
                        core.add(dot);
                    }
                }
            }
            lastX = point[0];
            lastY = point[1];
        }
        List<List<Dot>> hairs = new ArrayList<>();
        for (int at = 5; at < core.size() - 6; at += 6 + random.nextInt(6)) {
            double x = core.get(at).x(), y = core.get(at).y();
            double angle = Math.PI / 2 + (random.nextBoolean() ? 1 : -1) * (0.4 + random.nextDouble());
            List<Dot> hair = new ArrayList<>();
            int length = 4 + random.nextInt(9);
            for (int i = 0; i < length; i++) {
                angle += (random.nextDouble() - 0.5) * 0.7;
                x += Math.cos(angle);
                y += Math.sin(angle) * 0.8;
                hair.add(new Dot((int) Math.round(x), (int) Math.round(y)));
            }
            hairs.add(hair);
        }
        return new Strand(core, hairs);
    }

    private static void outline(BufferedImage image, int color) {
        int w = image.getWidth(), h = image.getHeight();
        boolean[] solid = new boolean[w * h];
        for (int i = 0; i < solid.length; i++) {
            solid[i] = image.getRGB(i % w, i / w) >>> 24 != 0;
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if (solid[i] && (x == 0 || x == w - 1 || y == 0 || !solid[i - 1] || !solid[i + 1] || !solid[i - w])) {
                    image.setRGB(x, y, 0xFF000000 | color);
                }
            }
        }
    }

    private static void put(BufferedImage image, int x, int y, int color) {
        if (x >= 0 && y >= 0 && x < image.getWidth() && y < image.getHeight()) {
            image.setRGB(x, y, color);
        }
    }

    private static void putSolid(BufferedImage image, int x, int y, int color) {
        put(image, x, y, 0xFF000000 | color);
    }

    private static int shade(int color, double factor) {
        int r = (int) Math.min(255, (color >> 16 & 255) * factor);
        int g = (int) Math.min(255, (color >> 8 & 255) * factor);
        int b = (int) Math.min(255, (color & 255) * factor);
        return r << 16 | g << 8 | b;
    }

    private static int hash(int x, int y) {
        int h = x * 73856093 ^ y * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return h & 0x7fffffff;
    }
}
