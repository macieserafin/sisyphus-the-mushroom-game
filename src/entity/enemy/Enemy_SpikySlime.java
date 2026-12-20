package entity.enemy;

import entity.combat.HitType;
import main.GamePanel;

public class Enemy_SpikySlime extends Enemy_Slime {
    public Enemy_SpikySlime(GamePanel gp) {
        super(gp);
        name = "Spiky Slime";
        setupEnemyStats("Spiky Slime", 14, 1, 1);
        mushroomValue = 2;
        useVariant("_spiky");
    }

    @Override
    protected double resistance(HitType type) {
        return type == HitType.MELEE ? 0.15 : 1.0;
    }
}
