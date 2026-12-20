package ui;

import audio.Sound;
import entity.npc.NPC;
import main.GamePanel;
import main.GameState;
import progression.Skill;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedQueue;

public class SkillTreeMenu {
    private static final int P = UiSkin.P;
    private static final int COL_W = 108;
    private static final int FIRST_ROW_Y = 192;
    private static final int ROW_H = 80;
    private static final int RADIUS = SkillTreeArt.BULB * P / 2;
    private static final int ROOT_Y = 126;
    private static final int LABEL_Y = 387;
    private static final int DETAILS_Y = 402;
    private static final int DETAILS_W = 648;
    private static final int DETAILS_H = 120;

    private static final int GROW_TICKS = 62;
    private static final int CELEBRATE_TICKS = 78;
    private static final int LIGHT_TICKS = 30;

    private static final Color GOLD = new Color(0xF0B848);
    private static final Color GOLD_LIGHT = new Color(0xFFE9AE);
    private static final Color GOLD_DARK = new Color(0x8A6234);
    private static final Color SPORE = new Color(0x6EE0C0);
    private static final Color STRAND = new Color(0xA88A70);
    private static final Color STRAND_DARK = new Color(0x2A1D1E);
    private static final Color STRAND_SEALED = new Color(0x5E5464);
    private static final Color HAIR = new Color(0x5E483E);
    private static final Color MIST = new Color(0x8A86A0);
    private static final Color INK = new Color(0x0C080A);

    private record Node(Skill skill, double col, int row, int parent, int secondParent, int sink) {
        boolean sealed() {
            return skill == null;
        }
    }

    private record Link(int child, SkillTreeArt.Strand strand) {
    }

    private static final int ROOT = 0;
    private static final List<Node> NODES = List.of(
            new Node(null, 0, 0, -1, -1, 0),
            new Node(Skill.ROLL, -2.6, 1, ROOT, -1, 3),
            new Node(Skill.DASH, -1.4, 1, ROOT, -1, -3),
            new Node(null, -2, 2, 1, 2, 3),
            new Node(null, -2, 3, 3, -1, 0),
            new Node(Skill.PROJECTILE_CUT, 0, 1, ROOT, -1, 0),
            new Node(Skill.PROJECTILE_REFLECT, 0, 2, 5, -1, 0),
            new Node(null, 0, 3, 6, -1, 0),
            new Node(null, 2, 1, ROOT, -1, 0),
            new Node(null, 2, 2, 8, -1, 3),
            new Node(null, 2, 3, 9, -1, 0)
    );

    private record Branch(String name, int col) {
    }

    private static final List<Branch> BRANCHES = List.of(new Branch("MOVEMENT", -2), new Branch("BLADE", 0), new Branch("GUN", 2));

    private final GamePanel gp;
    private final ConcurrentLinkedQueue<Integer> pressedKeys = new ConcurrentLinkedQueue<>();
    private final Font titleFont = UiFonts.of(Font.BOLD, 19);
    private final Font textFont = UiFonts.of(Font.PLAIN, 14);
    private final Font smallFont = UiFonts.of(Font.BOLD, 12);

    private List<Link> links;
    private NPC trainer;
    private int selected = 1;
    private String feedback = "";
    private boolean feedbackBad;
    private int tick;
    private int growTick = GROW_TICKS;
    private int celebrateTick = -1;
    private int celebrated = -1;
    private Skill pendingLesson;
    private double cursorX, cursorY;

    public SkillTreeMenu(GamePanel gp) {
        this.gp = gp;
    }

    public void open(NPC trainer) {
        if(!gp.forest.trainingOpen()){if(gp.narrative.enabled())gp.campaign.say("skills.locked","Kuro");else gp.campaign.say("forest.dojo.pending","");return;}
        show(trainer, 1);
        growTick = gp.visuals.reduceMotion() ? GROW_TICKS : 0;
        if (gp.narrative.enabled()) {
            if (!gp.narrative.state.has("skills.firstOpen")) { gp.narrative.event("skills.firstOpen"); feedback = story.ChapterText.get("skills.first"); }
            else if (gp.progression.skillPoints() == 0) feedback = story.ChapterText.get("skills.noPoints");
        }
    }

