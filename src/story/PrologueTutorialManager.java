package story;

import audio.Sound;
import dialogue.DialogueLine;
import dialogue.DialogueSpeaker;
import entity.CombatState;
import entity.combat.Hit;
import entity.combat.HitResult;
import entity.combat.HitType;
import entity.enemy.Enemy;
import entity.enemy.Enemy_Reflector;
import entity.enemy.Enemy_Slime;
import entity.enemy.Enemy_SpikySlime;
import entity.enemy.Enemy_TrainingTarget;
import main.GamePanel;
import main.GameState;
import object.TutorialMarker;
import object.TutorialSword;
import settings.ControlSettings.Action;
import tile.MapFile;

import java.awt.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;

public class PrologueTutorialManager {
    public enum Step {
        INTRO("Start"),
        MOVE("Ruch"),
        SPRINT("Sprint do kręgu"),
        SHOOT("Strzały w tarcze"),
        SWORD_PICKUP("Podniesienie miecza"),
        TO_SWORD("Zmiana na miecz"),
        STRIKE("Cios w kukłę"),
        TO_GUN("Powrót do pistoletu"),
        SWITCH_DRILL("Dryl zmian"),
        SWAP_STRIKE("Swap strike"),
        SPIKY("Spiky Slime"),
        REFLECTOR("Reflector"),
        PRACTICE("Ćwiczenie mieszane"),
        PRACTICE_CLEARED("Cisza po ćwiczeniu"),
        COMPLETE("Koniec");

        public final String label;

        Step(String label) {
            this.label = label;
        }
    }

    private static final int MOVE_FRAMES_NEEDED = 45;
    private static final int SPRINT_FRAMES_NEEDED = 30;
    private static final int SHOTS_NEEDED = 3;
    private static final int STRIKES_NEEDED = 3;
    private static final int SWITCHES_NEEDED = 3;
    private static final int SWAP_HITS_NEEDED = 3;
    private static final int STEP_DONE_DELAY = 75;
    private static final int LOOK_MOVE = 45;
    private static final int LOOK_HOLD = 75;
    private static final int LOOK_BACK = 40;
    private static final double LOOK_MIN_DISTANCE_TILES = 4;
    private static final int SHIELD_HINT_TICKS = 6 * 60;
    private static final int SLOW_HINT_TICKS = 4 * 60;
    private static final int MISSES_BEFORE_REMINDER = 4;
    private static final int PRACTICE_MIN_DISTANCE_TILES = 4;
    private static final int MAX_WAITING_LINES = 3;
    private static final int RING_COL = 12;
    private static final int RING_ROW = 8;
    private static final double RING_RADIUS_TILES = 2.2;
    private static final int[][] DUMMIES = {{4, 9}, {20, 9}};
    private static final int[][] TARGETS = {{5, 4}, {19, 4}};
    private static final int[][] DEFAULT_SWORD_OFFSETS = {
            {2, 0}, {-2, 0}, {0, -2}, {0, 2},
            {2, -2}, {-2, -2}, {2, 2}, {-2, 2},
            {3, 0}, {-3, 0}, {0, -3}, {0, 3}
    };

    private final GamePanel gp;
    private final DialogueSpeaker bytSpeaker = new DialogueSpeaker(
            "BYT",
            null,
            new Color(190, 80, 230)
    );

    private Step step = Step.INTRO;
    private int progress;
    private int doneDelay = -1;
    private int nextLineDelayLeft = -1;
    private boolean reachedRing;
    private boolean bladeResisted;
    private boolean bulletReturned;
    private boolean halfwayLine;
    private boolean shieldHintShown;
    private int shieldHintTicks;
    private int lastVitals = -1;
    private CombatState lastMode;
    private int baseline;
    private TutorialSword tutorialSword = null;
    private final TutorialMarker marker = new TutorialMarker();
    private final List<Enemy_TrainingTarget> targets = new ArrayList<>();
    private final List<Enemy> practiceSlimes = new ArrayList<>();
    private final Queue<String> lines = new ArrayDeque<>();
    private int lineReadTicks;
    private int lineReadNeeded;
    private int lookTicks = -1;
    private boolean swapWindowOpen;
    private int lastSwapHits;
    private int slowTicks;
    private int missedSwaps;
    private boolean slowLineSaid;
    private Enemy lesson;
    private int practiceTotal;

