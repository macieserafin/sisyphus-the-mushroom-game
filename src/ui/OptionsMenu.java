package ui;

import audio.Sound;
import main.GamePanel;

import settings.ControlSettings.Action;

import java.awt.*;
import java.awt.event.KeyEvent;

public class OptionsMenu {
    private enum Row {
        GRAPHICS, AUDIO, CONTROLS, GAME, RESET,
        DISPLAY, SCALE, SCALING, BRIGHTNESS, LIGHTING, DETAIL, FONT,
        MASTER, MUSIC, EFFECTS, TEXT_SOUND, MUTE, MUTE_BACKGROUND,
        KEYS, WEAPON_MODES,
        TEXT_SPEED, SHAKE, FLASH, MOTION, DEBUG_MENU,
        BACK
    }

    private enum Page {
        MAIN("OPTIONS", Row.GRAPHICS, Row.AUDIO, Row.CONTROLS, Row.GAME, Row.RESET, Row.BACK),
        GRAPHICS("GRAPHICS", Row.DISPLAY, Row.SCALE, Row.SCALING, Row.BRIGHTNESS, Row.LIGHTING, Row.DETAIL, Row.FONT, Row.BACK),
        AUDIO("AUDIO", Row.MASTER, Row.MUSIC, Row.EFFECTS, Row.TEXT_SOUND, Row.MUTE, Row.MUTE_BACKGROUND, Row.BACK),
        CONTROLS("CONTROLS", Row.KEYS, Row.WEAPON_MODES, Row.BACK),
        GAME("GAME", Row.TEXT_SPEED, Row.SHAKE, Row.FLASH, Row.MOTION, Row.DEBUG_MENU, Row.BACK);

        private final String title;
        private final Row[] rows;

        Page(String title, Row... rows) {
            this.title = title;
            this.rows = rows;
        }
    }

    private static final int BAR_SEGMENTS = 10;
    private static final int KEY_ROWS = Action.values().length + 2; // the actions, then "Reset keys" and "Back"

    private final GamePanel gp;
    private final Font itemFont = UiFonts.of(Font.BOLD, 16);
    private final Font keyFont = UiFonts.of(Font.BOLD, 14);
    private final Font hintFont = UiFonts.of(Font.PLAIN, 12);
    private Page page = Page.MAIN;
    private int selected;
    private boolean keysPage;
    private boolean confirmingReset;
    private int keySelected;
    private Action capturing;
    private String feedback = "";

    public OptionsMenu(GamePanel gp) {
        this.gp = gp;
    }

    public void open() {
        page = Page.MAIN;
        selected = 0;
        keysPage = false;
        confirmingReset = false;
        capturing = null;
        feedback = "";
    }

    public boolean handle(int code) {
        if (keysPage) {
            handleKeys(code);
            return false;
        }
        if (confirmingReset) {
            confirmingReset = false;
            if (code == KeyEvent.VK_ENTER) {
                resetAll();
                return false;
            }
            gp.playSoundEffect(Sound.UI_BACK);
            if (code == KeyEvent.VK_ESCAPE) return false;
        }
        int count = page.rows.length;
        Row row = page.rows[selected];
        switch (code) {
            case KeyEvent.VK_ESCAPE -> {
                return leavePage();
            }
            case KeyEvent.VK_UP, KeyEvent.VK_W -> selected = (selected + count - 1) % count;
            case KeyEvent.VK_DOWN, KeyEvent.VK_S -> selected = (selected + 1) % count;
            case KeyEvent.VK_LEFT, KeyEvent.VK_A -> {
                if (!confirmOnly(row)) adjust(row, -1);
            }
            case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> {
                if (!confirmOnly(row)) adjust(row, 1);
            }
            case KeyEvent.VK_ENTER -> {
                if (row == Row.BACK) return leavePage();
                adjust(row, 1);
            }
            default -> {
            }
        }
        return false;
    }

    public String actionHint() {
        if (confirmingReset) return "ENTER  RESET";
        if (keysPage || confirmOnly(page.rows[selected])) return "ENTER  SELECT";
        return "A/D  CHANGE";
    }

    private static boolean confirmOnly(Row row) {
        return switch (row) {
            case GRAPHICS, AUDIO, CONTROLS, GAME, KEYS, RESET, BACK -> true;
            default -> false;
        };
    }

    private void openPage(Page next) {
        page = next;
        selected = 0;
        gp.playSoundEffect(Sound.UI_CONFIRM);
    }

