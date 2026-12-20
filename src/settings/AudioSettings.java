package settings;

import main.GamePanel;

import javax.swing.SwingUtilities;
import java.awt.KeyboardFocusManager;
import java.awt.Window;

public class AudioSettings {
    public static final int STEP = 10;

    private static final String MASTER_KEY = "masterVolume";
    private static final String MUSIC_KEY = "musicVolume";
    private static final String EFFECTS_KEY = "effectsVolume";
    private static final String MUTED_KEY = "muted";
    private static final String BACKGROUND_KEY = "muteInBackground";

    private final GamePanel gp;

    private int masterPercent;
    private int musicPercent;
    private int effectsPercent;
    private boolean muted;
    private boolean muteInBackground;

    public AudioSettings(GamePanel gp) {
        this.gp = gp;
        masterPercent = clampPercent(gp.settings.getInt(MASTER_KEY, 100));
        musicPercent = clampPercent(gp.settings.getInt(MUSIC_KEY, 100));
        effectsPercent = clampPercent(gp.settings.getInt(EFFECTS_KEY, 100));
        muted = gp.settings.getBoolean(MUTED_KEY, false);
        muteInBackground = gp.settings.getBoolean(BACKGROUND_KEY, false);
    }

    public int masterPercent() {
        return masterPercent;
    }

    public int musicPercent() {
        return musicPercent;
    }

    public int effectsPercent() {
        return effectsPercent;
    }

    public boolean textSounds() { return gp.settings.getBoolean("textSounds", true); }
    public void toggleTextSounds() { gp.settings.putBoolean("textSounds", !textSounds()); }

    public boolean isMuted() {
        return muted;
    }

    public float musicGain() {
        return masterGain() * musicPercent / 100f;
    }

    public float effectsGain() {
        return masterGain() * effectsPercent / 100f;
    }

    public boolean muteInBackground() {
        return muteInBackground;
    }

    public void toggleMuteInBackground() {
        muteInBackground = !muteInBackground;
        save();
    }

    private float masterGain() {
        return muted || muteInBackground && inBackground() ? 0f : masterPercent / 100f;
    }

    private boolean inBackground() {
        Window window = SwingUtilities.getWindowAncestor(gp);
        return window != null && window.isShowing()
                && KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow() == null;
    }

    public void changeMaster(int steps) {
        masterPercent = clampPercent(masterPercent + steps * STEP);
        save();
    }

    public void changeMusic(int steps) {
        musicPercent = clampPercent(musicPercent + steps * STEP);
        save();
    }

    public void changeEffects(int steps) {
        effectsPercent = clampPercent(effectsPercent + steps * STEP);
        save();
    }

    public void toggleMute() {
        muted = !muted;
        save();
    }

    public void reset() {
        masterPercent = 100;
        musicPercent = 100;
        effectsPercent = 100;
        muted = false;
        muteInBackground = false;
        gp.settings.putBoolean("textSounds", true);
        save();
    }

    private void save() {
        gp.settings.putInt(MASTER_KEY, masterPercent);
        gp.settings.putInt(MUSIC_KEY, musicPercent);
        gp.settings.putInt(EFFECTS_KEY, effectsPercent);
        gp.settings.putBoolean(MUTED_KEY, muted);
        gp.settings.putBoolean(BACKGROUND_KEY, muteInBackground);
        gp.applyAudioSettings();
    }

    private static int clampPercent(int value) {
        return Math.max(0, Math.min(100, value));
    }
}