    public PrologueTutorialManager(GamePanel gp) {
        this.gp = gp;
    }

    public void update() {
        if (!shouldRun()) {
            return;
        }
        updateLines();
        if (step == Step.INTRO) {
            setUpClearing();
            enter(Step.MOVE);
            return;
        }
        updateMarker();
        if (lookTicks >= 0) {
            updateLook();
            return;
        }
        watchVitals();
        if (shieldHintTicks > 0) shieldHintTicks--;
        if (doneDelay >= 0) {
            if (doneDelay > 0) doneDelay--;
            else if (linesSettled()) enter(Step.values()[step.ordinal() + 1]);
            return;
        }
        boolean modeChanged = lastMode != null && gp.player.combatState != lastMode;
        lastMode = gp.player.combatState;

        switch (step) {
            case MOVE -> {
                if (hasMovementInput()) progress++;
                if (progress >= MOVE_FRAMES_NEEDED) complete();
            }
            case SPRINT -> {
                if (hasMovementInput() && gp.keyH.shiftPressed) progress++;
                if (inRing()) reachedRing = true;
                if (reachedRing && progress >= SPRINT_FRAMES_NEEDED) {
                    complete();
                    say("Whatever you are running from already knows the way. Still. Good habit.");
                }
            }
            case SHOOT -> {
                progress = targetHits(false) - baseline;
                if (progress >= SHOTS_NEEDED) {
                    complete();
                    say("Lead makes such brave promises. It will not be enough here.");
                }
            }
            case SWORD_PICKUP -> {
                if (tutorialSword == null) {
                    complete();
                    say("There. A sharper lie.");
                }
            }
            case TO_SWORD -> {
                if (gp.player.combatState == CombatState.MELEE) complete();
            }
            case STRIKE -> {
                progress = targetHits(true) - baseline;
                if (progress >= STRIKES_NEEDED) {
                    complete();
                    say("Heavier than the gun. Hurts more, too. You felt that.");
                }
            }
            case TO_GUN -> {
                if (gp.player.combatState == CombatState.RANGE) complete();
            }
            case SWITCH_DRILL -> {
                if (modeChanged) progress++;
                if (progress >= SWITCHES_NEEDED) complete();
            }
            case SWAP_STRIKE -> {
                watchSwapWindow();
                int before = progress;
                progress = swapHits() - baseline;
                if (before == 0 && progress == 1) {
                    say("Did you see that? The first bite after a change is always the deepest.");
                }
                if (progress >= SWAP_HITS_NEEDED) {
                    complete();
                    say("Change, then strike. Before the hand remembers what it was holding.");
                }
            }
            case SPIKY -> {
                if (lesson != null && !lesson.alive) {
                    complete();
                    if (!bladeResisted) say("Spikes don't care for blades. You noticed before you bled. Good.");
                }
            }
            case REFLECTOR -> {
                if (lesson != null && !lesson.alive) {
                    complete();
                    if (!bulletReturned) say("Clever. Some things only answer to a hand that comes close.");
                }
            }
            case PRACTICE -> {
                int left = countPracticeSlimesAlive();
                if (!halfwayLine && practiceTotal > 1 && left > 0 && left <= practiceTotal / 2) {
                    halfwayLine = true;
                    say("Better. You are starting to look like something that survives.");
                }
                if (left > 0) {
                    break;
                }
                practiceSlimes.clear();
                marker.hide();
                lines.clear();
                gp.ui.messageOn = false;
                gp.dialogueManager.clear();
                gp.keyH.clearGameplayInput();
                gp.bulletManager.clearBullets();
                gp.enemyShots.clear();
                gp.player.beginScriptedHold();
                nextLineDelayLeft = 75;
                step = Step.PRACTICE_CLEARED;
            }
            case PRACTICE_CLEARED -> {
                if (--nextLineDelayLeft > 0) break;
                gp.player.health = gp.player.maxHealth;
                gp.storyFlags.completePrologueTutorial();
                gp.storyFlags.startPrologueBytEncounter();
                gp.storySequenceManager.start(StorySequences.prologueBytEncounterIntro(gp));
                step = Step.COMPLETE;
            }
            default -> {
            }
        }
    }

