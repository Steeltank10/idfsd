package dev.rtptracker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** config/rtp-tracker/config.json */
public final class Config {
    /** A single-tick position jump at least this big (blocks) counts as an RTP. */
    public int threshold = 500;
    /** Full world width in blocks (225k x 225k => border at +-112,500). */
    public int world = 225_000;
    /** Region cell size in blocks. 225000 / 25000 = a 9x9 grid (A1..I9). */
    public int region = 25_000;

    public static Config load(Path file) {
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try {
            if (Files.exists(file)) {
                try (Reader r = Files.newBufferedReader(file)) {
                    Config c = gson.fromJson(r, Config.class);
                    if (c != null && c.threshold > 0 && c.world > 0 && c.region > 0) return c;
                }
            }
        } catch (Exception e) {
            RtpTrackerClient.LOG.warn("Bad config, using defaults", e);
        }
        Config c = new Config();
        try {
            Files.createDirectories(file.getParent());
            try (Writer w = Files.newBufferedWriter(file)) {
                gson.toJson(c, w);
            }
        } catch (Exception ignored) {
        }
        return c;
    }

    public static String colName(int i) {
        StringBuilder sb = new StringBuilder();
        i++;
        while (i > 0) {
            int m = (i - 1) % 26;
            sb.insert(0, (char) ('A' + m));
            i = (i - 1) / 26;
        }
        return sb.toString();
    }

    /** Region label like "C4". Matches the map page exactly. */
    public String regionName(double x, double z) {
        int cells = (int) Math.ceil((double) world / region);
        double half = world / 2.0;
        int col = Math.max(0, Math.min(cells - 1, (int) Math.floor((x + half) / region)));
        int row = Math.max(0, Math.min(cells - 1, (int) Math.floor((z + half) / region)));
        return colName(col) + (row + 1);
    }
}
