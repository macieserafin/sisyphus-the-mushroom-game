package ui;

import main.GamePanel;
import settings.VisualSettings;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.Hashtable;

public final class SetupWindow {
    private static final String HIDDEN_KEY = "setupHidden";
    private static final int ART_WIDTH = 168;
    private static final int ART_HEIGHT = 340;

    private final GamePanel gp;
    private final JDialog dialog;
    private final boolean startup;
    private boolean accepted;

    private final JComboBox<String> mode = new JComboBox<>();
    private final JComboBox<String> size = new JComboBox<>();
    private final JComboBox<String> scaling = new JComboBox<>();
    private final JComboBox<String> detail = new JComboBox<>();
    private final JSlider brightness = slider(VisualSettings.MIN_BRIGHTNESS, VisualSettings.MAX_BRIGHTNESS, 100);
    private final JCheckBox lighting = new JCheckBox("Dynamic lighting");

    private final JSlider master = slider(0, 100, 50);
    private final JSlider music = slider(0, 100, 50);
    private final JSlider effects = slider(0, 100, 50);
    private final JCheckBox muted = new JCheckBox("Mute all sound");
    private final JCheckBox background = new JCheckBox("Mute when the game is in the background");
    private final JCheckBox typing = new JCheckBox("Dialogue typing sounds");

    private final JCheckBox hidden = new JCheckBox("Don't show this window again");

