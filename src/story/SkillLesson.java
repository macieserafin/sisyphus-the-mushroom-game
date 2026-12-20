package story;

import audio.Sound;
import dialogue.DialogueLine;
import dialogue.DialogueSpeaker;
import entity.CombatState;
import entity.Entity;
import entity.enemy.EnemyShot;
import entity.npc.NPC;
import level.Interior;
import main.GamePanel;
import main.GameState;
import progression.Skill;
import settings.ControlSettings.Action;

import java.awt.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SkillLesson {
    public enum Phase { IDLE, TRAVEL, TALK, DRILL, CLOSING }

    private enum Step {
        ROLL(1, CombatState.MELEE),
        ROLL_THROUGH(2, CombatState.MELEE),
        DASH(2, CombatState.RANGE),
        DASH_CLEAR(2, CombatState.RANGE),
        CUT(3, CombatState.MELEE),
        REFLECT(3, CombatState.MELEE);

        final int needed;
        final CombatState mode;

        Step(int needed, CombatState mode) {
            this.needed = needed;
            this.mode = mode;
        }
    }

    private static final String FIRST_SCENE = "skill.first";
    private static final int TRAINER_COL = 7;
    private static final int TRAINER_ROW = 4;
    private static final int PLAYER_ROW = 7;
    private static final int STEP_DONE_TICKS = 50;
    private static final int FIRST_THROW_DELAY = 50;
    private static final int THROW_GAP = 34;
    private static final int THROW_WINDUP = 20;
    private static final int THROW_RECOVERY = 12;
    private static final int PARRY_TICKS = 14;
    private static final int CATCH_DISTANCE = 30;

    private static final int ROLL_TICKS = 24;
    private static final int ROLL_DISTANCE = 120;
    private static final int DASH_TICKS = 10;
    private static final int DASH_DISTANCE = 144;
    private static final int TECHNIQUE_PAUSE = 18;
    private static final int ORB_FLIGHT = 38;
    private static final int STRIKE_TICKS = 34;

    private final GamePanel gp;
    private final Deque<String> scenes = new ArrayDeque<>();
    private final List<EnemyShot> shots = new ArrayList<>();
    private final Set<EnemyShot> answered = new HashSet<>();

    private Phase phase = Phase.IDLE;
    private Skill skill;
    private NPC trainer;
    private boolean repeat;
    private int returnX, returnY;
    private CombatState returnMode = CombatState.RANGE;

    private Step[] steps = {};
    private int stepIndex;
    private int progress;
    private int doneTicks = -1;
    private int throwDelay;
    private int poseTicks;
    private int misses;
    private boolean maneuvering;

    private String technique = "";
    private int techniqueTick;

    public SkillLesson(GamePanel gp) {
        this.gp = gp;
        gp.narrative.registerAction("technique", args -> {
            String name = Skill.valueOf(args[0]).name();
            return () -> beginTechnique(name);
        });
        gp.narrative.registerWait("technique", args -> () -> technique.isEmpty());
    }

    public boolean active() {
        return phase != Phase.IDLE;
    }

    public Phase phase() {
        return phase;
    }

    public boolean demonstrating() {
        return !technique.isEmpty();
    }

    public boolean repeating() {
        return repeat;
    }

    public boolean practised(Skill skill) {
        return gp.narrative.state.has(practisedFact(skill));
    }

    public static String practisedFact(Skill skill) {
        return "skill.practised." + skill.name();
    }

    public static String sceneId(Skill skill) {
        return "skill." + skill.name();
    }

    public boolean start(Skill skill, NPC trainer) {
        if (active() || trainer == null || !gp.narrative.enabled() || !inDojo() || !gp.progression.hasSkill(skill)) {
            return false;
        }
        this.skill = skill;
        this.trainer = trainer;
        repeat = practised(skill);
        returnX = gp.player.worldX;
        returnY = gp.player.worldY;
        returnMode = gp.player.combatState;
        phase = Phase.TRAVEL;
        gp.blinkTransition(this::arrive);
        return true;
    }

    private void arrive() {
        gp.gameState = GameState.PLAYING;
        gp.dialogueManager.clear();
        gp.player.setWorldPosition(TRAINER_COL * gp.tileSize, PLAYER_ROW * gp.tileSize);
        resetTrainer();
        gp.player.scriptedFace(trainer.worldX, trainer.worldY);
        scenes.clear();
        if (!repeat) {
            if (gp.narrative.state.has("service.dojo.done") && !gp.narrative.state.has("scene." + FIRST_SCENE)) {
                scenes.add(FIRST_SCENE);
            }
            scenes.add(sceneId(skill));
        }
        phase = Phase.TALK;
    }

    private void resetTrainer() {
        trainer.clearPoseFrame();
        trainer.worldX = TRAINER_COL * gp.tileSize;
        trainer.worldY = TRAINER_ROW * gp.tileSize;
        trainer.scriptedFace(trainer.worldX, trainer.worldY + gp.tileSize);
    }

    public void reset() {
        if (!active()) {
            return;
        }
        if (trainer != null) {
            trainer.clearPoseFrame();
        }
        phase = Phase.IDLE;
        trainer = null;
        steps = new Step[0];
        doneTicks = -1;
        scenes.clear();
        shots.clear();
        answered.clear();
        technique = "";
        gp.enemyShots.clear();
        gp.campaign.clearCombat();
    }

    public void tick() {
        if (!active()) {
            return;
        }
        if (!inDojo() || !gp.entities.npcs().contains(trainer)) {
            reset();
            return;
        }
        if (gp.narrative.busy() || gp.storySequenceManager.isActive() || gp.gameState != GameState.PLAYING) {
            return;
        }
        switch (phase) {
            case TALK -> {
                if (!playNextScene()) {
                    beginDrill();
                }
            }
            case DRILL -> updateDrill();
            case CLOSING -> {
                if (!playNextScene()) {
                    leave();
                }
            }
            default -> {
            }
        }
    }

    private boolean playNextScene() {
        while (!scenes.isEmpty()) {
            if (gp.narrative.play(scenes.poll())) {
                return true;
            }
        }
        return false;
    }

    private void leave() {
        phase = Phase.TRAVEL;
        clearShots();
        gp.dialogueManager.clear();
        gp.blinkTransition(() -> {
            NPC master = trainer;
            Skill learned = skill;
            resetTrainer();
            gp.player.setWeaponsLockedByArea(true);
            gp.player.combatState = returnMode;
            gp.player.setWorldPosition(returnX, returnY);
            gp.player.scriptedFace(master.worldX, master.worldY);
            gp.bulletManager.clearBullets();
            reset();
            gp.skillTreeMenu.reopen(master, learned);
        });
    }

    private boolean inDojo() {
        return Interior.DOJO.mapPath.equals(gp.tileM.currentMapPath());
    }

    private void beginDrill() {
        phase = Phase.DRILL;
        steps = switch (skill) {
            case ROLL -> new Step[]{Step.ROLL, Step.ROLL_THROUGH};
            case DASH -> new Step[]{Step.DASH, Step.DASH_CLEAR};
            case PROJECTILE_CUT -> new Step[]{Step.CUT};
            case PROJECTILE_REFLECT -> new Step[]{Step.REFLECT};
        };
        resetTrainer();
        gp.player.setWeaponsLockedByArea(false);
        misses = 0;
        enterStep(0);
    }

    private void enterStep(int index) {
        stepIndex = index;
        progress = 0;
        doneTicks = -1;
        throwDelay = FIRST_THROW_DELAY;
        poseTicks = 0;
        maneuvering = false;
        clearShots();
    }

    private Step step() {
        return steps[stepIndex];
    }

    private void updateDrill() {
        if (poseTicks > 0 && --poseTicks == 0) {
            trainer.clearPoseFrame();
        }
        if (doneTicks >= 0) {
            if (--doneTicks < 0) {
                if (stepIndex + 1 < steps.length) {
                    enterStep(stepIndex + 1);
                } else {
                    finishDrill();
                }
            }
            return;
        }
        boolean wasManeuvering = maneuvering;
        maneuvering = gp.player.isRolling() || gp.player.isDashing();
        boolean started = maneuvering && !wasManeuvering;
        switch (step()) {
            case ROLL -> {
                if (started && gp.player.isRolling()) progress++;
            }
            case DASH -> {
                if (started && gp.player.isDashing()) progress++;
            }
            case ROLL_THROUGH -> {
                throwWhenReady(true, gp.player.rollReadiness() >= 1);
                countRolls();
            }
            case DASH_CLEAR -> {
                throwWhenReady(true, gp.player.dashReadiness() >= 1);
                countDashes();
            }
            case CUT -> {
                throwWhenReady(false, true);
                countCuts();
            }
            case REFLECT -> {
                throwWhenReady(false, true);
                countReturns();
            }
        }
        noticeMisses();
        shots.removeIf(shot -> !shot.alive);
        if (progress >= step().needed) {
            completeStep();
        }
    }

    private void completeStep() {
        doneTicks = STEP_DONE_TICKS;
        poseTicks = Math.max(1, poseTicks);
        clearShots();
        gp.playSoundEffect(Sound.COIN);
    }

    private void finishDrill() {
        gp.player.setWeaponsLockedByArea(true);
        gp.dialogueManager.clear();
        resetTrainer();
        phase = Phase.CLOSING;
        if (!repeat) {
            scenes.add(sceneId(skill) + ".done");
            Skill learned = skill;
            gp.narrative.commit(() -> gp.narrative.state.set(practisedFact(learned)));
        }
    }

    public void requestSkip() {
        if (phase != Phase.DRILL) {
            return;
        }
        if (!repeat) {
            gp.ui.showMessage("Finish this practice first");
            return;
        }
        finishDrill();
    }

    private void throwWhenReady(boolean heavy, boolean ready) {
        if (gp.player.combatState != step().mode) {
            return;
        }
        if (throwDelay > THROW_WINDUP) {
            if (shots.isEmpty()) {
                throwDelay--;
            }
            return;
        }
        if (throwDelay == THROW_WINDUP && !ready) {
            return;
        }
        if (throwDelay == THROW_WINDUP) {
            trainer.scriptedFace(gp.player.worldX, gp.player.worldY);
            gp.effects.ring(handX(), handY(), 22, THROW_WINDUP, heavy ? new Color(0xCF9FE9) : new Color(0xF2E3CC), false);
        }
        if (--throwDelay > 0) {
            return;
        }
        pose(THROW_RECOVERY);
        Rectangle core = gp.player.getProjectileHitBox();
        double x = trainer.worldX + gp.tileSize / 2.0, y = trainer.worldY + gp.tileSize / 2.0;
        double angle = Math.atan2(core.getCenterY() - y, core.getCenterX() - x);
        x += Math.cos(angle) * 20;
        y += Math.sin(angle) * 20;
        EnemyShot shot = heavy ? EnemyShot.heavy(null, x, y, angle, 2.6) : EnemyShot.small(null, x, y, angle, 3.0);
        shots.add(shot);
        gp.enemyShots.add(shot);
        throwDelay = THROW_WINDUP + THROW_GAP;
    }

    private double handX() {
        return trainer.worldX + gp.tileSize / 2.0;
    }

    private double handY() {
        return trainer.worldY + gp.tileSize * 0.45;
    }

    private void pose(int ticks) {
        trainer.scriptedFace(gp.player.worldX, gp.player.worldY);
        if (!trainer.facing().equals("up")) {
            trainer.poseFrame("karate_master_strike_{dir}", 1);
        }
        poseTicks = ticks;
    }

    private void countRolls() {
        if (!gp.player.isRolling()) {
            return;
        }
        Rectangle core = gp.player.getProjectileHitBox();
        for (EnemyShot shot : shots) {
            double nearestX = Math.max(core.x, Math.min(shot.x, core.getMaxX()));
            double nearestY = Math.max(core.y, Math.min(shot.y, core.getMaxY()));
            if (shot.alive && !shot.hitPlayer && Math.hypot(shot.x - nearestX, shot.y - nearestY) <= shot.radius && answered.add(shot)) {
                progress++;
            }
        }
    }

    private void countDashes() {
        for (EnemyShot shot : shots) {
            if (shot.alive && gp.player.isDashing()) {
                answered.add(shot);
            } else if (!shot.alive && !shot.hitPlayer && answered.remove(shot)) {
                progress++;
            }
        }
    }

    private void countCuts() {
        Rectangle core = gp.player.getProjectileHitBox();
        for (EnemyShot shot : shots) {
            if ((shot.reflected || !shot.alive) && !shot.hitPlayer && !insideWall(shot)
                    && Math.hypot(shot.x - core.getCenterX(), shot.y - core.getCenterY()) < gp.tileSize * 2.5) {
                progress++;
                shot.alive = false;
            }
        }
    }

    private void countReturns() {
        for (EnemyShot shot : shots) {
            if (shot.alive && shot.reflected && Math.hypot(shot.x - trainer.worldX - gp.tileSize / 2.0,
                    shot.y - trainer.worldY - gp.tileSize / 2.0) < CATCH_DISTANCE) {
                shot.alive = false;
                progress++;
                pose(PARRY_TICKS);
                gp.effects.burst(shot.x, shot.y, 10, 2.4, new Color[]{shot.core, shot.body, Color.WHITE});
                gp.effects.ring(shot.x, shot.y, 34, 10, shot.core, false);
                gp.playSoundEffect(Sound.PROJECTILE_CUT);
            }
        }
    }

    private boolean insideWall(EnemyShot shot) {
        int col = (int) Math.floor(shot.x / gp.tileSize), row = (int) Math.floor(shot.y / gp.tileSize);
        return col < 0 || row < 0 || col >= gp.tileM.getWorldCols() || row >= gp.tileM.getWorldRows() || gp.tileM.isCollision(col, row);
    }

    private void noticeMisses() {
        for (EnemyShot shot : shots) {
            if (!shot.hitPlayer || shot.alive) {
                continue;
            }
            if (misses++ % 3 == 0) {
                String line = gp.narrative.get("lesson." + skill.name() + ".miss");
                if (!line.isBlank()) {
                    gp.dialogueManager.showAmbient(new DialogueSpeaker("Kuro", trainer.down1, new Color(0xF05046)),
                            line, DialogueLine.Priority.HIGH, 150);
                }
            }
        }
    }

    private void clearShots() {
        shots.clear();
        answered.clear();
        gp.enemyShots.clear();
    }

    public String objective() {
        if (phase != Phase.DRILL) {
            return null;
        }
        if (doneTicks >= 0) {
            return "DONE!";
        }
        Step step = step();
        if (gp.player.combatState != step.mode) {
            return step.mode == CombatState.MELEE ? key(Action.MODE_A) + ": TAKE THE SWORD"
                    : key(gp.controls.separateModeKeys() ? Action.MODE_B : Action.MODE_A) + ": TAKE THE GUN";
        }
        String count = " " + progress + "/" + step.needed;
        return switch (step) {
            case ROLL -> key(Action.MANEUVER) + ": ROLL";
            case ROLL_THROUGH -> "ROLL THROUGH THE PURPLE SHOT" + count;
            case DASH -> key(Action.MANEUVER) + ": DASH" + count;
            case DASH_CLEAR -> "DASH CLEAR OF THE SHOT" + count;
            case CUT -> "SWING AT THE GREEN SHOTS" + count;
            case REFLECT -> "SEND THE SHOTS BACK" + count;
        };
    }

    public String objectiveHint() {
        if (objective() == null || doneTicks >= 0) {
            return null;
        }
        Step step = step();
        if (gp.player.combatState != step.mode) {
            return step.mode == CombatState.MELEE ? "This technique needs the sword." : "This technique needs the gun.";
        }
        String hint = switch (step) {
            case ROLL -> "Hold a direction to choose where you roll. Nothing can hit you until you stand up.";
            case ROLL_THROUGH -> "Roll into it as it reaches you. Wait for the roll to recharge between tries.";
            case DASH -> "Hold a direction to choose where you dash.";
            case DASH_CLEAR -> "Dash to the side after he throws. You can still be hit in the middle of a dash.";
            case CUT -> "Swing with the attack keys just before the shot reaches you.";
            case REFLECT -> "Swing with the attack keys as the shot arrives. It flies back to Kuro.";
        };
        return repeat ? hint + " TAB: skip." : hint;
    }

    public boolean objectiveDone() {
        return doneTicks >= 0;
    }

    private String key(Action action) {
        return gp.controls.keyName(action).toUpperCase(java.util.Locale.ROOT);
    }

    private void beginTechnique(String name) {
        Entity actor = gp.narrative.stage.actorOrNull("dojo");
        if (!(actor instanceof NPC master)) {
            return;
        }
        technique = name;
        techniqueTick = 0;
        int homeX = master.worldX;
        gp.narrative.stage.ticker("technique", () -> updateTechnique(master, homeX));
        gp.narrative.stage.drawer("technique", g -> drawTechnique(g, master, homeX));
    }

    private void updateTechnique(NPC master, int homeX) {
        int t = techniqueTick++;
        switch (Skill.valueOf(technique)) {
            case ROLL -> moveTechnique(master, homeX, t, ROLL_TICKS, ROLL_DISTANCE, true);
            case DASH -> moveTechnique(master, homeX, t, DASH_TICKS, DASH_DISTANCE, false);
            default -> strikeTechnique(master, t);
        }
    }

    private void moveTechnique(NPC master, int homeX, int t, int ticks, int distance, boolean roll) {
        int back = ticks + TECHNIQUE_PAUSE, end = back + ticks;
        boolean out = t < ticks, returning = t >= back && t < end;
        if (t == 0 || t == back) {
            gp.playSoundEffect(roll ? Sound.ROLL : Sound.DASH);
        }
        if (out || returning) {
            double part = ((out ? t : t - back) + 1) / (double) ticks;
            int offset = (int) Math.round(distance * (out ? part : 1 - part));
            master.worldX = homeX - offset;
            master.scriptedFace(master.worldX + (out ? -1 : 1), master.worldY);
            if (roll) {
                master.poseFrame("karate_master_roll_{dir}", (t / 3) % 4);
            }
            return;
        }
        master.clearPoseFrame();
        if (t >= end) {
            master.worldX = homeX;
            master.scriptedFace(homeX, master.worldY + 1);
        }
        if (t >= end + TECHNIQUE_PAUSE) {
            endTechnique();
        }
    }

    private void strikeTechnique(NPC master, int t) {
        if (t == 0) {
            master.scriptedFace(master.worldX + 1, master.worldY);
        }
        if (t == ORB_FLIGHT - 3) {
            master.poseFrame("karate_master_strike_{dir}", 1);
        }
        if (t == ORB_FLIGHT) {
            gp.playSoundEffect(Skill.valueOf(technique) == Skill.PROJECTILE_CUT ? Sound.PROJECTILE_CUT : Sound.PROJECTILE_REFLECT);
        }
        if (t == ORB_FLIGHT + 16) {
            master.clearPoseFrame();
        }
        if (t >= ORB_FLIGHT + STRIKE_TICKS) {
            master.scriptedFace(master.worldX, master.worldY + 1);
            endTechnique();
        }
    }

    private void endTechnique() {
        technique = "";
        gp.narrative.stage.ticker("technique", null);
        gp.narrative.stage.drawer("technique", null);
    }

    private void drawTechnique(Graphics2D graphics, NPC master, int homeX) {
        if (technique.isEmpty()) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        int originX = gp.player.screenX - gp.player.worldX, originY = gp.player.screenY - gp.player.worldY;
        int y = master.worldY + originY, t = techniqueTick;
        switch (Skill.valueOf(technique)) {
            case ROLL -> {
            }
            case DASH -> {
                int back = DASH_TICKS + TECHNIQUE_PAUSE;
                boolean out = t <= back;
                int since = out ? t : t - back;
                for (int i = 1; i <= 4; i++) {
                    float alpha = 0.5f - i * 0.08f - Math.max(0, since - DASH_TICKS) * 0.05f;
                    int reach = DASH_DISTANCE * Math.max(0, Math.min(DASH_TICKS, since) - i * 2) / DASH_TICKS;
                    if (alpha <= 0 || since <= 0) {
                        continue;
                    }
                    g.setComposite(AlphaComposite.SrcOver.derive(alpha));
                    int x = homeX + originX - (out ? reach : DASH_DISTANCE - reach);
                    g.drawImage(out ? master.left1 : master.right1, x, y, gp.tileSize, gp.tileSize, null);
                }
            }
            default -> drawStrike(g, master.worldX + originX, y, t);
        }
        g.dispose();
    }

    private void drawStrike(Graphics2D g, int x, int y, int t) {
        int unit = gp.scale;
        int hitX = x + gp.tileSize + 4 * unit, hitY = y + gp.tileSize / 2 + unit;
        if (t <= ORB_FLIGHT) {
            double part = t / (double) ORB_FLIGHT;
            orb(g, hitX, hitY - (int) Math.round(Math.sin(Math.PI * part) * 66), unit * 2);
            return;
        }
        int after = t - ORB_FLIGHT;
        if (after < 9) {
            g.setComposite(AlphaComposite.SrcOver.derive(1f - after / 9f));
            g.setStroke(new BasicStroke(unit * 2, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
            g.setColor(new Color(0xF2E6C4));
            g.drawArc(x - unit * 2, y - unit * 6, gp.tileSize + unit * 10, gp.tileSize + unit * 12, 70 - after * 14, -70);
            g.setComposite(AlphaComposite.SrcOver);
        }
        if (Skill.valueOf(technique) == Skill.PROJECTILE_REFLECT) {
            orb(g, hitX + after * 7, hitY, unit * 2);
            return;
        }
        float alpha = 1f - after / 22f;
        if (alpha <= 0) {
            return;
        }
        g.setComposite(AlphaComposite.SrcOver.derive(alpha));
        int spread = after * 2;
        orb(g, hitX + spread, hitY - spread / 2, unit);
        orb(g, hitX + spread, hitY + spread / 2 + after * after / 20, unit);
    }

    private static void orb(Graphics2D g, int x, int y, int radius) {
        int edge = Math.max(2, radius / 2);
        g.setColor(new Color(0x2A0C10));
        g.fillOval(x - radius - edge, y - radius - edge, (radius + edge) * 2, (radius + edge) * 2);
        g.setColor(new Color(0xB63F37));
        g.fillOval(x - radius, y - radius, radius * 2, radius * 2);
        g.setColor(new Color(0xF2E3CC));
        g.fillOval(x - radius / 2 - 1, y - radius / 2 - 1, radius, radius);
    }
}
