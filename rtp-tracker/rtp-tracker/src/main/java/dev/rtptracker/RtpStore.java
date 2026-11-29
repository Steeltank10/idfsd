package dev.rtptracker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.InputStream;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Holds the logged RTP points for the current server/world and writes the HTML map. */
public final class RtpStore {
    public static final class Point {
        public int x;
        public int z;
        public String d;
        public long t;
    }

    private static final Gson GSON = new GsonBuilder().create();
    private static final Type LIST = new TypeToken<List<Point>>() {}.getType();

    private final Path dir;
    private final Config cfg;
    private String key = null;
    private final List<Point> points = new ArrayList<>();

    public RtpStore(Path dir, Config cfg) {
        this.dir = dir;
        this.cfg = cfg;
    }

    private Path dataFile() { return dir.resolve(key + ".json"); }
    public Path mapFile() { return dir.resolve(key + "-map.html"); }

    public synchronized void select(String newKey) {
        if (newKey.equals(key)) return;
        key = newKey;
        points.clear();
        try {
            Files.createDirectories(dir);
            if (Files.exists(dataFile())) {
                try (Reader r = Files.newBufferedReader(dataFile())) {
                    List<Point> loaded = GSON.fromJson(r, LIST);
                    if (loaded != null) points.addAll(loaded);
                }
            }
        } catch (Exception e) {
            RtpTrackerClient.LOG.warn("Could not load RTP data", e);
        }
    }

    public synchronized Point add(String dim, int x, int z) {
        Point p = new Point();
        p.x = x; p.z = z; p.d = dim; p.t = System.currentTimeMillis();
        points.add(p);
        save();
        return p;
    }

    public synchronized Point undo() {
        if (points.isEmpty()) return null;
        Point p = points.remove(points.size() - 1);
        save();
        return p;
    }

    public synchronized int size() { return points.size(); }

    private void save() {
        try {
            Files.createDirectories(dir);
            try (Writer w = Files.newBufferedWriter(dataFile())) {
                GSON.toJson(points, w);
            }
        } catch (Exception e) {
            RtpTrackerClient.LOG.warn("Could not save RTP data", e);
        }
    }

    /** Regenerates the self-contained HTML map and returns its path (null on failure). */
    public synchronized Path writeMap() {
        if (key == null) return null;
        try (InputStream in = RtpStore.class.getResourceAsStream("/rtptracker/map.html")) {
            if (in == null) throw new IllegalStateException("map.html missing from jar");
            String html = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("server", key);
            data.put("world", cfg.world);
            data.put("region", cfg.region);
            data.put("points", points);
            html = html.replace("__DATA__", GSON.toJson(data));
            Files.createDirectories(dir);
            Files.writeString(mapFile(), html, StandardCharsets.UTF_8);
            return mapFile();
        } catch (Exception e) {
            RtpTrackerClient.LOG.warn("Could not write map", e);
            return null;
        }
    }
}
