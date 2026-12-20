package entity.enemy;

import entity.combat.Hit;
import entity.combat.HitResult;
import entity.combat.HitType;
import main.GamePanel;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Objects;

public class Enemy_TrainingTarget extends Enemy {
    public enum Kind {
        DUMMY("Training dummy", "tiles/training_dummy.png"),
        TARGET("Archery target", "tiles/archery_target.png");

        final String label;
        final String sprite;

        Kind(String label, String sprite) {
            this.label = label;
            this.sprite = sprite;
        }
    }

    private static final int WOBBLE_FRAMES = 12;

    public final Kind kind;
    private final BufferedImage image;
    private int meleeHits;
    private int rangedHits;
    private int swapHits;
    private int wobble;

    public Enemy_TrainingTarget(GamePanel gp, Kind kind) {
        super(gp);
        this.kind = kind;
        setupEnemyStats(kind.label, 999, 0, 0);
        experienceValue = 0;
        mushroomValue = 0;
        setupCollisionAreas(new Rectangle(12, 30, 24, 16), new Rectangle(6, 2, 36, 46));
        setupDrawArea(gp.tileSize, gp.tileSize, 0, 0);
        try {
            image = ImageIO.read(Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream(kind.sprite)));
        } catch (IOException e) {
            throw new IllegalStateException("Missing sprite: " + kind.sprite, e);
        }
    }

    @Override
    public HitResult receiveHit(Hit hit) {
        boolean swap = hit.source() == gp.player && gp.player.swapBonusReady();
        HitResult result = super.receiveHit(hit);
        if (result == HitResult.APPLIED && hit.source() == gp.player) {
            if (hit.type() == HitType.MELEE) meleeHits++;
            else rangedHits++;
            if (swap) swapHits++;
            wobble = WOBBLE_FRAMES;
        }
        health = maxHealth;
        alive = true;
        return result;
    }

    public int meleeHits() {
        return meleeHits;
    }

    public int rangedHits() {
        return rangedHits;
    }

    public int swapHits() {
        return swapHits;
    }

    @Override
    public void update() {
        super.update();
        if (wobble > 0) wobble--;
        int shake = wobble == 0 ? 0 : (int) Math.round(Math.sin(wobble * 1.6) * wobble / 4.0);
        setupDrawArea(gp.tileSize, gp.tileSize, shake * gp.scale, 0);
        shovePlayerOut();
    }

    @Override
    public void setAction() {
        stopMoving();
    }

    @Override
    public void applyKnockbackFrom(int sourceWorldX, int sourceWorldY, double force, int recoilFrames) {
    }

    @Override
    protected void updateContactDamage() {
    }

    @Override
    protected void onDeath() {
    }

    @Override
    protected BufferedImage currentImage() {
        return image;
    }

    @Override
    protected void drawHealthBar(Graphics g2) {
    }
}