    private boolean leavePage() {
        if (page == Page.MAIN) return true;
        selected = page.ordinal() - 1;
        page = Page.MAIN;
        gp.playSoundEffect(Sound.UI_BACK);
        return false;
    }

    private void adjust(Row row, int direction) {
        switch (row) {
            case GRAPHICS:
                openPage(Page.GRAPHICS);
                break;
            case AUDIO:
                openPage(Page.AUDIO);
                break;
            case CONTROLS:
                openPage(Page.CONTROLS);
                break;
            case GAME:
                openPage(Page.GAME);
                break;
            case DISPLAY:
                gp.display.setMode(direction < 0 ? gp.display.mode().previous() : gp.display.mode().next());
                break;
            case SCALE:
                gp.display.changeWindowScale(direction);
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case SCALING:
                gp.visuals.cycleScaling(direction);
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case LIGHTING:
                gp.lighting.toggle();
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case DETAIL:
                gp.visuals.cycleDetail(direction);
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case MOTION:
                gp.visuals.toggleReduceMotion();
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case FONT:
                gp.visuals.togglePixelFont();
                UiFonts.refresh(gp.visuals.pixelFont());
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case BRIGHTNESS:
                gp.visuals.changeBrightness(direction);
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case MASTER:
                gp.audio.changeMaster(direction);
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case MUTE_BACKGROUND:
                gp.audio.toggleMuteInBackground();
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case TEXT_SPEED:
                gp.comfort.cycleTextSpeed(direction);
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case MUSIC:
                gp.audio.changeMusic(direction);
                break;
            case EFFECTS:
                gp.audio.changeEffects(direction);
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case MUTE:
                gp.audio.toggleMute();
                break;
            case WEAPON_MODES:
                gp.controls.toggleModeKeys();
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case KEYS:
                keysPage = true;
                keySelected = 0;
                capturing = null;
                feedback = "";
                gp.playSoundEffect(Sound.UI_CONFIRM);
                break;
            case SHAKE:
                gp.comfort.cycleShake(direction);
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case FLASH:
                gp.comfort.toggleFlashes();
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case TEXT_SOUND:
                gp.audio.toggleTextSounds();
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case DEBUG_MENU:
                gp.developer.toggleDebugMenu();
                gp.playSoundEffect(Sound.UI_MOVE);
                break;
            case RESET:
                confirmingReset = true;
                gp.playSoundEffect(Sound.UI_ERROR);
                break;
            default:
                break;
        }
    }

    private void resetAll() {
        gp.display.setWindowScale(1);
        gp.display.setMode(DisplayManager.Mode.WINDOWED);
        gp.audio.reset();
        gp.controls.resetAll();
        gp.comfort.reset();
        gp.visuals.reset();
        gp.developer.reset();
        UiFonts.refresh(gp.visuals.pixelFont());
        if (!gp.lighting.enabled()) {
            gp.lighting.toggle();
        }
        gp.playSoundEffect(Sound.UI_CONFIRM);
    }


    private void handleKeys(int code) {
        if (capturing != null) {
            if (code == KeyEvent.VK_ESCAPE) {
                capturing = null;
                feedback = "";
            } else if (gp.controls.rebind(capturing, code)) {
                feedback = capturing.label + " is now " + gp.controls.keyName(capturing);
                capturing = null;
                gp.playSoundEffect(Sound.UI_CONFIRM);
            } else {
                feedback = "That key is reserved, pick another";
                gp.playSoundEffect(Sound.UI_ERROR);
            }
            return;
        }
        switch (code) {
            case KeyEvent.VK_ESCAPE -> leaveKeys();
            case KeyEvent.VK_UP, KeyEvent.VK_W -> keySelected = (keySelected + KEY_ROWS - 1) % KEY_ROWS;
            case KeyEvent.VK_DOWN, KeyEvent.VK_S -> keySelected = (keySelected + 1) % KEY_ROWS;
            case KeyEvent.VK_ENTER -> {
                Action[] actions = Action.values();
                if (keySelected < actions.length) {
                    capturing = actions[keySelected];
                    feedback = "Press the new key for \"" + capturing.label + "\"";
                } else if (keySelected == actions.length) {
                    gp.controls.resetBindings();
                    feedback = "Keys back to the defaults";
                    gp.playSoundEffect(Sound.UI_CONFIRM);
                } else {
                    leaveKeys();
                }
            }
            default -> {
            }
        }
    }

    private void leaveKeys() {
        keysPage = false;
        feedback = "";
        gp.playSoundEffect(Sound.UI_BACK);
    }