    public void reopen(NPC trainer, Skill skill) {
        show(trainer, indexOf(skill));
        growTick = GROW_TICKS;
        say("Kuro has taught you " + skill.title + ".", false);
    }

    private void show(NPC trainer, int index) {
        this.trainer = trainer;
        selected = index;
        feedback = "";
        feedbackBad = false;
        celebrateTick = -1;
        pendingLesson = null;
        cursorX = nodeX(NODES.get(index));
        cursorY = nodeY(NODES.get(index));
        pressedKeys.clear();
        gp.keyH.clearGameplayInput();
        gp.gameState = GameState.SKILLS;
    }

    private static int indexOf(Skill skill) {
        for (int i = 1; i < NODES.size(); i++) {
            if (NODES.get(i).skill() == skill) {
                return i;
            }
        }
        return 1;
    }

    public Skill selectedSkill() {
        return NODES.get(selected).skill();
    }

    public boolean lessonPending() {
        return pendingLesson != null;
    }

    public void keyPressed(int code) {
        pressedKeys.add(code);
    }

    public void debugCelebrate() {
        growTick = GROW_TICKS;
        celebrate(selected);
    }

    public void update() {
        tick++;
        if (growTick < GROW_TICKS) {
            growTick++;
        }
        if (celebrateTick >= 0 && ++celebrateTick > CELEBRATE_TICKS) {
            celebrateTick = -1;
        }
        if (pendingLesson != null) {
            pressedKeys.clear();
            if (celebrateTick < 0) {
                Skill skill = pendingLesson;
                pendingLesson = null;
                gp.skillLesson.start(skill, trainer);
                return;
            }
        }
        Integer code;
        while (gp.gameState == GameState.SKILLS && pendingLesson == null && !gp.isBlinkTransition() && (code = pressedKeys.poll()) != null) {
            handle(code);
        }
        double pull = gp.visuals.reduceMotion() ? 1 : 0.3;
        cursorX += (nodeX(NODES.get(selected)) - cursorX) * pull;
        cursorY += (nodeY(NODES.get(selected)) - cursorY) * pull;
    }

    private void handle(int code) {
        switch (code) {
            case KeyEvent.VK_LEFT, KeyEvent.VK_A -> move(-1, 0);
            case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> move(1, 0);
            case KeyEvent.VK_UP, KeyEvent.VK_W -> move(0, -1);
            case KeyEvent.VK_DOWN, KeyEvent.VK_S -> move(0, 1);
            case KeyEvent.VK_ENTER, KeyEvent.VK_SPACE -> learn(NODES.get(selected));
            case KeyEvent.VK_ESCAPE -> {
                if (trainer == null) gp.gameState = GameState.PLAYING;
                else if (gp.narrative.enabled()) { gp.gameState = GameState.PLAYING; trainer.speak(); }
                else gp.shopMenu.openTrainer(trainer, true);
            }
            default -> {
            }
        }
    }

    private void move(int dx, int dy) {
        Node from = NODES.get(selected);
        int best = -1;
        double bestScore = Double.MAX_VALUE;
        for (int i = 1; i < NODES.size(); i++) {
            Node n = NODES.get(i);
            double ddx = n.col() - from.col(), ddy = n.row() - from.row();
            double along = dx != 0 ? ddx * dx : ddy * dy;
            double across = dx != 0 ? Math.abs(ddy) : Math.abs(ddx);
            if (i == selected || along <= 0.01) {
                continue;
            }
            double score = along + across * 2.5;
            if (score < bestScore) {
                bestScore = score;
                best = i;
            }
        }
        if (best >= 0) {
            selected = best;
            feedback = "";
            gp.playSoundEffect(Sound.UI_MOVE);
        }
    }

