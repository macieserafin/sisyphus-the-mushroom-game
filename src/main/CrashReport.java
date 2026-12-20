package main;

import ui.TitleMenu;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Desktop;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

final class CrashReport {
    private static final int MAX_WINDOW_ERRORS = 60;

    private final GamePanel gp;
    private final AtomicBoolean closing = new AtomicBoolean();
    private final AtomicInteger windowErrors = new AtomicInteger();

    private CrashReport(GamePanel gp) {
        this.gp = gp;
    }

    static void install(GamePanel gp) {
        CrashReport report = new CrashReport(gp);
        Thread.setDefaultUncaughtExceptionHandler(report::handle);
    }

    private void handle(Thread thread, Throwable error) {
        error.printStackTrace();
        boolean gameStopped = thread == gp.gameThread;
        int count = gameStopped ? 0 : windowErrors.incrementAndGet();
        if (!gameStopped && count != 1 && count < MAX_WINDOW_ERRORS) return;
        boolean fatal = gameStopped || count >= MAX_WINDOW_ERRORS;
        if (fatal && !closing.compareAndSet(false, true)) return;
        Path file = write(thread, error);
        if (!fatal) return;
        if (GraphicsEnvironment.isHeadless()) System.exit(1);
        SwingUtilities.invokeLater(() -> showAndExit(file));
    }

    private Path write(Thread thread, Throwable error) {
        Path folder = gp.store.folder();
        if (folder == null) return null;
        try {
            Files.createDirectories(folder);
            String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
            return Files.writeString(folder.resolve("crash_" + time + ".txt"), describe(thread, error));
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    private String describe(Thread thread, Throwable error) {
        StringWriter text = new StringWriter();
        PrintWriter out = new PrintWriter(text);
        out.println("Sisyphus the Mushroom " + TitleMenu.VERSION);
        out.println("System: " + System.getProperty("os.name") + " " + System.getProperty("os.version")
                + ", Java " + System.getProperty("java.version"));
        out.println("State: " + gp.gameState + ", map: " + gp.tileM.currentMapPath());
        out.println("Display: " + gp.display.mode() + " " + gp.getWidth() + "x" + gp.getHeight());
        out.println("Thread: " + thread.getName());
        out.println();
        error.printStackTrace(out);
        out.flush();
        return text.toString();
    }

    private void showAndExit(Path file) {
        Window window = SwingUtilities.getWindowAncestor(gp);
        if (window != null) {
            GraphicsDevice device = window.getGraphicsConfiguration().getDevice();
            if (device.getFullScreenWindow() == window) device.setFullScreenWindow(null);
        }
        String message = "The game ran into a problem and has to close.\nYour last save is kept.";
        if (file == null) {
            JOptionPane.showMessageDialog(window, message, "Sisyphus the Mushroom", JOptionPane.ERROR_MESSAGE);
        } else {
            String[] options = {"Open report folder", "Close"};
            int choice = JOptionPane.showOptionDialog(window,
                    message + "\n\nPlease send this file with your bug report:\n" + file,
                    "Sisyphus the Mushroom", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null, options, options[1]);
            if (choice == 0) open(file.getParent());
        }
        System.exit(1);
    }

    private static void open(Path folder) {
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(folder.toFile());
        } catch (IOException | UnsupportedOperationException e) {
            e.printStackTrace();
        }
    }
}