    public void draw(Graphics2D g2, int y) {
        if (keysPage) {
            drawKeys(g2, y);
            return;
        }
        int width = 402;
        int rowH = 26;
        int height = 30 + page.rows.length * rowH + 18;
        int x = gp.screenWidth / 2 - width / 2;
        y = Math.min(y, gp.screenHeight - height - 56);
        UiSkin.frame(g2, x, y, width, height);
        UiSkin.header(g2, gp.screenWidth / 2, y - 14, page.title);

        g2.setFont(itemFont);
        for (int i = 0; i < page.rows.length; i++) {
            int rowY = y + 24 + i * rowH;
            boolean active = i == selected;
            if (active) {
                UiSkin.plaque(g2, x + 18, rowY, width - 36, 24, null, UiSkin.GLOW);
            }
            g2.setColor(active ? UiSkin.TEXT : UiSkin.TEXT_DIM);
            int textY = rowY + 18;
            int right = x + width - 33;
            switch (page.rows[i]) {
                case GRAPHICS:
                    drawCategory(g2, "Graphics", x, right, textY, active);
                    break;
                case AUDIO:
                    drawCategory(g2, "Audio", x, right, textY, active);
                    break;
                case CONTROLS:
                    drawCategory(g2, "Controls", x, right, textY, active);
                    break;
                case GAME:
                    drawCategory(g2, "Game", x, right, textY, active);
                    break;
                case DISPLAY:
                    g2.drawString("Display mode", x + 33, textY);
                    drawValue(g2, "< " + gp.display.mode().label + " >", right, textY, active);
                    break;
                case SCALE:
                    g2.drawString("Window size", x + 33, textY);
                    drawValue(g2, "< " + gp.display.windowScale() + "x   " + gp.display.windowedWidth() + " x "
                            + gp.display.windowedHeight() + " >", right, textY, active);
                    break;
                case SCALING:
                    g2.drawString("Scaling", x + 33, textY);
                    drawValue(g2, "< " + gp.visuals.scaling().label + " >", right, textY, active);
                    break;
                case LIGHTING:
                    g2.drawString("Lighting", x + 33, textY);
                    drawValue(g2, "< " + (gp.lighting.enabled() ? "On" : "Off") + " >", right, textY, active);
                    break;
                case DETAIL:
                    g2.drawString("World detail", x + 33, textY);
                    drawValue(g2, "< " + gp.visuals.detail().label + " >", right, textY, active);
                    break;
                case MOTION:
                    g2.drawString("Reduce motion", x + 33, textY);
                    drawValue(g2, "< " + (gp.visuals.reduceMotion() ? "On" : "Off") + " >", right, textY, active);
                    break;
                case FONT:
                    g2.drawString("Text font (restart)", x + 33, textY);
                    drawValue(g2, "< " + (gp.visuals.pixelFont() ? "Pixel" : "System") + " >", right, textY, active);
                    break;
                case BRIGHTNESS:
                    g2.drawString("Brightness", x + 33, textY);
                    drawValue(g2, "< " + gp.visuals.brightness() + "% >", right, textY, active);
                    break;
                case MASTER:
                    g2.drawString("Master volume", x + 33, textY);
                    drawVolume(g2, gp.audio.masterPercent(), right, rowY - 1, active);
                    break;
                case MUTE_BACKGROUND:
                    g2.drawString("Mute in background", x + 33, textY);
                    drawValue(g2, "< " + (gp.audio.muteInBackground() ? "On" : "Off") + " >", right, textY, active);
                    break;
                case TEXT_SPEED:
                    g2.drawString("Text speed", x + 33, textY);
                    drawValue(g2, "< " + gp.comfort.textSpeed().label + " >", right, textY, active);
                    break;
                case MUSIC:
                    g2.drawString("Music volume", x + 33, textY);
                    drawVolume(g2, gp.audio.musicPercent(), right, rowY - 1, active);
                    break;
                case EFFECTS:
                    g2.drawString("Effects volume", x + 33, textY);
                    drawVolume(g2, gp.audio.effectsPercent(), right, rowY - 1, active);
                    break;
                case MUTE:
                    g2.drawString("Mute (F8)", x + 33, textY);
                    drawValue(g2, "< " + (gp.audio.isMuted() ? "On" : "Off") + " >", right, textY, active);
                    break;
                case WEAPON_MODES:
                    g2.drawString("Weapon modes", x + 33, textY);
                    drawValue(g2, "< " + gp.controls.modeKeys().label + " >", right, textY, active);
                    break;
                case KEYS:
                    drawCategory(g2, "Key bindings", x, right, textY, active);
                    break;
                case SHAKE:
                    g2.drawString("Screen shake", x + 33, textY);
                    drawValue(g2, "< " + (gp.comfort.shakePercent() == 0 ? "Off" : gp.comfort.shakePercent() + "%")
                            + " >", right, textY, active);
                    break;
                case FLASH:
                    g2.drawString("Screen flashes", x + 33, textY);
                    drawValue(g2, "< " + (gp.comfort.fullFlashes() ? "Full" : "Reduced") + " >", right, textY, active);
                    break;
                case TEXT_SOUND:
                    g2.drawString("Dialogue typing sounds", x + 33, textY);
                    drawValue(g2, "< " + (gp.audio.textSounds() ? "On" : "Off") + " >", right, textY, active);
                    break;
                case DEBUG_MENU:
                    g2.drawString("Debug menu (F1)", x + 33, textY);
                    drawValue(g2, "< " + (gp.developer.debugMenu() ? "On" : "Off") + " >", right, textY, active);
                    break;
                case RESET:
                    if (confirmingReset) g2.setColor(UiSkin.GOLD);
                    g2.drawString(confirmingReset ? "Reset all options and keys?" : "Reset options to defaults", x + 33, textY);
                    break;
                default:
                    g2.drawString("Back", x + 33, textY);
                    break;
            }
        }
    }

