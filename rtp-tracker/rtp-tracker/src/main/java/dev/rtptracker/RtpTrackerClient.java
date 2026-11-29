package dev.rtptracker;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

public class RtpTrackerClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("rtptracker");

    private Config cfg;
    private RtpStore store;

    // Tick-to-tick tracking
    private Object lastPlayer = null;
    private String lastDim = null;
    private double lastX, lastZ;

    @Override
    public void onInitializeClient() {
        Path dir = FabricLoader.getInstance().getConfigDir().resolve("rtp-tracker");
        cfg = Config.load(dir.resolve("config.json"));
        store = new RtpStore(dir, cfg);

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> lastPlayer = null);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(
                LiteralArgumentBuilder.<FabricClientCommandSource>literal("rtpmap")
                    // /rtpmap  -> rebuild + open the map in your browser
                    .executes(ctx -> {
                        openMap(ctx.getSource());
                        return 1;
                    })
                    // /rtpmap undo -> remove the last logged point (e.g. a false positive)
                    .then(LiteralArgumentBuilder.<FabricClientCommandSource>literal("undo")
                        .executes(ctx -> {
                            RtpStore.Point p = store.undo();
                            ctx.getSource().sendFeedback(Component.literal(p == null
                                ? "[RTP Tracker] Nothing to undo."
                                : "[RTP Tracker] Removed " + p.x + ", " + p.z + ". Total: " + store.size()));
                            store.writeMap();
                            return 1;
                        }))
                    // /rtpmap add -> manually log where you're standing right now
                    .then(LiteralArgumentBuilder.<FabricClientCommandSource>literal("add")
                        .executes(ctx -> {
                            Minecraft mc = Minecraft.getInstance();
                            if (mc.player == null || mc.level == null) return 0;
                            record(mc, mc.player.getX(), mc.player.getZ());
                            return 1;
                        }))
            ));
    }

    private void openMap(FabricClientCommandSource src) {
        Minecraft mc = Minecraft.getInstance();
        store.select(serverKey(mc));
        Path map = store.writeMap();
        if (map == null) {
            src.sendFeedback(Component.literal("[RTP Tracker] Could not write the map, check latest.log."));
            return;
        }
        boolean opened = Opener.open(map);
        src.sendFeedback(Component.literal("[RTP Tracker] " + store.size() + " RTPs logged. "
            + (opened ? "Opening map in your browser..." : "Open this file in a browser: ") + (opened ? "" : map.toAbsolutePath())));
    }

    private void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            lastPlayer = null;
            return;
        }
        String dim = mc.level.dimension().identifier().toString();
        double x = mc.player.getX();
        double z = mc.player.getZ();

        // New player object (join / respawn) or new dimension (portal) => just re-baseline, never log.
        if (mc.player != lastPlayer || !dim.equals(lastDim)) {
            lastPlayer = mc.player;
            lastDim = dim;
            lastX = x;
            lastZ = z;
            store.select(serverKey(mc));
            return;
        }

        double dx = x - lastX;
        double dz = z - lastZ;
        lastX = x;
        lastZ = z;
        double t = cfg.threshold;
        if (dx * dx + dz * dz >= t * t) {
            record(mc, x, z);
        }
    }

    private void record(Minecraft mc, double x, double z) {
        String dim = mc.level.dimension().identifier().toString();
        store.select(serverKey(mc));
        int ix = (int) Math.floor(x);
        int iz = (int) Math.floor(z);
        store.add(dim, ix, iz);
        store.writeMap(); // keep the HTML map always up to date; just press F5 in the browser
        mc.player.displayClientMessage(Component.literal("[RTP Tracker] #" + store.size()
            + " logged at " + ix + ", " + iz + "  (region " + cfg.regionName(ix, iz) + ")  - /rtpmap to view"), false);
    }

    private static String serverKey(Minecraft mc) {
        String raw = "singleplayer";
        var sd = mc.getCurrentServer();
        if (sd != null && sd.ip != null) raw = sd.ip;
        return raw.replaceAll("[^A-Za-z0-9._-]", "_");
    }
}