    private void enter(Step next) {
        step = next;
        progress = 0;
        doneDelay = -1;
        lastMode = gp.player.combatState;
        switch (next) {
            case MOVE -> say("There. Legs. Use them before they forget you.");
            case SPRINT -> {
                reachedRing = false;
                say("The middle. Go on. Faster.");
                lookAt((RING_COL + 0.5) * gp.tileSize, (RING_ROW + 0.5) * gp.tileSize);
            }
            case SHOOT -> {
                baseline = targetHits(false);
                say("Ah. A pistol in the jacket. Of course. You woke in an impossible forest and still brought a fucking pistol.");
                lookAtNearest(Enemy_TrainingTarget.Kind.TARGET);
            }
            case SWORD_PICKUP -> {
                spawnTutorialSword();
                say("Take this. Don't ask where it has been.");
            }
            case TO_SWORD -> showWeaponLesson(false);
            case STRIKE -> {
                baseline = targetHits(true);
                say("Closer. Steel only argues at arm's length.");
                lookAtNearest(Enemy_TrainingTarget.Kind.DUMMY);
            }
            case TO_GUN -> say("Now back. And again. Don't think about it. Thinking is slow.");
            case SWAP_STRIKE -> {
                baseline = swapHits();
                lastSwapHits = baseline;
                swapWindowOpen = false;
                slowTicks = 0;
                missedSwaps = 0;
                showWeaponLesson(true);
                say("Now the trick. Change shape and strike in the same breath.");
                lookAtNearest(Enemy_TrainingTarget.Kind.DUMMY);
            }
            case SPIKY -> {
                bladeResisted = false;
                lesson = spawnLesson(spikySlime());
                say("Another one. This one wears thorns.");
                lookAtLesson();
            }
            case REFLECTOR -> {
                bulletReturned = false;
                lesson = spawnLesson(reflector());
                say("And this one. Mind the shine.");
                lookAtLesson();
            }
            case PRACTICE -> {
                lesson = null;
                halfwayLine = false;
                spawnPracticeSlimes();
                say("Now all of them. Change shape as they change.");
            }
            default -> {
            }
        }
    }

    public void showWeaponLesson(boolean swapBonus) {
        gp.narrative.showPopup(swapBonus ? "swap" : "weapons", true);
    }

    private void lookAt(double worldX, double worldY) {
        double dx = worldX - (gp.player.worldX + gp.tileSize / 2.0);
        double dy = worldY - (gp.player.worldY + gp.tileSize / 2.0);
        if (Math.hypot(dx, dy) < LOOK_MIN_DISTANCE_TILES * gp.tileSize) {
            return;
        }
        gp.player.beginScriptedHold();
        gp.keyH.clearGameplayInput();
        gp.sceneCamera.move((int) Math.round(worldX), (int) Math.round(worldY), LOOK_MOVE);
        lookTicks = 0;
    }

    private void lookAtNearest(Enemy_TrainingTarget.Kind kind) {
        targets.stream()
                .filter(target -> target.kind == kind)
                .min(Comparator.comparingDouble(target -> Math.hypot(target.worldX - gp.player.worldX, target.worldY - gp.player.worldY)))
                .ifPresent(target -> lookAt(target.worldX + gp.tileSize / 2.0, target.worldY + gp.tileSize / 2.0));
    }

