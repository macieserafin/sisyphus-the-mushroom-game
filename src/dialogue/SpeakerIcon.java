package dialogue;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

public final class SpeakerIcon {
    private static final String SIGN = "tiles/sign_obj.png";
    private static final String UNKNOWN = "portraits/unknown.png";
    private static final Map<String, Optional<BufferedImage>> CACHE = new HashMap<>();
    private static final Properties NAMES = names();

    private SpeakerIcon() {
    }

    public static BufferedImage of(DialogueSpeaker speaker) {
        if (speaker.portrait() != null) {
            return speaker.portrait();
        }
        if (speaker.name().isEmpty()) {
            return load(SIGN);
        }
        BufferedImage known = load(NAMES.getProperty(speaker.name(), UNKNOWN));
        return known != null ? known : load(UNKNOWN);
    }

    public static BufferedImage ofTile(String tile) {
        BufferedImage image = load("tiles/" + tile + ".png");
        return image != null && image.getWidth() == image.getHeight() ? image : load(SIGN);
    }

    private static Properties names() {
        Properties names = new Properties();
        try (InputStream in = SpeakerIcon.class.getClassLoader().getResourceAsStream("portraits/speakers.properties")) {
            if (in != null) {
                names.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            System.err.println("Could not load speaker icons: " + e.getMessage());
        }
        return names;
    }

    private static BufferedImage load(String path) {
        return CACHE.computeIfAbsent(path, key -> {
            try (InputStream in = SpeakerIcon.class.getClassLoader().getResourceAsStream(key)) {
                return Optional.ofNullable(in == null ? null : ImageIO.read(in));
            } catch (IOException e) {
                return Optional.empty();
            }
        }).orElse(null);
    }
}
