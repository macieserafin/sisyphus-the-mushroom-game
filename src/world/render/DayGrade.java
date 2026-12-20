package world.render;

import java.awt.image.BufferedImage;
import java.util.IdentityHashMap;
import java.util.Map;

public final class DayGrade {
    public static final int LEVELS = 16;

    private final Map<BufferedImage, BufferedImage[]> cache = new IdentityHashMap<>();
    private float saturation;
    private float contrast;
    private float warmth;
    private float split;

    public void configure(float saturation, float contrast, float warmth, float split) {
        if (saturation != this.saturation || contrast != this.contrast || warmth != this.warmth || split != this.split) {
            this.saturation = saturation;
            this.contrast = contrast;
            this.warmth = warmth;
            this.split = split;
            cache.clear();
        }
    }

    public static int level(float strength) {
        return Math.max(0, Math.min(LEVELS, Math.round(strength * LEVELS)));
    }

    public BufferedImage apply(BufferedImage source, int level) {
        if (source == null || level <= 0) {
            return source;
        }
        BufferedImage[] levels = cache.computeIfAbsent(source, s -> new BufferedImage[LEVELS + 1]);
        BufferedImage graded = levels[level];
        if (graded == null) {
            graded = grade(source, level / (float) LEVELS);
            levels[level] = graded;
        }
        return graded;
    }

    public void clear() {
        cache.clear();
    }

    private BufferedImage grade(BufferedImage source, float k) {
        int w = source.getWidth();
        int h = source.getHeight();
        int[] pixels = source.getRGB(0, 0, w, h, null, 0, w);
        float sat = 1 + saturation * k;
        float con = 1 + contrast * k;
        float warmR = 1 + warmth * k;
        float warmG = 1 + warmth * 0.35f * k;
        float coolB = 1 - warmth * 0.9f * k;
        for (int i = 0; i < pixels.length; i++) {
            int argb = pixels[i];
            int a = argb >>> 24;
            if (a == 0) {
                continue;
            }
            float r = (argb >> 16 & 255) / 255f;
            float g = (argb >> 8 & 255) / 255f;
            float b = (argb & 255) / 255f;
            float luma = 0.2126f * r + 0.7152f * g + 0.0722f * b;
            r = luma + (r - luma) * sat;
            g = luma + (g - luma) * sat;
            b = luma + (b - luma) * sat;
            r = 0.42f + (r - 0.42f) * con;
            g = 0.42f + (g - 0.42f) * con;
            b = 0.42f + (b - 0.42f) * con;
            r *= warmR;
            g *= warmG;
            b *= coolB;
            float tone = (luma - 0.45f) * split * k;
            r += tone * 0.4f;
            g -= tone * 0.1f;
            b -= tone * 0.19f;
            pixels[i] = a << 24 | channel(r) << 16 | channel(g) << 8 | channel(b);
        }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, w, h, pixels, 0, w);
        return out;
    }

    private static int channel(float v) {
        return Math.max(0, Math.min(255, Math.round(v * 255)));
    }
}