    private void lookAtLesson() {
        if (lesson == null) {
            return;
        }
        lookAt(lesson.worldX + gp.tileSize / 2.0, lesson.worldY + gp.tileSize / 2.0);
        if (lookTicks == 0) lesson.pauseMovement(LOOK_MOVE + LOOK_HOLD + LOOK_BACK);
    }

    private void updateLook() {
        lookTicks++;
        if (lookTicks == LOOK_MOVE + LOOK_HOLD) {
            gp.sceneCamera.returnToPlayer(LOOK_BACK);
        }
        if (lookTicks >= LOOK_MOVE + LOOK_HOLD + LOOK_BACK) {
            endLook();
        }
    }

    private void endLook() {
        if (lookTicks < 0) {
            return;
        }
        lookTicks = -1;
        gp.sceneCamera.reset();
        gp.player.endScriptedHold();
        gp.keyH.clearGameplayInput();
        lastMode = gp.player.combatState;
    }

    public boolean showingTarget() {
        return lookTicks >= 0;
    }

    private void watchSwapWindow() {
        boolean open = gp.player.swapBonusReady();
        int hits = swapHits();
        if (swapWindowOpen && !open && hits == lastSwapHits) {
            slowTicks = SLOW_HINT_TICKS;
            if (++missedSwaps % MISSES_BEFORE_REMINDER == 0) showWeaponLesson(true);
            if (!slowLineSaid) {
                slowLineSaid = true;
                say("Too slow. The opening closes as fast as it opens.");
            }
        }
        if (hits != lastSwapHits) slowTicks = 0;
        if (slowTicks > 0) slowTicks--;
        swapWindowOpen = open;
        lastSwapHits = hits;
    }

    private boolean linesSettled() {
        return lines.isEmpty() && (!bytSpeaking() || lineReadTicks >= lineReadNeeded);
    }

    private boolean bytSpeaking() {
        return gp.dialogueManager.currentLine() != null && gp.dialogueManager.currentLine().speaker() == bytSpeaker;
    }

    private void complete() {
        doneDelay = STEP_DONE_DELAY;
        gp.playSoundEffect(Sound.COIN);
    }

    public String objective() {
        if (!isTutorialLockActive() || step == Step.INTRO || step.ordinal() >= Step.PRACTICE_CLEARED.ordinal()) {
            return null;
        }
        if (doneDelay >= 0) {
            return "DONE!";
        }
        String toSword = key(Action.MODE_A);
        String toGun = gp.controls.separateModeKeys() ? key(Action.MODE_B) : key(Action.MODE_A);
        return switch (step) {
            case MOVE -> moveKeys() + ": MOVE";
            case SPRINT -> reachedRing
                    ? "HOLD " + key(Action.SPRINT) + " WHILE MOVING: SPRINT"
                    : "HOLD " + key(Action.SPRINT) + ": RUN TO THE MIDDLE";
            case SHOOT -> gp.player.combatState == CombatState.RANGE
                    ? aimKeys() + ": SHOOT THE TARGETS " + progress + "/" + SHOTS_NEEDED
                    : toGun + ": TAKE THE GUN";
            case SWORD_PICKUP -> "PICK UP THE SWORD";
            case TO_SWORD -> toSword + ": SWITCH TO THE SWORD";
            case STRIKE -> gp.player.combatState == CombatState.MELEE
                    ? aimKeys() + ": STRIKE THE DUMMY " + progress + "/" + STRIKES_NEEDED
                    : toSword + ": TAKE THE SWORD";
            case TO_GUN -> toGun + ": BACK TO THE GUN";
            case SWITCH_DRILL -> "SWITCH WEAPONS: " + (SWITCHES_NEEDED - progress) + " MORE";
            case SWAP_STRIKE -> "SWITCH AND HIT AT ONCE " + progress + "/" + SWAP_HITS_NEEDED;
            case SPIKY -> bladeResisted ? "SPIKES TURN THE BLADE: SHOOT IT" : "DEFEAT THE SPIKY SLIME";
            case REFLECTOR -> bulletReturned ? "IT RETURNS BULLETS: USE THE SWORD" : "DEFEAT THE BLUE SLIME";
            case PRACTICE -> "DEFEAT THE SLIMES: " + countPracticeSlimesAlive() + " LEFT";
            default -> null;
        };
    }