    private SetupWindow(GamePanel gp, Window owner, boolean startup) {
        this.gp = gp;
        this.startup = startup;
        dialog = new JDialog(owner, "Sisyphus the Mushroom - Settings", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setIconImages(UiSkin.windowIcons());
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        load();
        build();
    }

    public static boolean beforeStart(GamePanel gp) {
        if (GraphicsEnvironment.isHeadless() || !gp.store.isPersistent()) return true;
        if (gp.settings.getBoolean(HIDDEN_KEY, false)) return true;
        boolean[] play = new boolean[1];
        try {
            SwingUtilities.invokeAndWait(() -> play[0] = open(gp, null, true));
            SwingUtilities.invokeAndWait(() -> gp.setPreferredSize(
                    new Dimension(gp.display.windowedWidth(), gp.display.windowedHeight())));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (InvocationTargetException e) {
            e.printStackTrace();
            return true;
        }
        return play[0];
    }

    public static void preview(GamePanel gp) {
        SwingUtilities.invokeLater(() -> open(gp, SwingUtilities.getWindowAncestor(gp), false));
    }

    private static boolean open(GamePanel gp, Window owner, boolean startup) {
        LookAndFeel previous = UIManager.getLookAndFeel();
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
            e.printStackTrace();
        }
        try {
            SetupWindow window = new SetupWindow(gp, owner, startup);
            window.dialog.setVisible(true);
            return window.accepted;
        } finally {
            try {
                UIManager.setLookAndFeel(previous);
            } catch (UnsupportedLookAndFeelException e) {
                e.printStackTrace();
            }
        }
    }

    private void load() {
        for (DisplayManager.Mode value : DisplayManager.Mode.values()) mode.addItem(value.label);
        mode.setSelectedIndex(gp.display.savedMode().ordinal());
        for (int scale = 1; scale <= gp.display.maxScale(); scale++) {
            size.addItem(gp.screenWidth * scale + " x " + gp.screenHeight * scale);
        }
        size.setSelectedIndex(gp.display.windowScale() - 1);
        mode.addActionListener(e -> size.setEnabled(mode.getSelectedIndex() == 0));
        size.setEnabled(mode.getSelectedIndex() == 0);
        for (VisualSettings.Scaling value : VisualSettings.Scaling.values()) scaling.addItem(value.label);
        scaling.setSelectedIndex(gp.visuals.scaling().ordinal());
        for (VisualSettings.Detail value : VisualSettings.Detail.values()) detail.addItem(value.label);
        detail.setSelectedIndex(gp.visuals.detail().ordinal());
        brightness.setValue(gp.visuals.brightness());
        lighting.setSelected(gp.lighting.enabled());

        master.setValue(gp.audio.masterPercent());
        music.setValue(gp.audio.musicPercent());
        effects.setValue(gp.audio.effectsPercent());
        muted.setSelected(gp.audio.isMuted());
        background.setSelected(gp.audio.muteInBackground());
        typing.setSelected(gp.audio.textSounds());

        hidden.setSelected(gp.settings.getBoolean(HIDDEN_KEY, false));
    }

    private void build() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Video", page(
                row("Display mode:", mode), row("Window size:", size), row("Scaling:", scaling),
                row("World detail:", detail), row("Brightness:", brightness), row("", lighting)));
        tabs.addTab("Audio", page(
                row("Master volume:", master), row("Music:", music), row("Effects:", effects),
                row("", muted), row("", background), row("", typing)));

        JButton ok = new JButton(startup ? "Play" : "OK");
        JButton cancel = new JButton(startup ? "Quit" : "Cancel");
        ok.addActionListener(e -> {
            accepted = true;
            synchronized (gp.frameLock) {
                save();
            }
            dialog.dispose();
        });
        cancel.addActionListener(e -> dialog.dispose());
        Dimension button = new Dimension(86, ok.getPreferredSize().height);
        ok.setPreferredSize(button);
        cancel.setPreferredSize(button);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(hidden);
        buttons.add(ok);
        buttons.add(cancel);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(buttons, BorderLayout.EAST);

        JPanel content = new JPanel(new BorderLayout(10, 10));
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 2));
        content.add(new Art(), BorderLayout.WEST);
        tabs.setPreferredSize(new Dimension(390, ART_HEIGHT));
        JPanel center = new JPanel(new BorderLayout());
        center.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
        center.add(tabs);
        content.add(center, BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.getRootPane().setDefaultButton(ok);
        dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(dialog.getOwner());
        SwingUtilities.invokeLater(ok::requestFocusInWindow);
    }

    private void save() {
        gp.display.setWindowScale(size.getSelectedIndex() + 1);
        gp.display.setMode(DisplayManager.Mode.values()[mode.getSelectedIndex()]);
        gp.visuals.cycleScaling(scaling.getSelectedIndex() - gp.visuals.scaling().ordinal());
        gp.visuals.setDetail(VisualSettings.Detail.values()[detail.getSelectedIndex()]);
        gp.visuals.changeBrightness(steps(brightness, gp.visuals.brightness(), VisualSettings.BRIGHTNESS_STEP));
        if (lighting.isSelected() != gp.lighting.enabled()) gp.lighting.toggle();

        gp.audio.changeMaster(steps(master, gp.audio.masterPercent(), settings.AudioSettings.STEP));
        gp.audio.changeMusic(steps(music, gp.audio.musicPercent(), settings.AudioSettings.STEP));
        gp.audio.changeEffects(steps(effects, gp.audio.effectsPercent(), settings.AudioSettings.STEP));
        if (muted.isSelected() != gp.audio.isMuted()) gp.audio.toggleMute();
        if (background.isSelected() != gp.audio.muteInBackground()) gp.audio.toggleMuteInBackground();
        if (typing.isSelected() != gp.audio.textSounds()) gp.audio.toggleTextSounds();

        gp.settings.putBoolean(HIDDEN_KEY, hidden.isSelected());
    }

    private static int steps(JSlider slider, int current, int step) {
        return Math.round((slider.getValue() - current) / (float) step);
    }

    private static JSlider slider(int min, int max, int labels) {
        JSlider slider = new JSlider(min, max);
        slider.setMajorTickSpacing(10);
        slider.setSnapToTicks(true);
        slider.setPaintTicks(true);
        Hashtable<Integer, JComponent> table = new Hashtable<>();
        for (int value = min; value <= max; value++) {
            if (value == min || value == max || value % labels == 0) table.put(value, new JLabel(value + "%"));
        }
        slider.setLabelTable(table);
        slider.setPaintLabels(true);
        return slider;
    }

    private record Line(String label, JComponent field) {
    }

    private static Line row(String label, JComponent field) {
        return new Line(label, field);
    }

    private static JPanel page(Line... lines) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));
        GridBagConstraints place = new GridBagConstraints();
        place.insets = new Insets(4, 4, 4, 4);
        for (int i = 0; i < lines.length; i++) {
            place.gridy = i;
            place.gridx = 0;
            place.weightx = 0;
            place.anchor = GridBagConstraints.EAST;
            place.fill = GridBagConstraints.NONE;
            JLabel label = new JLabel(lines[i].label());
            label.setLabelFor(lines[i].field());
            panel.add(label, place);
            place.gridx = 1;
            place.weightx = 1;
            place.anchor = GridBagConstraints.WEST;
            place.fill = GridBagConstraints.HORIZONTAL;
            if (lines[i].field() instanceof JCheckBox box) box.setOpaque(false);
            if (lines[i].field() instanceof JSlider slider) slider.setOpaque(false);
            panel.add(lines[i].field(), place);
        }
        place.gridy = lines.length;
        place.weighty = 1;
        panel.add(Box.createGlue(), place);
        return panel;
    }

    private static final class Art extends JComponent {
        private final BufferedImage forest = read("/backgrounds/title_forest.png");

        private Art() {
            setPreferredSize(new Dimension(ART_WIDTH, ART_HEIGHT));
            setBorder(BorderFactory.createLineBorder(new Color(0x2A1D1E)));
        }

        private static BufferedImage read(String path) {
            try (var in = SetupWindow.class.getResourceAsStream(path)) {
                return in == null ? null : ImageIO.read(in);
            } catch (IOException e) {
                return null;
            }
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            int w = getWidth(), h = getHeight();
            g.clipRect(0, 0, w, h);
            g.setColor(new Color(0x0C1410));
            g.fillRect(0, 0, w, h);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            if (forest != null) g.drawImage(forest, -6, h - forest.getHeight() * 2, forest.getWidth() * 2, forest.getHeight() * 2, null);
            g.setPaint(new GradientPaint(0, 0, new Color(10, 4, 8, 200), 0, h * 0.6f, new Color(10, 4, 8, 40)));
            g.fillRect(0, 0, w, h);
            title(g, "SISYPHUS", 3, 16, UiSkin.CREAM);
            title(g, "THE", 2, 42, UiSkin.TEXT_DIM);
            title(g, "MUSHROOM", 3, 60, new Color(0xC8382E));
            g.dispose();
        }

        private void title(Graphics2D g, String text, int scale, int y, Color color) {
            UiSkin.PixelFont.drawOutlined(g, text, (getWidth() - UiSkin.PixelFont.width(text, scale)) / 2, y, scale, color,
                    new Color(0, 0, 0, 170));
        }
    }
}