    private void learn(Node node) {
        Skill skill = node.skill();
        if (skill == null) {
            say("Not yet. Master Kuro will teach this later.", true);
            return;
        }
        if (gp.progression.hasSkill(skill)) {
            if (!gp.skillLesson.start(skill, trainer)) {
                say("You already know " + skill.title + ".", true);
            }
            return;
        }
        if (!gp.progression.canLearn(skill)) {
            say("Learn " + skill.requires.title + " first.", true);
            return;
        }
        if (!gp.progression.purchaseSkill(skill)) {
            say("Not enough skill points. You need " + skill.cost + ".", true);
            return;
        }
        say("Learned " + skill.title + ".", false);
        if(gp.campaign.started())gp.saves.saveProgress();
        gp.playSoundEffect(Sound.SKILL_LEARN);
        celebrate(indexOf(skill));
        if (gp.narrative.enabled() && trainer != null) {
            pendingLesson = skill;
        }
    }

    private void celebrate(int index) {
        celebrated = index;
        celebrateTick = 0;
    }

    private void say(String text, boolean bad) {
        if (bad) {
            gp.playSoundEffect(Sound.UI_ERROR);
        }
        feedback = text;
        feedbackBad = bad;
    }

    public void draw(Graphics2D g2) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.clipRect(0, 0, gp.screenWidth, gp.screenHeight);
        SkillTreeArt.draw(g, SkillTreeArt.background(gp.screenWidth, gp.screenHeight), 0, 0);
        drawMushroom(g);
        for (Link link : links()) {
            drawStrand(g, link);
        }
        drawBranchLabels(g);
        for (int i = 1; i < NODES.size(); i++) {
            drawNode(g, i);
        }
        drawDriftingSpores(g);
        if (celebrateTick >= LIGHT_TICKS) {
            drawCelebration(g);
        }
        if (growTick >= GROW_TICKS) {
            drawCursor(g);
        }
        drawCounters(g);
        drawDetails(g);
        drawHints(g);
        g.dispose();
    }

    private List<Link> links() {
        if (links == null) {
            links = new ArrayList<>();
            for (int i = 1; i < NODES.size(); i++) {
                Node node = NODES.get(i);
                links.add(link(node.parent(), i));
                if (node.secondParent() >= 0) {
                    links.add(link(node.secondParent(), i));
                }
            }
        }
        return links;
    }

    private Link link(int parent, int child) {
        Node from = NODES.get(parent), to = NODES.get(child);
        int startY = parent == ROOT ? ROOT_Y : nodeY(from) + RADIUS - P * 2;
        return new Link(child, SkillTreeArt.strand(nodeX(from) / P, startY / P, nodeX(to) / P,
                (nodeY(to) - RADIUS + P * 2) / P, parent * 31 + child));
    }

    private int nodeX(Node node) {
        return gp.screenWidth / 2 + (int) Math.round(node.col() * COL_W);
    }

    private int nodeY(Node node) {
        return node.row() == 0 ? ROOT_Y : FIRST_ROW_Y + (node.row() - 1) * ROW_H + node.sink();
    }

    private double wave(double speed, double offset) {
        return gp.visuals.reduceMotion() ? 0.5 : 0.5 + 0.5 * Math.sin(tick * speed + offset);
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private double grown(int row) {
        return clamp((growTick - (row - 1) * 15) / 22.0);
    }

    private static int snap(double value) {
        return (int) Math.round(value / P) * P;
    }

    private void glow(Graphics2D g, Color color, int cx, int cy, int radius, double alpha) {
        if (alpha <= 0.01) {
            return;
        }
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive((float) clamp(alpha)));
        SkillTreeArt.draw(g, SkillTreeArt.glow(color, radius), snap(cx) - radius * P, snap(cy) - radius * P);
        g.setComposite(old);
    }

    private void drawMushroom(Graphics2D g) {
        int cx = gp.screenWidth / 2;
        glow(g, new Color(0xF0905A), cx, 62, 52, 0.35 + 0.2 * wave(0.035, 0));
        var image = SkillTreeArt.mushroom();
        SkillTreeArt.draw(g, image, snap(cx) - image.getWidth() / 2 * P, (SkillTreeArt.GROUND + 2 - image.getHeight()) * P);
        glow(g, GOLD, cx, ROOT_Y, 12, 0.6 + 0.3 * wave(0.05, 1));
    }

    private void drawStrand(Graphics2D g, Link link) {
        Node child = NODES.get(link.child());
        List<SkillTreeArt.Dot> core = link.strand().core();
        double part = grown(child.row());
        int visible = (int) Math.round(core.size() * part);
        boolean lit = child.skill() != null && gp.progression.hasSkill(child.skill());
        double lighting = lit && celebrateTick >= 0 && link.child() == celebrated ? clamp(celebrateTick / (double) LIGHT_TICKS) : 1;
        int litDots = lit ? (int) Math.round(visible * lighting) : 0;
        if (part >= 1) {
            g.setColor(lit && lighting >= 1 ? GOLD_DARK : child.sealed() ? STRAND_DARK : HAIR);
            for (List<SkillTreeArt.Dot> hair : link.strand().hairs()) {
                for (SkillTreeArt.Dot dot : hair) {
                    g.fillRect(dot.x() * P, dot.y() * P, P, P);
                }
            }
        }
        g.setColor(STRAND_DARK);
        for (int i = 0; i < visible; i++) {
            SkillTreeArt.Dot dot = core.get(i);
            g.fillRect((dot.x() - 1) * P, dot.y() * P, P * 3, P * 2);
        }
        int shift = gp.visuals.reduceMotion() ? 0 : tick / 8;
        for (int i = 0; i < visible; i++) {
            SkillTreeArt.Dot dot = core.get(i);
            if (i < litDots) {
                g.setColor(GOLD_DARK);
                g.fillRect(dot.x() * P - P, dot.y() * P, P * 3, P * 2);
            }
            g.setColor(i < litDots ? Math.floorMod(i - shift, 9) < 3 ? GOLD_LIGHT : GOLD : child.sealed() ? STRAND_SEALED : STRAND);
            g.fillRect(dot.x() * P, dot.y() * P, P, P);
        }
        if (litDots > 0 && litDots < visible) {
            SkillTreeArt.Dot dot = core.get(litDots - 1);
            glow(g, GOLD_LIGHT, dot.x() * P, dot.y() * P, 12, 1);
        } else if (litDots > 0 && !gp.visuals.reduceMotion()) {
            int at = (int) ((tick * 0.55 + link.child() * 23) % (core.size() + 60));
            if (at < visible) {
                SkillTreeArt.Dot dot = core.get(at);
                glow(g, GOLD_LIGHT, dot.x() * P, dot.y() * P, 6, 0.9);
            }
        }
    }

    private void drawBranchLabels(Graphics2D g) {
        for (Branch branch : BRANCHES) {
            int x = gp.screenWidth / 2 + branch.col() * COL_W;
            int textWidth = UiSkin.PixelFont.width(branch.name(), 1), width = textWidth + 16;
            g.setColor(INK);
            g.fillRect(snap(x - width / 2.0), LABEL_Y, snap(width), 12);
            UiSkin.PixelFont.draw(g, branch.name(), x - textWidth / 2, LABEL_Y + 2, 1, UiSkin.TEXT);
        }
    }

    private SkillTreeArt.Bulb state(Node node) {
        if (node.sealed()) {
            return SkillTreeArt.Bulb.SEALED;
        }
        if (gp.progression.hasSkill(node.skill())) {
            return SkillTreeArt.Bulb.LEARNED;
        }
        if (!gp.progression.canLearn(node.skill())) {
            return SkillTreeArt.Bulb.LOCKED;
        }
        return gp.progression.skillPoints() >= node.skill().cost ? SkillTreeArt.Bulb.READY : SkillTreeArt.Bulb.OPEN;
    }

    private void drawNode(Graphics2D g, int index) {
        Node node = NODES.get(index);
        if (growTick < GROW_TICKS && growTick <= (node.row() - 1) * 15 + 18) {
            return;
        }
        int cx = nodeX(node), cy = nodeY(node);
        SkillTreeArt.Bulb state = state(node);
        if (state == SkillTreeArt.Bulb.LEARNED && index == celebrated && celebrateTick >= 0 && celebrateTick < LIGHT_TICKS) {
            state = SkillTreeArt.Bulb.READY;
        }
        if (state == SkillTreeArt.Bulb.LEARNED) {
            glow(g, GOLD, cx, cy, 24, 0.75 + 0.25 * wave(0.04, index));
        } else if (state == SkillTreeArt.Bulb.READY) {
            glow(g, SPORE, cx, cy, 22, 0.45 + 0.55 * wave(0.09, index));
        }
        var image = SkillTreeArt.bulb(state);
        SkillTreeArt.draw(g, image, snap(cx) - image.getWidth() / 2 * P, snap(cy) - image.getHeight() / 2 * P);
        if (state == SkillTreeArt.Bulb.SEALED) {
            drawMist(g, cx, cy, index);
            return;
        }
        boolean bright = state == SkillTreeArt.Bulb.LEARNED || state == SkillTreeArt.Bulb.READY;
        UiSkin.icon(g, node.skill().icon, snap(cx) + 1, snap(cy) + 1, 2, bright);
        if (state == SkillTreeArt.Bulb.LEARNED) {
            drawSparkles(g, cx, cy, index);
            return;
        }
        if (state == SkillTreeArt.Bulb.LOCKED) {
            UiSkin.icon(g, UiSkin.Icon.LOCK, cx + 21, cy + 18, 2, true);
        } else if (state == SkillTreeArt.Bulb.READY) {
            drawRisingSpores(g, cx, cy, index);
        }
        String cost = node.skill().cost + " SP";
        int tagX = cx + RADIUS + 5;
        g.setColor(INK);
        g.fillRect(tagX, cy - 8, UiSkin.PixelFont.width(cost, 1) + 10, 15);
        UiSkin.PixelFont.draw(g, cost, tagX + 5, cy - 4, 1, state == SkillTreeArt.Bulb.READY ? SPORE
                : state == SkillTreeArt.Bulb.OPEN ? UiSkin.TEXT_RED : UiSkin.TEXT_DIM);
    }

    private void drawMist(Graphics2D g, int cx, int cy, int index) {
        for (int i = 0; i < 3; i++) {
            double drift = gp.visuals.reduceMotion() ? i : tick * 0.012 + i * 2.1 + index;
            glow(g, MIST, cx + (int) (Math.cos(drift) * 15), cy + 6 + (int) (Math.sin(drift * 1.3) * 7), 12, 0.3);
        }
    }

    private void drawSparkles(Graphics2D g, int cx, int cy, int index) {
        for (int i = 0; i < 3; i++) {
            double angle = (gp.visuals.reduceMotion() ? 0 : tick * 0.018) + index + i * Math.PI * 2 / 3;
            int x = snap(cx + Math.cos(angle) * (RADIUS + 9)), y = snap(cy + Math.sin(angle) * (RADIUS + 6));
            g.setColor(GOLD);
            g.fillRect(x - P, y, P * 3, P);
            g.fillRect(x, y - P, P, P * 3);
            g.setColor(GOLD_LIGHT);
            g.fillRect(x, y, P, P);
        }
    }

    private void drawRisingSpores(Graphics2D g, int cx, int cy, int index) {
        if (gp.visuals.reduceMotion()) {
            return;
        }
        Composite old = g.getComposite();
        g.setColor(SPORE);
        for (int i = 0; i < 5; i++) {
            double life = (tick * 0.011 + i * 0.2 + index * 0.37) % 1;
            g.setComposite(AlphaComposite.SrcOver.derive((float) clamp(Math.sin(Math.PI * life) * 0.9)));
            g.fillRect(snap(cx + Math.sin(i * 2.4 + life * 4) * 30), snap(cy + 18 - life * 62), P, P);
        }
        g.setComposite(old);
    }

    private void drawDriftingSpores(Graphics2D g) {
        Composite old = g.getComposite();
        double time = gp.visuals.reduceMotion() ? 0 : tick;
        for (int i = 0; i < 26; i++) {
            double x = (i * 137.5 + Math.sin(time * 0.008 + i) * 22 + gp.screenWidth) % gp.screenWidth;
            double y = DETAILS_Y - ((i * 61.3 + time * (0.10 + i % 4 * 0.04)) % (DETAILS_Y - ROOT_Y - 20));
            g.setComposite(AlphaComposite.SrcOver.derive((float) (0.15 + 0.35 * wave(0.03, i * 1.7))));
            g.setColor(i % 3 == 0 ? GOLD : new Color(0x8AA89C));
            g.fillRect(snap(x), snap(y), P, P);
        }
        g.setComposite(old);
    }

    private void drawCelebration(Graphics2D g) {
        Node node = NODES.get(celebrated);
        int after = celebrateTick - LIGHT_TICKS;
        int cx = nodeX(node), cy = nodeY(node);
        double part = clamp(after / (double) (CELEBRATE_TICKS - LIGHT_TICKS));
        glow(g, GOLD_LIGHT, cx, cy, 44, (1 - part) * (gp.comfort.fullFlashes() ? 1 : 0.35));
        if (gp.visuals.reduceMotion()) {
            return;
        }
        Composite old = g.getComposite();
        for (int ring = 0; ring < 2; ring++) {
            double spread = clamp((after - ring * 8) / 30.0);
            if (spread <= 0 || spread >= 1) {
                continue;
            }
            double radius = RADIUS + spread * 96;
            g.setComposite(AlphaComposite.SrcOver.derive((float) (1 - spread)));
            g.setColor(ring == 0 ? GOLD_LIGHT : GOLD);
            for (int i = 0; i < 72; i++) {
                double angle = i * Math.PI / 36;
                g.fillRect(snap(cx + Math.cos(angle) * radius), snap(cy + Math.sin(angle) * radius), P, P);
            }
        }
        g.setComposite(AlphaComposite.SrcOver.derive((float) (1 - part)));
        for (int i = 0; i < 34; i++) {
            double angle = i * 2.399, reach = RADIUS * 0.6 + (1.3 + i % 5 * 0.55) * after;
            int size = i % 4 == 0 ? P * 2 : P;
            g.setColor(i % 3 == 0 ? GOLD_LIGHT : i % 3 == 1 ? GOLD : SPORE);
            g.fillRect(snap(cx + Math.cos(angle) * reach), snap(cy + Math.sin(angle) * reach + after * after * 0.012), size, size);
        }
        g.setComposite(old);
    }

    private void drawCursor(Graphics2D g) {
        int reach = RADIUS + 5 + (int) Math.round(wave(0.12, 0) * 4);
        int x = (int) Math.round(cursorX), y = (int) Math.round(cursorY);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                int px = x + sx * reach, py = y + sy * reach;
                g.setColor(INK);
                corner(g, px + 2, py + 2, sx, sy);
                g.setColor(UiSkin.CREAM);
                corner(g, px, py, sx, sy);
            }
        }
    }

    private static void corner(Graphics2D g, int x, int y, int sx, int sy) {
        g.fillRect(sx < 0 ? x : x - 12, y - P / 2, 13, P);
        g.fillRect(x - P / 2, sy < 0 ? y : y - 12, P, 13);
    }

    private void drawCounters(Graphics2D g) {
        UiSkin.header(g, 140, 18, "SKILL TREE");
        String level = "LEVEL " + gp.progression.level();
        UiSkin.PixelFont.draw(g, level, 140 - UiSkin.PixelFont.width(level, 2) / 2, 56, 2, UiSkin.CREAM);
        int right = gp.screenWidth - 140, points = gp.progression.skillPoints();
        UiSkin.header(g, right, 18, "SKILL POINTS");
        String count = Integer.toString(points);
        if (points > 0) {
            glow(g, SPORE, right, 67, 18, 0.5 + 0.3 * wave(0.07, 0));
        }
        UiSkin.PixelFont.draw(g, count, right - UiSkin.PixelFont.width(count, 4) / 2, 54, 4, points > 0 ? new Color(0xD8FFF0) : UiSkin.TEXT_DIM);
    }

    private void drawDetails(Graphics2D g) {
        int x = (gp.screenWidth - DETAILS_W) / 2, y = DETAILS_Y;
        UiSkin.frame(g, x, y, DETAILS_W, DETAILS_H);
        Node node = NODES.get(selected);
        SkillTreeArt.Bulb state = state(node);
        UiSkin.inset(g, x + 18, y + 18, 84, 84);
        int iconX = x + 60, iconY = y + 60;
        if (node.sealed()) {
            drawMist(g, iconX, iconY, selected);
        } else {
            if (state == SkillTreeArt.Bulb.LEARNED || state == SkillTreeArt.Bulb.READY) {
                glow(g, state == SkillTreeArt.Bulb.LEARNED ? GOLD : SPORE, iconX, iconY, 13, 0.7);
            }
            UiSkin.icon(g, node.skill().icon, iconX, iconY, 5, state != SkillTreeArt.Bulb.LOCKED);
        }
        int tx = x + 120, width = DETAILS_W - 120 - 26;
        String title = node.sealed() ? "Sealed technique" : node.skill().title;
        String text = node.sealed() ? "Master Kuro has not shown you this yet. The tree grows as you do." : node.skill().description;
        String status = switch (state) {
            case LEARNED -> "LEARNED";
            case LOCKED -> "NEEDS " + node.skill().requires.title.toUpperCase(Locale.ROOT);
            case SEALED -> "SEALED";
            default -> "COST " + node.skill().cost + " SP";
        };
        g.setFont(titleFont);
        g.setColor(node.sealed() ? UiSkin.TEXT_DIM : UiSkin.CREAM);
        g.drawString(title, tx, y + 36);
        UiSkin.PixelFont.draw(g, status, x + DETAILS_W - 26 - UiSkin.PixelFont.width(status, 1), y + 26, 1, switch (state) {
            case LEARNED -> GOLD;
            case READY -> SPORE;
            case OPEN -> UiSkin.TEXT_RED;
            default -> UiSkin.TEXT_DIM;
        });
        g.setFont(textFont);
        g.setColor(UiSkin.TEXT);
        QuestMenu.wrap(g, text, tx, y + 57, width, 17);
        g.setFont(smallFont);
        g.setColor(feedbackBad ? UiSkin.TEXT_RED : UiSkin.GOLD);
        String line = feedback.isEmpty() ? "Defeat enemies to level up. Each level grants 1 skill point." : feedback;
        QuestMenu.wrap(g, line, tx, y + (g.getFontMetrics().stringWidth(line) > width ? 91 : 102), width, 13);
    }

    private void drawHints(Graphics2D g) {
        Skill skill = selectedSkill();
        boolean practise = skill != null && gp.progression.hasSkill(skill) && gp.narrative.enabled() && trainer != null;
        String[] hints = {"ARROWS  MOVE", practise ? "ENTER  PRACTISE AGAIN" : "ENTER  LEARN", "ESC  BACK"};
        int gap = 12, total = -gap;
        for (String hint : hints) {
            total += hintWidth(hint) + gap;
        }
        int hx = (gp.screenWidth - total) / 2;
        for (String hint : hints) {
            UiSkin.plaque(g, hx, gp.screenHeight - 42, hintWidth(hint), 27, hint, UiSkin.DIM);
            hx += hintWidth(hint) + gap;
        }
    }

    private static int hintWidth(String hint) {
        int width = UiSkin.PixelFont.width(hint, 2) + 30;
        return width + (P - width % P) % P;
    }
}
