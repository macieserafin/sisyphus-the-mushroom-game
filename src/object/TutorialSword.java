package object;

import entity.Player;
import main.GamePanel;
import audio.Sound;

import javax.imageio.ImageIO;
import java.awt.*;
import java.io.IOException;
import java.util.Objects;

public class TutorialSword extends SuperObject {
    public static final Color GLOW = new Color(0xC88CFF);
    private static final Color[] SPARKS = {new Color(0xFFF6D0), GLOW, new Color(0x8A4CD0)};
    private static final int ARRIVAL_TICKS = 36;

    private int age;

    public TutorialSword() {
        name = "Sword";

        try {
            image = ImageIO.read(Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream("objects/sword.png")));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void appear(GamePanel gp) {
        double cx = worldX + gp.tileSize / 2.0, cy = worldY + gp.tileSize / 2.0;
        gp.playSoundEffect(Sound.PORTAL);
        gp.effects.ring(cx, cy, 70, 22, GLOW, false);
        gp.effects.ring(cx, cy + gp.tileSize / 3.0, 46, 26, GLOW, true);
        gp.effects.burst(cx, cy, 22, 3.2, SPARKS);
        gp.lighting.pulse(cx, cy, 200, GLOW, 1f, 26);
    }

    @Override
    public void update(GamePanel gp) {
        age++;
        if (age % 14 == 0) {
            double cx = worldX + gp.tileSize / 2.0;
            double cy = worldY + gp.tileSize / 2.0 - lift(gp);
            gp.effects.sparks(cx + (Math.random() - 0.5) * gp.tileSize * 0.7, cy + gp.tileSize * 0.2, 0, -1, 1, SPARKS);
        }
    }

    @Override
    public void addLights(world.render.Lighting lighting) {
        lighting.add(worldX + 24, worldY + 24, 120, GLOW, 0.95f, 0.06f);
    }

    private double lift(GamePanel gp) {
        double arrival = Math.min(1.0, age / (double) ARRIVAL_TICKS);
        return gp.scale * (3 + Math.sin(age * 0.07) * 1.5) * arrival;
    }

    @Override
    public void draw(Graphics g, GamePanel gp) {
        Graphics2D g2 = (Graphics2D) g;
        int size = gp.tileSize;
        int sx = worldX - gp.player.worldX + gp.player.screenX;
        int sy = worldY - gp.player.worldY + gp.player.screenY;
        if (sx + size * 2 < 0 || sx - size > gp.screenWidth || sy + size * 2 < 0 || sy - size > gp.screenHeight) {
            return;
        }
        int s = gp.scale;
        int lift = (int) Math.round(lift(gp) / s) * s;
        double pulse = 0.5 + 0.5 * Math.sin(age * 0.11);
        int cx = sx + size / 2, cy = sy + size / 2;
        Composite before = g2.getComposite();

        g2.setColor(new Color(0, 0, 0, 90));
        int shadowW = size / 2 - lift / 2;
        g2.fillOval(cx - shadowW / 2, sy + size - 4 * s, shadowW, 3 * s);

        for (int ring = 3; ring >= 1; ring--) {
            float alpha = (float) ((0.10 + 0.08 * pulse) * (4 - ring) / 3.0);
            g2.setComposite(AlphaComposite.SrcOver.derive(alpha));
            g2.setColor(GLOW);
            int r = size / 2 + ring * 4 * s + (int) Math.round(pulse * 2 * s);
            g2.fillOval(cx - r, cy - lift - r, r * 2, r * 2);
        }
        if (age < ARRIVAL_TICKS) {
            float beam = (float) (0.55 * (1 - age / (double) ARRIVAL_TICKS));
            g2.setComposite(AlphaComposite.SrcOver.derive(beam));
            g2.setColor(new Color(0xF2E6FF));
            g2.fillRect(cx - 3 * s, sy - size * 3, 6 * s, size * 4);
        }
        g2.setComposite(before);

        g2.drawImage(image, sx, sy - lift, size, size, null);
    }

    @Override
    public void onPlayerTouch(GamePanel gp, Player player, int objectIndex) {
        if (!gp.prologueTutorialManager.canPickUpTutorialSword(this)) {
            return;
        }

        double cx = worldX + gp.tileSize / 2.0, cy = worldY + gp.tileSize / 2.0;
        gp.effects.ring(cx, cy, 56, 16, GLOW, false);
        gp.effects.burst(cx, cy, 16, 2.6, SPARKS);
        gp.entities.removeObject(this);
        gp.playSoundEffect(Sound.POWERUP);
        gp.prologueTutorialManager.onTutorialSwordPickedUp(this);
    }
}
