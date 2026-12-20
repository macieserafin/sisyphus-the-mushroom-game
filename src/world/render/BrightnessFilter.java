package world.render;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.stream.IntStream;

public final class BrightnessFilter {
    private final int[] curve = new int[256];
    private int percent = 100;

    public void apply(BufferedImage image, int brightness) {
        if (brightness == 100) return;
        if (brightness != percent) {
            percent = brightness;
            for (int i = 0; i < curve.length; i++) {
                curve[i] = (int) Math.round(255 * Math.pow(i / 255.0, 100.0 / brightness));
            }
        }
        int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        int width = image.getWidth();
        IntStream.range(0, image.getHeight()).parallel().forEach(row -> {
            for (int i = row * width, end = i + width; i < end; i++) {
                int rgb = pixels[i];
                pixels[i] = curve[rgb >> 16 & 255] << 16 | curve[rgb >> 8 & 255] << 8 | curve[rgb & 255];
            }
        });
    }
}
