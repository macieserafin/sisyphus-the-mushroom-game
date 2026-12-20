package ui;

import audio.Sound;
import main.GamePanel;
import settings.ControlSettings;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

public class DeveloperNote {
    public static final String TITLE = "A NOTE FROM THE DEVELOPER";
    public static final List<String> PARAGRAPHS = List.of(
            "Thank you for testing this pre-alpha build of Sisyphus the Mushroom!",
            "The game is in constant development. The prologue story is planned to be reworked, "
                    + "and Chapter 1 shows the general outline of how the game is meant to look and play.",
            "Sorry for the bugs you will run into. I am aware of many of them, and they will be fixed as development continues.");

    private static final int LOCK_FRAMES = 30;

    private final GamePanel gp;
    private boolean visible;
    private int tick;

    public DeveloperNote(GamePanel gp) {
        this.gp = gp;
    }

    public void show() {
        visible = true;
        tick = 0;
        gp.keyH.clearGameplayInput();
    }

    public boolean visible() {
        return visible;
    }

    public void update() {
        if (visible) tick++;
    }

    public void keyPressed(int code) {
        if (!visible || code == ControlSettings.MUTE_KEY || tick < LOCK_FRAMES) return;
        if (code == KeyEvent.VK_ENTER || code == KeyEvent.VK_SPACE || code == KeyEvent.VK_ESCAPE) {
            visible = false;
            gp.playSoundEffect(Sound.UI_CONFIRM);
            gp.keyH.clearGameplayInput();
        }
    }

    public void draw(Graphics2D g2) {
        if (!visible) return;
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        float fade = Math.min(1f, tick / 12f);
        Composite previous = g2.getComposite();
        g2.setComposite(AlphaComposite.SrcOver.derive(fade));
        g2.setColor(new Color(4, 6, 9, 200));
        g2.fillRect(0, 0, gp.screenWidth, gp.screenHeight);

        int w = Math.min(600, gp.screenWidth - 72);
        int textWidth = w - 60;
        Font body = UiFonts.of(Font.PLAIN, 18);
        g2.setFont(body);
        FontMetrics fm = g2.getFontMetrics();
        int lineHeight = fm.getHeight() + 2;
        List<List<String>> blocks = new ArrayList<>();
        int bodyHeight = 0;
        for (String paragraph : PARAGRAPHS) {
            List<String> lines = StartupScreen.wrap(paragraph, fm, textWidth);
            blocks.add(lines);
            bodyHeight += lines.size() * lineHeight + 12;
        }
        int h = 64 + bodyHeight + 56;
        h += (UiSkin.P - h % UiSkin.P) % UiSkin.P;
        int x = (gp.screenWidth - w) / 2, y = (gp.screenHeight - h) / 2;
        UiSkin.frame(g2, x, y, w, h);
        UiSkin.header(g2, gp.screenWidth / 2, y - 13, TITLE);

        int lineY = y + 44 + fm.getAscent();
        g2.setFont(body);
        for (List<String> lines : blocks) {
            for (String line : lines) {
                g2.setColor(new Color(0, 0, 0, 160));
                g2.drawString(line, x + 31, lineY + 1);
                g2.setColor(UiSkin.TEXT);
                g2.drawString(line, x + 30, lineY);
                lineY += lineHeight;
            }
            lineY += 12;
        }
        if (tick >= LOCK_FRAMES) {
            g2.setFont(UiFonts.of(Font.BOLD, 15));
            String hint = "ENTER  CONTINUE";
            g2.setColor(UiSkin.GOLD);
            g2.drawString(hint, x + (w - g2.getFontMetrics().stringWidth(hint)) / 2, y + h - 22);
        }
        g2.setComposite(previous);
    }
}
