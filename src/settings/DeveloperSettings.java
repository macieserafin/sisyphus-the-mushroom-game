package settings;

import save.Settings;

public class DeveloperSettings {
    private static final String DEBUG_MENU_KEY = "debugMenu";

    private final Settings settings;
    private boolean debugMenu;

    public DeveloperSettings(Settings settings) {
        this.settings = settings;
        debugMenu = settings.getBoolean(DEBUG_MENU_KEY, false);
    }

    public boolean debugMenu() {
        return debugMenu;
    }

    public void toggleDebugMenu() {
        debugMenu = !debugMenu;
        settings.putBoolean(DEBUG_MENU_KEY, debugMenu);
    }

    public void reset() {
        debugMenu = false;
        settings.putBoolean(DEBUG_MENU_KEY, false);
    }
}