    public String objectiveHint() {
        if (objective() == null || doneDelay >= 0) {
            return null;
        }
        if (shieldHintTicks > 0) {
            return "Your shield takes the hit first and comes back with time. Hearts don't.";
        }
        return switch (step) {
            case SWORD_PICKUP -> "Walk over it.";
            case TO_SWORD -> gp.controls.separateModeKeys()
                    ? key(Action.MODE_A) + " is the sword, " + key(Action.MODE_B) + " is the gun."
                    : key(Action.MODE_A) + " swaps between the gun and the sword.";
            case TO_GUN, SWITCH_DRILL -> "Switching is free and instant, any time, even in the middle of a fight.";
            case SWAP_STRIKE -> swapHint();
            case PRACTICE -> "Dying here just puts you back on your feet.";
            default -> null;
        };
    }

    private String swapHint() {
        if (slowTicks > 0) {
            return "Too slow. Hit within half a second of switching. Switch again and strike at once.";
        }
        if (gp.player.swapReadiness() < 1) {
            return String.format(java.util.Locale.ROOT,
                    "+50%% landed. Bonus recharging: %.1f s. Switching now gives nothing extra.",
                    gp.player.swapCooldownSeconds());
        }
        return "Bonus READY. Stand by the dummy, switch weapons and hit within half a second: that hit deals +50%.";
    }

    public boolean objectiveDone() {
        return doneDelay >= 0;
    }

    public Step currentStep() {
        return step;
    }

    public void debugJumpTo(Step target) {
        if (!isTutorialLockActive() || target == Step.INTRO || target.ordinal() >= Step.PRACTICE_CLEARED.ordinal()) {
            return;
        }
        if (step == Step.INTRO) {
            setUpClearing();
        }
        endLook();
        lines.clear();
        gp.dialogueManager.clear();
        for (Enemy enemy : practiceSlimes) gp.entities.removeEnemy(enemy);
        practiceSlimes.clear();
        if (lesson != null) gp.entities.removeEnemy(lesson);
        lesson = null;
        if (tutorialSword != null) gp.entities.removeObject(tutorialSword);
        tutorialSword = null;
        gp.enemyShots.clear();
        gp.bulletManager.clearBullets();
        gp.player.heal(gp.player.maxHealth);
        gp.player.combatState = target.ordinal() > Step.TO_SWORD.ordinal() ? CombatState.MELEE : CombatState.RANGE;
        gp.player.debugResetSwapCooldown();
        enter(target);
    }

    private void setUpClearing() {
        if (!targets.isEmpty()) {
            return;
        }
        for (int[] tile : DUMMIES) addTarget(Enemy_TrainingTarget.Kind.DUMMY, tile);
        for (int[] tile : TARGETS) addTarget(Enemy_TrainingTarget.Kind.TARGET, tile);
        if (!gp.entities.objects().contains(marker)) {
            gp.entities.addFreeObject(marker);
        }
        marker.hide();
    }

    private void addTarget(Enemy_TrainingTarget.Kind kind, int[] tile) {
        int col = tile[0], row = tile[1];
        if (col < gp.tileM.getWorldCols() && row < gp.tileM.getWorldRows()) {
            gp.tileM.objectTileNum[col][row] = MapFile.EMPTY;
        }
        targets.add((Enemy_TrainingTarget) gp.entities.addEnemy(new Enemy_TrainingTarget(gp, kind), col, row));
    }

