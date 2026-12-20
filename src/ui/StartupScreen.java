package ui;

import main.GamePanel;
import settings.ControlSettings;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class StartupScreen {
    public record Card(String title, List<String> paragraphs, String note) {
    }

    public static final List<Card> CARDS = List.of(
            new Card("PHOTOSENSITIVITY WARNING", List.of(
                    "A very small percentage of people may experience seizures when exposed to certain visual images, "
                            + "including flashing lights or patterns that may appear in video games.",
                    "If you or anyone in your family has a history of epilepsy or seizures, consult a doctor before playing.",
                    "Stop playing immediately and consult a doctor if you experience dizziness, altered vision, "
                            + "eye or muscle twitching, loss of awareness, disorientation or convulsions."),
                    "Screen flashes and camera shake can be reduced in OPTIONS."),
            new Card("USE OF AI", List.of(
                    "The engine and the foundations of this game were built from scratch by me, by hand.",
                    "As AI tools developed over time, I also began using them to help generate code, "
                            + "while keeping my own architectural decisions, my original style "
                            + "and the foundations I had built before.",
                    "A few temporary graphics in this build were also created with AI. "
                            + "They are placeholders while the game is in development."),
                    "Thank you for playing."));

    static final int FADE_FRAMES = 24;
    static final int SKIP_AFTER_FRAMES = 45;
    static final int MIN_CARD_FRAMES = 480;
    static final int BASE_CARD_FRAMES = 180;
    static final int FRAMES_PER_WORD = 18;

    public static int cardFrames(Card card) {
        int words = 0;
        for (String paragraph : card.paragraphs()) words += paragraph.split("\\s+").length;
        words += card.note().split("\\s+").length;
        return Math.max(MIN_CARD_FRAMES, BASE_CARD_FRAMES + words * FRAMES_PER_WORD);
    }

    public static int totalFrames() {
        int total = 0;
        for (Card card : CARDS) total += cardFrames(card) + FADE_FRAMES + 1;
        return total;
    }

    private final GamePanel gp;
    private boolean active;
    private int card;
    private int tick;
    private int fadeOut;

    public StartupScreen(GamePanel gp) {
        this.gp = gp;
    }

    public void begin() {
        active = true;
        card = 0;
        tick = 0;
        fadeOut = 0;
        gp.keyH.clearGameplayInput();
    }

    public boolean active() {
        return active;
    }

    public int card() {
        return card;
    }

    public void keyPressed(int code) {
        if (!active || code == ControlSettings.MUTE_KEY || fadeOut > 0 || tick < SKIP_AFTER_FRAMES) return;
        fadeOut = 1;
    }

    public void update() {
        if (!active) return;
        tick++;
        if (fadeOut == 0 && tick >= cardFrames(CARDS.get(card))) fadeOut = 1;
        if (fadeOut > 0 && ++fadeOut > FADE_FRAMES) {
            fadeOut = 0;
            tick = 0;
            if (++card >= CARDS.size()) {
                active = false;
                gp.keyH.clearGameplayInput();
            }
        }
    }

    public void draw(Graphics2D g2) {
        int w = gp.screenWidth, h = gp.screenHeight;
        g2.setColor(new Color(8, 5, 7));
        g2.fillRect(0, 0, w, h);
        if (!active) return;
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Card current = CARDS.get(card);
        float alpha = Math.min(1f, tick / (float) FADE_FRAMES);
        if (fadeOut > 0) alpha = Math.min(alpha, 1f - fadeOut / (float) FADE_FRAMES);
        Composite previous = g2.getComposite();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, alpha)));

        int margin = 84;
        int textWidth = w - margin * 2;
        Font body = UiFonts.of(Font.PLAIN, 20);
        g2.setFont(body);
        FontMetrics fm = g2.getFontMetrics();
        List<List<String>> blocks = new ArrayList<>();
        int lineHeight = fm.getHeight() + 2;
        int gap = 14;
        int bodyHeight = 0;
        for (String paragraph : current.paragraphs()) {
            List<String> lines = wrap(paragraph, fm, textWidth);
            blocks.add(lines);
            bodyHeight += lines.size() * lineHeight + gap;
        }
        int top = Math.max(60, (h - bodyHeight - 150) / 2);

        UiSkin.header(g2, w / 2, top, current.title());
        int y = top + 27 + 34 + fm.getAscent();
        g2.setFont(body);
        for (List<String> lines : blocks) {
            for (String line : lines) {
                shadowed(g2, line, (w - fm.stringWidth(line)) / 2, y, UiSkin.TEXT);
                y += lineHeight;
            }
            y += gap;
        }
        UiSkin.divider(g2, w / 2 - 90, y, 180);
        y += 30;
        Font noteFont = UiFonts.of(Font.BOLD, 18);
        g2.setFont(noteFont);
        FontMetrics noteMetrics = g2.getFontMetrics();
        shadowed(g2, current.note(), (w - noteMetrics.stringWidth(current.note())) / 2, y, UiSkin.GOLD);

        drawProgress(g2, w, h);
        g2.setComposite(previous);
    }

    private void drawProgress(Graphics2D g2, int w, int h) {
        int barW = 180, barH = 6;
        int x = (w - barW) / 2, y = h - 58;
        float done = (card + Math.min(1f, tick / (float) cardFrames(CARDS.get(card)))) / CARDS.size();
        g2.setColor(new Color(0x2F2427));
        g2.fillRect(x, y, barW, barH);
        g2.setColor(new Color(0xA8302A));
        g2.fillRect(x, y, Math.round(barW * done), barH);
        if (tick >= SKIP_AFTER_FRAMES) {
            Font hint = UiFonts.of(Font.PLAIN, 15);
            g2.setFont(hint);
            String text = "PRESS ANY KEY TO CONTINUE";
            float pulse = 0.55f + 0.35f * (float) Math.sin(tick * 0.08);
            shadowed(g2, text, (w - g2.getFontMetrics().stringWidth(text)) / 2, y + 30,
                    new Color(168, 150, 140, Math.round(255 * pulse)));
        }
    }

    private static void shadowed(Graphics2D g2, String text, int x, int y, Color color) {
        g2.setColor(new Color(0, 0, 0, 170));
        g2.drawString(text, x + 1, y + 1);
        g2.setColor(color);
        g2.drawString(text, x, y);
    }

    static List<String> wrap(String text, FontMetrics fm, int width) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && fm.stringWidth(candidate) > width) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) lines.add(line.toString());
        return lines;
    }
}