    private void drawKeys(Graphics2D g2, int y) {
        int width = 402;
        int rowH = 23;
        int visibleRows = Math.min(KEY_ROWS, (gp.screenHeight - 150) / rowH);
        int firstRow = Math.max(0, Math.min(keySelected - visibleRows / 2, KEY_ROWS - visibleRows));
        int height = 30 + visibleRows * rowH + 40;
        int x = gp.screenWidth / 2 - width / 2;
        y = Math.min(y, gp.screenHeight - height - 56);
        UiSkin.frame(g2, x, y, width, height);
        UiSkin.header(g2, gp.screenWidth / 2, y - 14, "KEY BINDINGS");

        Action[] actions = Action.values();
        g2.setFont(keyFont);
        for (int i = firstRow; i < firstRow + visibleRows; i++) {
            int rowY = y + 22 + (i - firstRow) * rowH;
            boolean active = i == keySelected;
            if (active) {
                UiSkin.plaque(g2, x + 18, rowY, width - 36, rowH - 2, null, UiSkin.GLOW);
            }
            g2.setColor(active ? UiSkin.TEXT : UiSkin.TEXT_DIM);
            int textY = rowY + 16;
            if (i < actions.length) {
                g2.drawString(actions[i].label, x + 33, textY);
                boolean waiting = capturing == actions[i];
                drawValue(g2, waiting ? "press a key..." : gp.controls.keyName(actions[i]), x + width - 33, textY,
                        active);
            } else {
                g2.drawString(i == actions.length ? "Reset keys to defaults" : "Back", x + 33, textY);
            }
        }
        g2.setFont(hintFont);
        g2.setColor(new Color(0x9CC890));
        g2.drawString(feedback, x + 27, y + height - 14);
    }

    private void drawCategory(Graphics2D g2, String label, int x, int right, int textY, boolean active) {
        g2.drawString(label, x + 33, textY);
        drawValue(g2, ">", right, textY, active);
    }

    private void drawValue(Graphics2D g2, String value, int right, int textY, boolean active) {
        g2.setColor(active ? UiSkin.GOLD : UiSkin.TEXT_DIM);
        g2.drawString(value, right - g2.getFontMetrics().stringWidth(value), textY);
    }

    private void drawVolume(Graphics2D g2, int percent, int right, int rowY, boolean active) {
        String label = percent + "%";
        int labelWidth = g2.getFontMetrics().stringWidth("100%");
        g2.setColor(active ? UiSkin.GOLD : UiSkin.TEXT_DIM);
        g2.drawString(label, right - g2.getFontMetrics().stringWidth(label), rowY + 20);

        int segment = 9;
        int gap = 2;
        int barWidth = BAR_SEGMENTS * (segment + gap) - gap;
        int barX = right - labelWidth - 12 - barWidth;
        int filled = Math.round(percent / 100f * BAR_SEGMENTS);
        for (int i = 0; i < BAR_SEGMENTS; i++) {
            Color on = gp.audio.isMuted() ? UiSkin.TEXT_DIM : (active ? UiSkin.GOLD : UiSkin.TEXT);
            g2.setColor(i < filled ? on : new Color(0x4A3A32));
            g2.fillRect(barX + i * (segment + gap), rowY + 8, segment, 12);
        }
    }
}