    private int targetHits(boolean melee) {
        int hits = 0;
        for (Enemy_TrainingTarget target : targets) hits += melee ? target.meleeHits() : target.rangedHits();
        return hits;
    }

    private int swapHits() {
        int hits = 0;
        for (Enemy_TrainingTarget target : targets) hits += target.swapHits();
        return hits;
    }

    private void updateMarker() {
        double ts = gp.tileSize;
        if (doneDelay >= 0) {
            marker.hide();
            return;
        }
        switch (step) {
            case SPRINT -> {
                if (reachedRing) marker.hide();
                else marker.point((RING_COL + 0.5) * ts, (RING_ROW + 0.2) * ts);
            }
            case SHOOT -> pointAtNearest(Enemy_TrainingTarget.Kind.TARGET);
            case SWORD_PICKUP -> {
                if (tutorialSword != null) marker.point(tutorialSword.worldX + ts / 2, tutorialSword.worldY - ts * 0.3);
            }
            case STRIKE -> pointAtNearest(Enemy_TrainingTarget.Kind.DUMMY);
            case SWAP_STRIKE -> pointAtNearest(Enemy_TrainingTarget.Kind.DUMMY);
            case SPIKY, REFLECTOR -> {
                if (lesson != null && lesson.alive) marker.point(lesson.worldX + ts / 2, lesson.worldY);
                else marker.hide();
            }
            default -> marker.hide();
        }
    }

    private void pointAtNearest(Enemy_TrainingTarget.Kind kind) {
        targets.stream()
                .filter(target -> target.kind == kind)
                .min(Comparator.comparingDouble(target -> Math.hypot(target.worldX - gp.player.worldX, target.worldY - gp.player.worldY)))
                .ifPresentOrElse(target -> marker.point(target.worldX + gp.tileSize / 2.0, target.worldY), marker::hide);
    }

    private void watchVitals() {
        int vitals = gp.player.health + gp.player.shield();
        if (lastVitals >= 0 && vitals < lastVitals && gp.player.alive && !shieldHintShown) {
            shieldHintShown = true;
            shieldHintTicks = SHIELD_HINT_TICKS;
            say("Careful. You brought very little blood into this place.");
        }
        lastVitals = vitals;
    }

    private void updateLines() {
        if (bytSpeaking() && gp.dialogueManager.isLineFullyVisible()) lineReadTicks++;
        if (lines.isEmpty()) {
            return;
        }
        if (gp.dialogueManager.hasActiveLine() && !(bytSpeaking() && lineReadTicks >= lineReadNeeded)) {
            return;
        }
        String text = lines.poll();
        lineReadTicks = 0;
        lineReadNeeded = 45 + text.length() * 2;
        gp.dialogueManager.showAmbient(bytSpeaker, text, DialogueLine.Priority.HIGH, 2 * text.length() + lineReadNeeded + 90);
    }

    private void say(String text) {
        while (lines.size() >= MAX_WAITING_LINES) lines.poll();
        lines.add(text);
        updateLines();
    }

    public boolean canMove() {
        return !isTutorialLockActive() || step.ordinal() >= Step.MOVE.ordinal();
    }

    public boolean canUseRangedAttack() {
        return !isTutorialLockActive() || step.ordinal() >= Step.SHOOT.ordinal() && step != Step.PRACTICE_CLEARED;
    }

    public boolean canSwitchCombatMode() {
        return !isTutorialLockActive() || step.ordinal() >= Step.TO_SWORD.ordinal() && step != Step.PRACTICE_CLEARED;
    }

    public boolean canUseMeleeAttack() {
        return !isTutorialLockActive() || step.ordinal() >= Step.TO_SWORD.ordinal() && step != Step.PRACTICE_CLEARED;
    }

    public boolean canSwitchWeaponSlot() {
        return !isTutorialLockActive();
    }

