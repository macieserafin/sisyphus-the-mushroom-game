package main;

import audio.AudioDirector;
import audio.Sound;
import debug.DebugSettings;
import debug.ModMenu;
import input.KeyHandler;
import progression.MushroomWallet;
import progression.Progression;
import progression.Relics;
import save.GameSaves;
import settings.AudioSettings;
import settings.ComfortSettings;
import settings.DeveloperSettings;
import settings.ControlSettings;
import settings.VisualSettings;
import ui.ChoiceMenu;
import ui.DisplayManager;
import ui.OptionsMenu;
import ui.PauseMenu;
import ui.QuestMenu;
import ui.ShopMenu;
import ui.SkillTreeMenu;
import ui.TitleMenu;
import ui.UI;

import dialogue.DialogueLine;
import dialogue.DialogueManager;
import dialogue.DialogueSpeaker;
import entity.Entity;
import entity.Player;
import entity.anim.SpriteSheet;
import entity.anim.WeaponSprite;
import entity.combat.Hit;
import entity.combat.HitType;
import entity.enemy.Enemy;
import entity.npc.NPC;
import level.AssetSetter;
import level.LevelManager;
import object.SuperObject;
import save.SaveStore;
import save.Settings;
import story.PrologueTutorialManager;
import story.QuestLog;
import story.StoryFlags;
import story.StorySequenceManager;
import story.StorySequences;
import tile.TileManager;
import world.combat.BulletManager;
import world.render.Ambience;
import world.render.ScreenFx;
import world.CollisionChecker;
import world.render.EffectsManager;
import world.combat.EnemyShotManager;
import world.render.Lighting;
import world.WorldEntities;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class GamePanel extends JPanel implements Runnable {
    public final int originalTitleSize = 16;
    public final int scale = 3;

    public final int tileSize = originalTitleSize * scale;
    public final int maxScreenCol = 16;
    public final int maxScreenRow = 12;
    public final int screenWidth = tileSize * maxScreenCol;
    public final int screenHeight = tileSize * maxScreenRow;

    public final int maxWorldCol = 50;
    public final int maxWorldRow = 50;

    int FPS = 60;

    public final Object frameLock = new Object();

    // where the settings and the three save slots live; -Dsisyphus.saveDir=memory keeps them in memory (tests)
    public final SaveStore store = SaveStore.createDefault();
    public final Settings settings = Settings.load(store);
    public final ComfortSettings comfort = new ComfortSettings(settings);
    public final VisualSettings visuals = new VisualSettings(settings);
    public final DeveloperSettings developer = new DeveloperSettings(settings);
    public GameSaves saves;

    public KeyHandler keyH = new KeyHandler(this);
    private boolean restartAfterDeathPending = false;
    private boolean tutorialRespawnPending = false;
    private volatile boolean prologueSkipRequested = false;
    private boolean villageAwakeningPending = false;

    private static final DialogueSpeaker BYT_VOICE = new DialogueSpeaker("BYT", null, new Color(190, 80, 230));
    private static final String[] WAKE_UP_TAUNTS = {
            "Back already? The mushroom spat you out again.",
            "Again. You are very good at that.",
            "Every time you wake up, you are a little less you.",
            "The village loves a regular.",
            "I counted. That was not your best death.",
    };
    private static final String[] BOSS_RETRY_TAUNTS = {
            "Again? The King remembers your face.",
            "Stubborn. I like stubborn.",
            "Go on. Feed him another one.",
    };
    private final Random random = new Random();
    private boolean bossRetryAvailable = false;
    private int deathChoice = 0;
    Sound se = new Sound();

    public CollisionChecker cChecker = new CollisionChecker(this);
    public AssetSetter aSetter = new AssetSetter(this);
    public UI ui = new UI(this);
    public TitleMenu titleMenu = new TitleMenu(this);
    public DialogueManager dialogueManager = new DialogueManager(this);
    public StoryFlags storyFlags = new StoryFlags();
    public QuestLog questLog = new QuestLog();
    private final ArrayDeque<String> questNotices = new ArrayDeque<>();
    public QuestMenu questMenu = new QuestMenu(this);
    public final ui.InventoryMenu inventory = new ui.InventoryMenu(this);
    public SkillTreeMenu skillTreeMenu = new SkillTreeMenu(this);
    public ModMenu modMenu = new ModMenu(this);
    public DisplayManager display = new DisplayManager(this);
    private final world.render.BrightnessFilter brightnessFilter = new world.render.BrightnessFilter();
    public AudioSettings audio = new AudioSettings(this);
    public ControlSettings controls = new ControlSettings(settings);
    public OptionsMenu optionsMenu = new OptionsMenu(this);
    public PauseMenu pauseMenu = new PauseMenu(this);
    public StorySequenceManager storySequenceManager = new StorySequenceManager(this);
    public PrologueTutorialManager prologueTutorialManager = new PrologueTutorialManager(this);
    Thread gameThread;
    public TileManager tileM = new TileManager(this);
    public WorldEntities entities = new WorldEntities(this);
    public BulletManager bulletManager = new BulletManager(this);
    public EffectsManager effects = new EffectsManager(this);
    public final ScreenFx screenFx = new ScreenFx(this);
    private static final int TRANSITION_FRAMES = 26;
    private String transitionMap = "";
    private int transitionFrames;
    private double viewX, viewY, viewScale;
    private int bufferPixelSize = 1;
    private VolatileImage volatileBuffer;
    private BufferedImage softBuffer;
    private final List<Entity> drawOrder = new ArrayList<>();
    private static final Comparator<Entity> FEET_ORDER = Comparator.comparingInt(e -> e.worldY + e.solidArea.y + e.solidArea.height);
    public final Ambience ambience = new Ambience(this);
    public final Lighting lighting = new Lighting(this);
    public EnemyShotManager enemyShots = new EnemyShotManager(this);
    public LevelManager levelManager = new LevelManager(this);
    public DebugSettings debugSettings = new DebugSettings();
    public MushroomWallet wallet = new MushroomWallet();
    public Progression progression = new Progression();
    public ShopMenu shopMenu = new ShopMenu(this);
    private int hitStopFrames = 0;
    private boolean debugCrash;

    public Player player = new Player(this, keyH);

    public final level.Campaign campaign = new level.Campaign(this);
    public final level.VillageProgress village = new level.VillageProgress(this);
    public final level.ForestProgress forest = new level.ForestProgress(this);
    public final Relics relics = new Relics(this);
    public final ChoiceMenu choiceMenu = new ChoiceMenu(this);

    public final ui.MinimapView minimapView = new ui.MinimapView(settings);
    public final level.Exploration exploration = new level.Exploration();
    public final world.render.SceneCamera sceneCamera = new world.render.SceneCamera(this);
    public final ui.NarrativeView narrativeView = new ui.NarrativeView(this);
    public final ui.TitleCard titleCard = new ui.TitleCard(this);
    public final ui.StartupScreen startupScreen = new ui.StartupScreen(this);
    public final ui.DeveloperNote developerNote = new ui.DeveloperNote(this);
    public final story.NarrativeDirector narrative = new story.NarrativeDirector(this);
    public final level.ChapterOne chapterOne = new level.ChapterOne(this);
    public final story.SkillLesson skillLesson = new story.SkillLesson(this);
    public final ui.WorldMapMenu worldMap = new ui.WorldMapMenu(this);

    public final AudioDirector audioDirector = new AudioDirector(this);
    public GameState gameState;

    public GamePanel() {
        this.setPreferredSize(new Dimension(display.windowedWidth(), display.windowedHeight()));
        this.setBackground(Color.black);
        this.setDoubleBuffered(true);
        this.addKeyListener(keyH);
        this.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                synchronized (frameLock) {
                    leaveWindow();
                }
            }
        });
        this.setFocusable(true);
        // Let TAB reach the key handler instead of moving keyboard focus.
        this.setFocusTraversalKeysEnabled(false);
        se.bind(audioDirector.mixer());
        saves = new GameSaves(this);
        wallet.setOnChange(saves::requestProgressSave);
        progression.setOnChange(saves::requestProgressSave);
        questLog.setRewardHandler((mushrooms,xp) -> {
            wallet.collect(mushrooms);
            progression.gainExperience(xp);
        });
        questLog.setOnChange(saves::requestProgressSave);
    }

    public void clearQuestNotices() { questNotices.clear();questLog.drainNotices();ui.messageOn=false; }
    public void setupGame(){
        gameState = GameState.MENU;
        applyAudioSettings();
        audioDirector.start();
        titleMenu.refresh();

    }

    // Starts playing a save slot: an empty slot is a new game, a filled one resumes in the village
    // (or restarts the prologue when it was not finished).
    public void startSlot(int slot, boolean fresh) {
        boolean resume = !fresh && saves.load(slot);
        if (!resume) {
            saves.startNew(slot);
        }
        storySequenceManager.cancel();
        dialogueManager.clear();
        questNotices.clear();
        villageAwakeningPending = false;
        restartAfterDeathPending = false;
        tutorialRespawnPending = false;
        prologueSkipRequested = false;
        hitStopFrames = 0;
        keyH.clearGameplayInput();
        ui.clearBlink();
        prologueTutorialManager = new PrologueTutorialManager(this);
        player.setDefaultValues();
        player.resetLoadout();
        if (resume && storyFlags.isPrologueBytEncounterCompleted()) {
            gameState = GameState.PLAYING;
            saves.resumeWorld();
            narrative.resume();
            playAreaMusic();
            ui.showMessage("Welcome back");
        } else {
            storyFlags = new StoryFlags();
            startNewGame();
        }
    }

    public void applyAudioSettings() {
        audioDirector.update(0);
    }

    public void startNewGame() {
        levelManager.loadPrologue();

        gameState = GameState.PLAYING;

        if (!storyFlags.isIntroCutsceneCompleted()) {
            storySequenceManager.start(StorySequences.openingIntro(this));
        } else {
            playMusic(Sound.BACKGROUND);
        }
    }

    public void startGameThread() {
        CrashReport.install(this);
        gameThread = new Thread(this, "game");
        gameThread.start();
    }

    @Override
    public void run() {
        try { runLoop(); } finally { audioDirector.close(); }
    }

    private void runLoop() {
        final long tickNanos = 1_000_000_000L / FPS;
        final int maxCatchUpTicks = 5;
        long nextTick = System.nanoTime();
        long statsStart = nextTick;
        int ticks = 0;
        int frames = 0;

        while (gameThread != null) {
            int updates = 0;
            while (System.nanoTime() - nextTick >= 0 && updates < maxCatchUpTicks) {
                synchronized (frameLock) {
                    update();
                }
                nextTick += tickNanos;
                updates++;
            }
            if (updates == maxCatchUpTicks && System.nanoTime() - nextTick >= 0) {
                nextTick = System.nanoTime();
            }

            if (updates > 0) {
                repaint();
                ticks += updates;
                frames++;
            }

            long now = System.nanoTime();
            if (now - statsStart >= 1_000_000_000L) {
                if (debugSettings.isOverlayEnabled()) {
                }
                ticks = 0;
                frames = 0;
                statsStart = now;
            }

            long sleepNanos = nextTick - System.nanoTime();
            if (sleepNanos > 2_000_000L) {
                try {
                    Thread.sleep((sleepNanos - 1_000_000L) / 1_000_000L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            } else if (sleepNanos > 0) {
                Thread.yield();
            }
        }
    }

    private Runnable blinkTravel;
    private int blinkTravelTick;

    public boolean isBlinkTransition() { return blinkTravel != null; }

    public void blinkTransition(Runnable destination) {
        if (blinkTravel != null) return;
        audioDirector.dialogueEffect(Sound.TRANSITION);
        blinkTravel = destination;
        blinkTravelTick = 0;
        keyH.clearGameplayInput();
        player.beginScriptedHold();
        ui.blink(12, 12, 24);
    }

    public void update() {
        try { updateWorld(); } finally { audioDirector.update(); }
    }

    private void updateWorld() {
        if (debugCrash) throw new IllegalStateException("Crash report test from the developer menu");
        saves.tick();
        if (startupScreen.active()) { startupScreen.update(); return; }
        if (developerNote.visible()) { developerNote.update(); return; }
        if (blinkTravel != null) {
            ui.update(); effects.update();
            if (++blinkTravelTick == 14) {
                blinkTravel.run();
                player.beginScriptedHold();
            }
            if (blinkTravelTick >= 48) {
                blinkTravel = null;
                if(!campaign.rebirthing())player.endScriptedHold();
                keyH.clearGameplayInput();
            }
            return;
        }
        if (gameState == GameState.MOD_MENU) return;
        if (narrativeView.modal()) { ui.update();narrativeView.tick(); return; }
        if (narrativeView.reading() && !narrative.busy()) { ui.update();narrativeView.tick(); return; }
        if (gameState != GameState.MENU) { narrativeView.tick(); titleCard.update(); }
        if (gameState == GameState.MAP) return;
        if (gameState == GameState.INVENTORY) return;
        if (gameState == GameState.CHOICE) { choiceMenu.update(); return; }
        if (gameState == GameState.MOD_MENU) return;
        if (gameState == GameState.MENU) {
            titleMenu.update();
            return;
        }

        if (gameState == GameState.PAUSED) {
            pauseMenu.update();
            return;
        }
        if (gameState == GameState.SHOP) {
            shopMenu.update();
            return;
        }
        if (gameState == GameState.QUESTS) {
            questMenu.update();
            return;
        }
        if (gameState == GameState.SKILLS) {
            skillTreeMenu.update();
            return;
        }
        questLog.sync(this);
        questNotices.addAll(questLog.drainNotices());
        if (!ui.messageOn && !questNotices.isEmpty() && gameState == GameState.PLAYING && !skillLesson.active()) {
            String notice = questNotices.poll();
            ui.showMessage(notice);
            if (notice.startsWith("Quest complete")) {
                playSoundEffect(Sound.QUEST_DONE);
            } else if (notice.startsWith("New quest")) {
                playSoundEffect(Sound.QUEST_START);
            }
        }

        if (prologueSkipRequested) {
            prologueSkipRequested = false;
            skipPrologue();
        }
        if (villageAwakeningPending && !storySequenceManager.isActive()) {
            villageAwakeningPending = false;
            narrative.begin();
        }
        if (restartAfterDeathPending) {
            restartAfterDeathPending = false;
            restartAfterDeath();
        }
        if (tutorialRespawnPending) {
            tutorialRespawnPending = false;
            keyH.clearGameplayInput();
            prologueTutorialManager.respawnPlayerForPractice();
        }

        ui.update();
        dialogueManager.update();
        storySequenceManager.update();
        sceneCamera.tick();
        skillLesson.tick();
        narrative.tick();
        chapterOne.tick();
        if (narrativeView.modal()) return;

        if (storySequenceManager.isActive() || narrative.busy()) {
            return;
        }

        if (campaign.rebirthing()) {
            effects.update(); campaign.tick(); return;
        }

        if (gameState == GameState.PLAYING) {
            if (hitStopFrames > 0) {
                hitStopFrames--;
                return;
            }

            prologueTutorialManager.update();
            if (storySequenceManager.isActive()) {
                return;
            }
            player.update();
            if(campaign.started()&&!player.alive) {
                for(Enemy enemy:new ArrayList<>(entities.enemies()))if(!enemy.alive)enemy.handleDeathOnce();
                effects.update();return;
            }
            narrative.tickClock();
            narrative.discoverViewport();
            if (storySequenceManager.isActive()) {
                return;
            }
            bulletManager.update();
            enemyShots.update();
            effects.update();
            lighting.update();
            ambience.update();
            screenFx.update();
            if (storySequenceManager.isActive()) {
                return;
            }

            // A copy, because a door that finishes opening loads another map and replaces the list.
            for (SuperObject object : new ArrayList<>(entities.objects())) {
                object.update(this);
            }

            List<NPC> npcs = entities.npcs();
            for(int i = 0; i < npcs.size(); i++) {
                NPC npc = npcs.get(i);
                npc.update();
            }

            List<Enemy> enemies = entities.enemies();
            int enemyCount = enemies.size();
            for(int i = 0; i < enemyCount; i++) {
                Enemy enemy = enemies.get(i);
                if (enemy.alive && !debugSettings.areEnemiesFrozen()) {
                    enemy.update();
                } else if (!enemy.alive) {
                    enemy.handleDeathOnce();
                    enemy.updateDeathAnimation();
                    entities.markDeadEnemyCleanupNeeded();
                }
            }
            entities.cleanupDeadEnemies();
            campaign.tick();
            level.ForestScenes.tick(this);
        }
    }

    public void paintComponent(Graphics g) {
        synchronized (frameLock) {
            paintFrame(g);
        }
        Toolkit.getDefaultToolkit().sync();
    }

    private void paintFrame(Graphics g) {
        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g;
        if (!computeView()) {
            return;
        }
        boolean sharp = visuals.scaling() == VisualSettings.Scaling.SHARP
                && Math.abs(bufferPixelSize / deviceScale() - viewScale * scale) > 1e-6;
        if (sharp) {
            paintThroughBuffer(g2, true);
        } else if (visuals.brightness() != 100 || screenFx.active() && !visuals.reduceMotion()) {
            paintThroughBuffer(g2, false);
        } else {
            applyUiTransform(g2);
            renderScene(g2);
        }
        g2.dispose();
    }

    private void paintThroughBuffer(Graphics2D g2, boolean smooth) {
        int width = nativeWidth() * bufferPixelSize;
        int height = nativeHeight() * bufferPixelSize;
        Image buffer = frameBuffer(width, height, smooth && visuals.brightness() == 100);
        Graphics2D bg = (Graphics2D) buffer.getGraphics();
        bg.setColor(Color.BLACK);
        bg.fillRect(0, 0, width, height);
        bg.scale(bufferPixelSize / (double) scale, bufferPixelSize / (double) scale);
        bg.clipRect(0, 0, screenWidth, screenHeight);
        renderScene(bg);
        bg.dispose();
        if (buffer instanceof BufferedImage image && screenFx.active() && !visuals.reduceMotion()) {
            screenFx.apply(image, bufferPixelSize / (double) scale);
        }
        if (buffer instanceof BufferedImage image) {
            brightnessFilter.apply(image, visuals.brightness());
        }
        g2.translate(viewX, viewY);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, smooth
                ? RenderingHints.VALUE_INTERPOLATION_BILINEAR : RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g2.drawImage(buffer, 0, 0, (int) Math.round(screenWidth * viewScale), (int) Math.round(screenHeight * viewScale), null);
    }

    private Image frameBuffer(int width, int height, boolean accelerated) {
        GraphicsConfiguration config = getGraphicsConfiguration();
        if (accelerated && config != null) {
            if (volatileBuffer == null || volatileBuffer.getWidth() != width || volatileBuffer.getHeight() != height
                    || volatileBuffer.validate(config) == VolatileImage.IMAGE_INCOMPATIBLE) {
                volatileBuffer = config.createCompatibleVolatileImage(width, height);
            }
            return volatileBuffer;
        }
        if (softBuffer == null || softBuffer.getWidth() != width || softBuffer.getHeight() != height) {
            softBuffer = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        }
        return softBuffer;
    }

    private void renderScene(Graphics2D g2) {
        renderWorld(g2);
        if (!startupScreen.active()) developerNote.draw(g2);
    }

    private void renderWorld(Graphics2D g2) {
        g2.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
        );
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        if (startupScreen.active()) {
            startupScreen.draw(g2);
            return;
        }
        if (gameState == GameState.MENU || gameState == GameState.CUTSCENE
                || storySequenceManager.isVisualNovelSequenceActive()) {
            if (gameState == GameState.MENU) {
                titleMenu.draw(g2);
            } else {
                ui.draw(g2);
            }
            return;
        }

        player.updateCamera();
        int shakeX = effects.shakeX();
        int shakeY = effects.shakeY();

        Graphics2D screenGraphics=g2;
        g2=(Graphics2D)g2.create();
        sceneCamera.frameRoom(g2);
        g2.translate(shakeX, shakeY);
        tileM.draw(g2);
        effects.drawGround(g2);

        narrative.stage.draw(g2);
        for(SuperObject object : entities.objects()) {
            object.draw(g2, this);
        }
        drawOrder.clear();
        drawOrder.addAll(entities.npcs());
        drawOrder.addAll(entities.enemies());
        drawOrder.add(player);
        drawOrder.sort(FEET_ORDER);
        for(Entity entity : drawOrder) {
            if (entity == player) {
                player.draw(g2);
            } else {
                entity.draw(g2);
            }
        }

        tileM.drawOverhead(g2);
        bulletManager.draw(g2);
        enemyShots.draw(g2);
        player.drawProjectileCore(g2);
        ambience.drawLow(g2);
        lighting.draw(g2);
        level.ForestScenes.drawTargets(g2,this);
        ambience.drawGlow(g2);

        for(Enemy enemy : entities.enemies()) {
            enemy.drawOverlay(g2);
        }
        effects.drawOver(g2);
        g2.dispose();
        g2=screenGraphics;
        effects.drawScreen(g2);
        drawMapTransition(g2);

        ui.draw(g2);
    }

    private void drawMapTransition(Graphics2D g2) {
        String path = tileM.currentMapPath();
        if (!path.equals(transitionMap)) {
            transitionMap = path;
            transitionFrames = TRANSITION_FRAMES;
        }
        if (transitionFrames <= 0) {
            return;
        }
        float t = transitionFrames / (float) TRANSITION_FRAMES;
        Composite old = g2.getComposite();
        g2.setComposite(AlphaComposite.SrcOver.derive(t * t));
        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, screenWidth, screenHeight);
        g2.setComposite(old);
        transitionFrames--;
    }

    private int nativeWidth() {
        return screenWidth / scale;
    }

    private int nativeHeight() {
        return screenHeight / scale;
    }

    private double deviceScale() {
        GraphicsConfiguration config = getGraphicsConfiguration();
        return config == null ? 1.0 : Math.max(1.0, config.getDefaultTransform().getScaleX());
    }

    private boolean computeView() {
        double device = deviceScale();
        double width = getWidth();
        double height = getHeight();
        double fit = Math.min(width / nativeWidth(), height / nativeHeight());
        if (fit <= 0) {
            return false;
        }
        int whole = (int) Math.min(width * device / nativeWidth(), height * device / nativeHeight());
        bufferPixelSize = Math.max(1, whole);
        double artPixel = visuals.scaling() == VisualSettings.Scaling.PIXEL_PERFECT && whole >= 1 ? whole / device : fit;
        viewScale = artPixel / scale;
        viewX = Math.floor((width - nativeWidth() * artPixel) / 2 * device) / device;
        viewY = Math.floor((height - nativeHeight() * artPixel) / 2 * device) / device;
        return true;
    }

    public boolean applyUiTransform(Graphics2D g2) {
        if (viewScale <= 0 && !computeView()) {
            return false;
        }
        g2.translate(viewX, viewY);
        g2.scale(viewScale, viewScale);
        g2.clipRect(0, 0, screenWidth, screenHeight);
        return true;
    }

    public void playMusic(int i) {
        // The live scene chooses the track; legacy callers remain valid.
        audioDirector.update(0);
    }

    public void debugCrash() {
        debugCrash = true;
    }

    private void leaveWindow() {
        keyH.releaseAll();
        boolean scene = narrative.busy() || storySequenceManager.isActive() || narrativeView.modal()
                || narrativeView.documentVisible();
        boolean moving = isBlinkTransition() || campaign.rebirthing() || campaign.victoryInProgress();
        if (gameState == GameState.PLAYING && player.alive && !scene && !moving) pauseGame();
    }

    public void pauseGame() {
        keyH.clearGameplayInput();
        pauseMenu.open();
        gameState = GameState.PAUSED;
        pauseMusic(0);
    }

    public void resumeGame() {
        keyH.clearGameplayInput();
        gameState = GameState.PLAYING;
        playAreaMusic();
    }

    // Kept as the pause-menu entry point; active expeditions preserve their world.
    public void quitWithoutSaving() {
        if(campaign.started()&&saves.isActive()&&!forest.isPreview()&&!saves.saveProgress())return;
        saves.abandon();
        returnToTitle();
    }

    public void returnToTitle() {
        if(campaign.started()&&saves.isActive()&&!forest.isPreview()&&!saves.saveProgress())return;
        saves.deactivate();
        skillLesson.reset();
        storySequenceManager.cancel();
        dialogueManager.clear();
        se.stopAllEffects();

        storyFlags = new StoryFlags();
        prologueTutorialManager = new PrologueTutorialManager(this);
        questLog.reset();
        questNotices.clear();
        villageAwakeningPending = false;
        restartAfterDeathPending = false;
        tutorialRespawnPending = false;
        prologueSkipRequested = false;
        hitStopFrames = 0;

        levelManager.clearLevel();
        keyH.clearGameplayInput();
        player.setDefaultValues();
        player.resetLoadout();
        gameState = GameState.MENU;
        titleMenu.refresh();
    }

    public void pauseMusic(int i) {
        audioDirector.update(0);
    }

    public void playAreaMusic() {
        if (gameState == GameState.CUTSCENE) {
            return;
        }

        audioDirector.update(0);
    }

    public Sound soundEffects() {
        return se;
    }

    public void playSoundEffect(int i) {
        se.playEffect(i);
    }

    public void playSoundEffectOf(int... variants) {
        playSoundEffect(variants[random.nextInt(variants.length)]);
    }

    public void enterCutsceneMode() {
        ui.resetVisualNovelScene();
        keyH.clearGameplayInput();
        se.stopAllEffects();
        gameState = GameState.CUTSCENE;


    }

    public void exitCutsceneMode(GameState nextState) {
        keyH.clearGameplayInput();
        gameState = nextState == null || nextState == GameState.CUTSCENE
                ? GameState.PLAYING
                : nextState;

        if (gameState == GameState.PLAYING) {
            playAreaMusic();
        }
    }

    public void requestVillageAwakening() {
        villageAwakeningPending = true;
    }

    // Called from the key thread; the skip itself runs at the start of the next update.
    public void requestPrologueSkip() {
        prologueSkipRequested = true;
    }

    private void skipPrologue() {
        if (storyFlags.isPrologueBytEncounterCompleted()) {
            return;
        }
        storySequenceManager.cancel();
        dialogueManager.clear();
        storyFlags.completeIntroCutscene();
        storyFlags.completePrologueTutorial();
        storyFlags.startPrologueBytEncounter();
        storyFlags.completePrologueBytEncounter();
        villageAwakeningPending = false;
        restartAfterDeathPending = false;
        tutorialRespawnPending = false;
        hitStopFrames = 0;
        keyH.clearGameplayInput();
        ui.clearBlink();
        player.setDefaultValues();
        player.resetLoadout();
        gameState = GameState.PLAYING;
        levelManager.loadHub();
        ui.showMessage("Prologue skipped");
    }

    // Dying to BYT in the prologue skips the death screen and goes straight to his lines.
    // The restart waits for the next update so it doesn't run in the middle of the hit that killed the player.
    public void onPlayerDied() {
        if (isPrologueBytEncounterActive()) {
            restartAfterDeathPending = true;
            return;
        }
        if (prologueTutorialManager.isFightingPracticeSlimes()) {
            tutorialRespawnPending = true;
            return;
        }
        deathChoice=0;
        if(campaign.started()){restartAfterDeathPending=true;return;}
        bossRetryAvailable = true;
        gameState = GameState.DEAD;
    }

    // Every campaign defeat offers rebirth or exit, with no separate boss retry.
    public boolean canRetryBoss() {
        return bossRetryAvailable;
    }

    public int deathChoice() {
        return deathChoice;
    }

    public void moveDeathChoice(int delta) {
        deathChoice = Math.floorMod(deathChoice + delta, 2);
        playSoundEffect(Sound.UI_MOVE);
    }

    private boolean isPrologueBytEncounterActive() {
        return storyFlags.isPrologueBytEncounterStarted() && !storyFlags.isPrologueBytEncounterCompleted();
    }

    public void restartAfterDeath() {
        keyH.clearGameplayInput();
        hitStopFrames = 0;

        if (isPrologueBytEncounterActive()) {
            player.setDefaultValues();
            gameState = GameState.PLAYING;
            storySequenceManager.start(StorySequences.prologueBytPlayerFell(this));
            return;
        }

        if (deathChoice == 1) {
            returnToTitle();
            java.awt.Window window = SwingUtilities.getWindowAncestor(this);
            if (window != null) window.dispatchEvent(new java.awt.event.WindowEvent(window, java.awt.event.WindowEvent.WINDOW_CLOSING));
            return;
        }
        storySequenceManager.cancel(); dialogueManager.clear(); ui.clearBlink();
        bossRetryAvailable = false;
        if(campaign.started()) {
            if(!forest.isPreview()&&!saves.saveProgress()) {
                bossRetryAvailable=true;gameState=GameState.DEAD;return;
            }
            gameState=GameState.PLAYING;
            blinkTransition(()->{
                if(saves.respawn()){gameState=GameState.PLAYING;playAreaMusic();}
                else {bossRetryAvailable=true;gameState=GameState.DEAD;}
            });
        } else if(saves.respawn()){gameState=GameState.PLAYING;playAreaMusic();}
    }

    public void debugDamageActiveBoss(int damage) {
        Enemy boss = levelManager.getActiveBoss();
        if (boss == null) {
            return;
        }
        boss.receiveHit(new Hit(damage, HitType.MELEE, null, player.worldX, player.worldY, 0, null));
    }

    public enum DebugDestination { BYT, TUTORIAL, LOBBY, SLIME_KING }

    public void debugTeleport(DebugDestination destination) {
        storySequenceManager.cancel();
        dialogueManager.clear();
        villageAwakeningPending = false;
        restartAfterDeathPending = false;
        tutorialRespawnPending = false;
        prologueSkipRequested = false;
        bossRetryAvailable = false;
        hitStopFrames = 0;
        skillLesson.reset();
        keyH.clearGameplayInput();
        ui.clearBlink();
        ui.messageOn = false;
        player.setDefaultValues();
        storyFlags = new StoryFlags();
        storyFlags.completeIntroCutscene();
        prologueTutorialManager = new PrologueTutorialManager(this);
        gameState = GameState.PLAYING;
        if (destination != DebugDestination.TUTORIAL) {
            storyFlags.completePrologueTutorial();
            storyFlags.startPrologueBytEncounter();
            if (destination != DebugDestination.BYT) storyFlags.completePrologueBytEncounter();
        }
        switch (destination) {
            case BYT -> levelManager.enterPrologueBytArena();
            case TUTORIAL -> { levelManager.loadPrologue(); playAreaMusic(); }
            case LOBBY -> levelManager.loadHub();
            case SLIME_KING -> levelManager.debugEnterSlimeKingArena();
        }
        player.updateCamera();
    }

    public void debugClearProjectiles() {
        bulletManager.clearBullets();
        enemyShots.clear();
        for (Enemy enemy : entities.enemies()) {
            if (enemy instanceof entity.enemy.Enemy_BYT byt) byt.debugClearAttacks();
        }
    }

    public void debugToggleGodMode() {
        debugSettings.toggleGodMode();
        if (debugSettings.isGodMode()) {
            player.health = player.maxHealth;
            if (levelManager.getActiveBoss() instanceof entity.enemy.Enemy_BYT byt) byt.debugCancelExecution();
        }
    }

    public void debugReloadArt() {
        try {
            int sheets = SpriteSheet.reloadAll();
            int weapons = WeaponSprite.reloadAll();
            ui.showMessage("Art reloaded: " + sheets + " sheets, " + weapons + " weapons");
        } catch (RuntimeException e) {
            ui.showMessage("Art reload failed: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public void startHitStop(int frames) {
        hitStopFrames = Math.max(hitStopFrames, frames);
    }
}
