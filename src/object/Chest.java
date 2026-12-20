package object;

import entity.Player;
import main.GamePanel;
import audio.Sound;
import story.QuestLog;
import world.render.EffectsManager;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.util.Objects;
import java.util.Random;

public class Chest extends SuperObject {
    private static final int SMALL_LOOT = 4;
    private static final int BIG_LOOT = 15;
    private static final Random RANDOM = new Random();

    private boolean permanentHeart;

    public static Chest grotto() {
        Chest chest = new Chest();
        chest.permanentHeart = true;
        return chest;
    }

    public boolean isGrottoReward() { return permanentHeart; }

    public Chest() {
        name = "Chest";

        try{
            image = ImageIO.read(Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream("objects/chest.png")));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        collision = true;

    }

    @Override
    public void onPlayerTouch(GamePanel gp, Player player, int objectIndex) {
        double cx = worldX + gp.tileSize / 2.0;
        double groundY = worldY + gp.tileSize;
        if (permanentHeart) {
            if (!player.alive || !gp.forest.claimGrottoHeart()) return;
            player.addMaxHealth(1);
            gp.ui.showMessage(PowerUp.Kind.HEART.label);
        } else gp.questLog.advance(QuestLog.CHESTS, 1);
        gp.entities.removeObject(this);
        gp.saves.requestProgressSave();
        gp.effects.burst(cx, groundY - 20, 20, 3, EffectsManager.GOLD);
        gp.effects.ring(cx, groundY - 10, 50, 14, EffectsManager.GOLD[1], true);
        gp.playSoundEffect(Sound.CHEST);

        if (permanentHeart) return;
        if (RANDOM.nextBoolean()) {
            gp.entities.addFreeObject(PowerUp.random(cx, groundY));
            MushroomPickup.scatter(gp, cx, groundY, SMALL_LOOT);
        } else {
            MushroomPickup.scatter(gp, cx, groundY, BIG_LOOT);
        }
    }
}