    public boolean canPickUpTutorialSword(TutorialSword sword) {
        return !isTutorialLockActive() ||
                step == Step.SWORD_PICKUP && sword == tutorialSword;
    }

    public void onTutorialSwordPickedUp(TutorialSword sword) {
        if (!isTutorialLockActive() || step != Step.SWORD_PICKUP || sword != tutorialSword) {
            return;
        }
        tutorialSword = null;
    }

    public boolean isFightingPracticeSlimes() {
        return isTutorialLockActive() && (step == Step.SPIKY || step == Step.REFLECTOR || step == Step.PRACTICE);
    }

    public void respawnPlayerForPractice() {
        endLook();
        gp.player.setDefaultValues();
        gp.levelManager.placePlayerAtPrologueSpawn();
        lastVitals = -1;
        lastMode = gp.player.combatState;
        lines.clear();
        gp.dialogueManager.clear();
        say("Up. The hunger is patient, and so am I.");
    }

    private Enemy spikySlime() {
        return new Enemy_SpikySlime(gp) {
            @Override
            public HitResult receiveHit(Hit hit) {
                HitResult result = super.receiveHit(hit);
                if (result == HitResult.APPLIED && hit.type() == HitType.MELEE && hit.source() == gp.player && !bladeResisted) {
                    bladeResisted = true;
                    say("Ha. That one laughs at steel.");
                }
                return result;
            }
        };
    }

    private Enemy reflector() {
        return new Enemy_Reflector(gp) {
            @Override
            public HitResult receiveHit(Hit hit) {
                HitResult result = super.receiveHit(hit);
                if (result == HitResult.REFLECTED && !bulletReturned) {
                    bulletReturned = true;
                    say("It gives back what you throw at it. So stop throwing.");
                }
                return result;
            }
        };
    }

    private Enemy spawnLesson(Enemy enemy) {
        int[] tile = openTileNear(RING_COL, RING_ROW);
        Enemy spawned = gp.entities.addEnemy(enemy, tile[0], tile[1]);
        double cx = spawned.worldX + gp.tileSize / 2.0, cy = spawned.worldY + gp.tileSize / 2.0;
        gp.effects.ring(cx, cy, 50, 18, TutorialSword.GLOW, false);
        gp.playSoundEffect(Sound.SLIME_ALERT);
        return spawned;
    }

    private int[] openTileNear(int col, int row) {
        List<int[]> candidates = spawnCandidates();
        candidates.sort(Comparator.comparingDouble(tile -> Math.hypot(tile[0] - col, tile[1] - row)));
        return candidates.isEmpty() ? new int[]{col, row} : candidates.get(0);
    }

    private List<int[]> spawnCandidates() {
        int playerCol = playerCol(), playerRow = playerRow();
        List<int[]> candidates = new ArrayList<>();
        for (int col = 0; col < gp.tileM.getWorldCols(); col++) {
            for (int row = 0; row < gp.tileM.getWorldRows(); row++) {
                int distance = Math.max(Math.abs(col - playerCol), Math.abs(row - playerRow));
                if (distance >= PRACTICE_MIN_DISTANCE_TILES && isOpenTile(col, row) && !hasObjectAt(col, row) && !hasEnemyNear(col, row)) {
                    candidates.add(new int[]{col, row});
                }
            }
        }
        return candidates;
    }

    private void spawnPracticeSlimes() {
        practiceSlimes.clear();
        List<int[]> candidates = spawnCandidates();
        Collections.shuffle(candidates);
        List<Enemy> roster = List.of(
                new Enemy_Slime(gp), new Enemy_Slime(gp),
                new Enemy_SpikySlime(gp), new Enemy_SpikySlime(gp),
                new Enemy_Reflector(gp), new Enemy_Reflector(gp));
        for (int[] tile : candidates) {
            if (practiceSlimes.size() >= roster.size()) {
                break;
            }
            if (hasEnemyNear(tile[0], tile[1])) {
                continue;
            }
            practiceSlimes.add(gp.entities.addEnemy(roster.get(practiceSlimes.size()), tile[0], tile[1]));
        }
        practiceTotal = practiceSlimes.size();
    }

