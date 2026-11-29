package dev.rtptracker;

import java.nio.file.Path;
import java.util.Locale;

/** Opens a file in the default browser without touching AWT or any Minecraft API. */
final class Opener {
    private Opener() {}

    static boolean open(Path file) {
        try {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            String target = file.toAbsolutePath().toString();
            ProcessBuilder pb;
            if (os.contains("win")) {
                pb = new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", target);
            } else if (os.contains("mac")) {
                pb = new ProcessBuilder("open", target);
            } else {
                pb = new ProcessBuilder("xdg-open", target);
            }
            pb.start();
            return true;
        } catch (Exception e) {
            RtpTrackerClient.LOG.warn("Could not open browser", e);
            return false;
        }
    }
}
