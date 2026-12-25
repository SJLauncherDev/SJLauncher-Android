package com.eka.sjlauncher.installer;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Timer;
import java.util.TimerTask;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JOptionPane;

/**
 * Mojo-style AWT monitor for Forge-family installer windows.
 * The monitor clicks the installer action and reports completion through
 * marker files because the installer runs in an isolated Android process.
 */
public final class InstallerMonitor implements AWTEventListener {
    private final boolean neoForge;
    private final boolean optiFine;
    private final Timer timeout = new Timer("SJInstallerAgentTimeout", true);
    private volatile boolean installButtonClicked;

    InstallerMonitor(boolean neoForge, boolean optiFine) {
        this.neoForge = neoForge;
        this.optiFine = optiFine;
    }

    void install() {
        try {
            Toolkit.getDefaultToolkit().addAWTEventListener(
                    this, AWTEvent.WINDOW_EVENT_MASK);
            timeout.schedule(new TimerTask() {
                @Override
                public void run() {
                    if (!installButtonClicked) {
                        String message = optiFine
                                ? "OptiFine installer did not show an Install button within 30 seconds."
                                : "Installer did not show an Install Client button within 30 seconds.";
                        System.err.println("[SJInstallerAgent] " + message);
                        writeMarker("sj.installer.errorFile", message);
                        System.exit(17);
                    }
                }
            }, 30000L);
            System.out.println("[SJInstallerAgent] Monitoring "
                    + (optiFine ? "OptiFine" : (neoForge ? "NeoForge" : "Forge"))
                    + " AWT installer");
        } catch (Throwable error) {
            String message = "Unable to initialize installer AWT monitor: " + error;
            System.err.println("[SJInstallerAgent] " + message);
            writeMarker("sj.installer.errorFile", message);
            throw new IllegalStateException(message, error);
        }
    }

    @Override
    public void eventDispatched(AWTEvent event) {
        if (!(event instanceof WindowEvent)) return;
        WindowEvent windowEvent = (WindowEvent) event;
        if (windowEvent.getID() != WindowEvent.WINDOW_OPENED) return;

        Window window = windowEvent.getWindow();
        if (installButtonClicked && window instanceof JDialog) {
            handleDialog((JDialog) window);
        } else if (!installButtonClicked) {
            handleInstallerWindow(window);
        }
    }

    private void handleInstallerWindow(Window window) {
        List<Component> components = new ArrayList<>();
        collect(window, components);

        AbstractButton proceedButton = null;
        AbstractButton installButton = null;

        for (Component component : components) {
            if (!(component instanceof AbstractButton)) continue;
            AbstractButton button = (AbstractButton) component;
            String label = normalize(button.getText());

            if (!optiFine && ("proceed".equals(label) || "ok".equals(label))) {
                proceedButton = button;
            } else if (optiFine
                    ? "install".equals(label)
                    : ("install client".equals(label) || "install".equals(label)
                        || (neoForge && label.contains("install client")))) {
                installButton = button;
            }
        }

        if (proceedButton != null) {
            AbstractButton selected = proceedButton;
            EventQueue.invokeLater(selected::doClick);
            return;
        }

        if (installButton != null) {
            installButtonClicked = true;
            timeout.cancel();
            AbstractButton selected = installButton;
            EventQueue.invokeLater(selected::doClick);
            System.out.println("[SJInstallerAgent] Selected "
                    + (optiFine ? "OptiFine Install"
                        : (neoForge ? "NeoForge" : "Forge") + " Install Client"));
        }
    }

    private void handleDialog(JDialog dialog) {
        List<Component> components = new ArrayList<>();
        collect(dialog, components);

        for (Component component : components) {
            if (!(component instanceof JOptionPane)) continue;
            JOptionPane pane = (JOptionPane) component;

            if (pane.getMessageType() == JOptionPane.INFORMATION_MESSAGE) {
                System.out.println("[SJInstallerAgent] Installer completed successfully");
                EventQueue.invokeLater(() -> {
                    writeMarker("sj.installer.successFile", "success");
                    System.exit(0);
                });
                return;
            }

            if (pane.getMessageType() == JOptionPane.ERROR_MESSAGE) {
                Object message = pane.getMessage();
                String details = message == null
                        ? "Installer displayed an error dialog."
                        : message.toString();
                System.err.println("[SJInstallerAgent] " + details);
                EventQueue.invokeLater(() -> {
                    writeMarker("sj.installer.errorFile", details);
                    System.exit(2);
                });
                return;
            }
        }
    }

    private static void collect(Container parent, List<Component> output) {
        for (Component child : parent.getComponents()) {
            output.add(child);
            if (child instanceof Container) collect((Container) child, output);
        }
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static void writeMarker(String property, String contents) {
        String path = System.getProperty(property);
        if (path == null || path.trim().isEmpty()) return;
        try {
            File file = new File(path);
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) parent.mkdirs();
            try (FileOutputStream output = new FileOutputStream(file)) {
                output.write(contents.getBytes(StandardCharsets.UTF_8));
                output.getFD().sync();
            }
        } catch (Throwable error) {
            System.err.println("[SJInstallerAgent] Could not write " + property + ": " + error);
        }
    }
}