    private boolean hasEnemyNear(int col, int row) {
        for (Enemy enemy : gp.entities.enemies()) {
            if (Math.abs(enemy.worldX / gp.tileSize - col) <= 1 && Math.abs(enemy.worldY / gp.tileSize - row) <= 1) {
                return true;
            }
        }
        return false;
    }

    private int countPracticeSlimesAlive() {
        int alive = 0;
        for (Enemy slime : practiceSlimes) {
            if (slime.alive) {
                alive++;
            }
        }
        return alive;
    }

    private boolean inRing() {
        double cx = (gp.player.worldX + gp.tileSize / 2.0) / gp.tileSize - (RING_COL + 0.5);
        double cy = (gp.player.worldY + gp.tileSize / 2.0) / gp.tileSize - (RING_ROW + 0.5);
        return Math.hypot(cx, cy) <= RING_RADIUS_TILES;
    }

    private boolean isTutorialLockActive() {
        return gp.gameState == GameState.PLAYING &&
                gp.storyFlags.isIntroCutsceneCompleted() &&
                !gp.storyFlags.isPrologueTutorialCompleted();
    }

    private void spawnTutorialSword() {
        if (tutorialSword != null) {
            return;
        }
        int playerCol = playerCol(), playerRow = playerRow();
        for (int[] offset : DEFAULT_SWORD_OFFSETS) {
            int col = playerCol + offset[0], row = playerRow + offset[1];
            if (isOpenTile(col, row) && !hasObjectAt(col, row)) {
                tutorialSword = (TutorialSword) gp.entities.addObject(new TutorialSword(), col, row);
                tutorialSword.appear(gp);
                return;
            }
        }
        tutorialSword = (TutorialSword) gp.entities.addObject(new TutorialSword(), playerCol, playerRow);
        tutorialSword.appear(gp);
    }

    private boolean isOpenTile(int col, int row) {
        if (col < 0 || row < 0 || col >= gp.tileM.getWorldCols() || row >= gp.tileM.getWorldRows()) {
            return false;
        }
        return !gp.tileM.isCollision(col, row);
    }

    private boolean hasObjectAt(int col, int row) {
        int worldX = col * gp.tileSize;
        int worldY = row * gp.tileSize;
        for (int i = 0; i < gp.entities.objects().size(); i++) {
            if (gp.entities.objects().get(i).worldX == worldX &&
                    gp.entities.objects().get(i).worldY == worldY) {
                return true;
            }
        }
        return false;
    }

    private int playerCol() {
        return Math.floorDiv(gp.player.worldX + gp.tileSize / 2, gp.tileSize);
    }

    private int playerRow() {
        return Math.floorDiv(gp.player.worldY + gp.tileSize / 2, gp.tileSize);
    }

    private String key(Action action) {
        return gp.controls.keyName(action);
    }

    private String moveKeys() {
        return key(Action.MOVE_UP) + " " + key(Action.MOVE_LEFT) + " " + key(Action.MOVE_DOWN) + " " + key(Action.MOVE_RIGHT);
    }

    private String aimKeys() {
        return gp.controls.aimKeys().replace("the ", "").toUpperCase(java.util.Locale.ROOT);
    }

    private boolean shouldRun() {
        return gp.gameState == GameState.PLAYING &&
                gp.storyFlags.isIntroCutsceneCompleted() &&
                !gp.storyFlags.isPrologueTutorialCompleted() &&
                !gp.storySequenceManager.isActive();
    }

    private boolean hasMovementInput() {
        return gp.keyH.upPressed ||
                gp.keyH.downPressed ||
                gp.keyH.leftPressed ||
                gp.keyH.rightPressed;
    }
}
