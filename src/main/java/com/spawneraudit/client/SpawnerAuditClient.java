package com.spawneraudit.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.InvalidateRenderStateCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.RenderTickCounter;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Properties;

public final class SpawnerAuditClient implements ClientModInitializer {
    private static final DiagnosticSession SESSION = new DiagnosticSession();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static KeyBinding scanKey;
    private static KeyBinding reloadChunksKey;
    private static String lastResult = "Нажми H для проверки";
    private static String lastReport = "Отчёт ещё не создан";

    @Override
    public void onInitializeClient() {
        loadConfig();
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("spawneraudit", "main"));
        scanKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.spawneraudit.scan", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, category));
        reloadChunksKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.spawneraudit.reload_chunks", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (reloadChunksKey.wasPressed()) {
                if (client.world != null) {
                    client.worldRenderer.reload();
                    SESSION.markManualReload();
                    notify(client, "Обновление чанков запрошено (аналог F3+A)");
                }
            }

            while (scanKey.wasPressed()) {
                if (SESSION.isActive()) {
                    notify(client, "Проверка уже выполняется");
                } else if (client.player == null || client.world == null) {
                    notify(client, "Сначала войди в мир");
                } else {
                    SESSION.start(client);
                    lastResult = "Проверка выполняется...";
                    // Begin observing before requesting the same client-side renderer reload
                    // used by the vanilla F3+A debug action.
                    client.worldRenderer.reload();
                    SESSION.markAutomaticReload();
                    notify(client, "Проверка запущена: обновление чанков + сбор "
                            + SESSION.durationSeconds() + " сек.");
                }
            }

            if (SESSION.shouldFinish()) {
                SESSION.stop();
                lastResult = SESSION.particleEvents() == 0
                        ? "В радиусе событий частиц не обнаружено"
                        : "Обнаружено событий частиц: " + SESSION.particleEvents();
                saveReport(client);
                notify(client, lastResult + ". Отчёт сохранён автоматически.");
            }
        });

        ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> SESSION.onChunkLoad());
        ClientChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> SESSION.onChunkUnload());
        InvalidateRenderStateCallback.EVENT.register(SESSION::onRenderInvalidation);

        HudElementRegistry.addLast(Identifier.of("spawneraudit", "audit_hud"), SpawnerAuditClient::renderHud);
    }

    private static void renderHud(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;
        int x = 8;
        int y = 8;
        context.drawTextWithShadow(client.textRenderer, Text.literal("SpawnerAudit 1.2"), x, y, 0x55FFFF);
        y += 12;
        context.drawTextWithShadow(client.textRenderer,
                Text.literal("Статус: " + (SESSION.isActive() ? "проверка..." : "ожидание / завершено")), x, y, 0xFFFFFF);
        y += 12;
        context.drawTextWithShadow(client.textRenderer,
                Text.literal("Радиус: " + SESSION.radius() + " блоков | Время: " + SESSION.durationSeconds() + " сек."), x, y, 0xFFFFFF);
        y += 12;
        context.drawTextWithShadow(client.textRenderer,
                Text.literal("Частицы в радиусе: " + SESSION.particleEvents()), x, y, 0xFFFFFF);
        y += 12;
        context.drawTextWithShadow(client.textRenderer,
                Text.literal("Чанки: +" + SESSION.chunkLoads() + " / -" + SESSION.chunkUnloads()), x, y, 0xFFFFFF);
        y += 12;
        context.drawTextWithShadow(client.textRenderer,
                Text.literal("Перестроение рендера: " + SESSION.renderInvalidations()), x, y, 0xFFFFFF);
        y += 12;
        context.drawTextWithShadow(client.textRenderer, Text.literal(lastResult), x, y,
                SESSION.isActive() ? 0xFFFF55 : 0x55FF55);
        y += 12;
        context.drawTextWithShadow(client.textRenderer, Text.literal(lastReport), x, y, 0xAAAAAA);
    }

    public static void observeParticle(String type, double x, double y, double z) {
        SESSION.recordParticle(type, x, y, z);
    }

    private static void loadConfig() {
        Path config = MinecraftClient.getInstance().runDirectory.toPath()
                .resolve("config/spawneraudit.properties");
        try {
            Files.createDirectories(config.getParent());
            Properties properties = new Properties();
            if (Files.exists(config)) {
                try (var reader = Files.newBufferedReader(config)) { properties.load(reader); }
            } else {
                properties.setProperty("radius", "48");
                properties.setProperty("durationSeconds", "1");
                properties.setProperty("configVersion", "2");
                try (var writer = Files.newBufferedWriter(config)) {
                    properties.store(writer, "SpawnerAudit 1.2 settings. Change radius and duration here.");
                }
            }
            int configVersion = Integer.parseInt(properties.getProperty("configVersion", "1").trim());
            if (configVersion < 2) {
                properties.setProperty("durationSeconds", "1");
                properties.setProperty("configVersion", "2");
                try (var writer = Files.newBufferedWriter(config)) {
                    properties.store(writer, "SpawnerAudit 1.2 settings");
                }
            }
            int radius = Integer.parseInt(properties.getProperty("radius", "48").trim());
            int duration = Integer.parseInt(properties.getProperty("durationSeconds", "1").trim());
            SESSION.configure(radius, duration);
        } catch (Exception exception) {
            SESSION.configure(48, 1);
        }
    }

    private static void notify(MinecraftClient client, String message) {
        if (client.player != null) client.player.sendMessage(Text.literal("[SpawnerAudit] " + message), false);
    }

    private static void saveReport(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        try {
            Path directory = client.runDirectory.toPath().resolve("spawneraudit/reports");
            Files.createDirectories(directory);
            String timestamp = Instant.now().toString();
            String fileName = "audit-" + timestamp.replace(':', '-') + ".json";

            JsonObject root = new JsonObject();
            root.addProperty("mod", "SpawnerAudit 1.2");
            root.addProperty("createdAt", timestamp);
            root.addProperty("dimension", client.world.getRegistryKey().getValue().toString());
            root.addProperty("centerX", SESSION.centerX());
            root.addProperty("centerY", SESSION.centerY());
            root.addProperty("centerZ", SESSION.centerZ());
            root.addProperty("radiusBlocks", SESSION.radius());
            root.addProperty("durationMs", SESSION.elapsedMs());
            root.addProperty("particleEventCount", SESSION.particleEvents());
            root.addProperty("chunkLoadEvents", SESSION.chunkLoads());
            root.addProperty("chunkUnloadEvents", SESSION.chunkUnloads());
            root.addProperty("renderInvalidationEvents", SESSION.renderInvalidations());
            root.addProperty("automaticChunkReloadRequested", SESSION.automaticReloadRequested());
            root.addProperty("manualChunkReloadRequested", SESSION.manualReloadRequested());
            root.addProperty("eventListTruncatedAtLimit", SESSION.truncated());
            root.addProperty("result", SESSION.particleEvents() == 0
                    ? "NO_PARTICLE_EVENTS_OBSERVED" : "PARTICLE_EVENTS_OBSERVED");
            root.add("confirmedSpawnerCount", com.google.gson.JsonNull.INSTANCE);
            root.addProperty("confirmedSpawnerCountNote", "Not determinable from client-observed particles.");
            root.addProperty("sourceAttribution", "UNKNOWN: particle API does not identify the originating block or entity");
            root.add("particleTypeCounts", GSON.toJsonTree(SESSION.particleTypes()));

            JsonArray events = new JsonArray();
            for (ParticleRecord record : SESSION.particles()) {
                JsonObject event = new JsonObject();
                event.addProperty("elapsedMs", record.elapsedMs());
                event.addProperty("particleType", record.particleType());
                event.addProperty("x", record.x());
                event.addProperty("y", record.y());
                event.addProperty("z", record.z());
                event.addProperty("distanceFromScanCenter", record.distance());
                event.addProperty("source", record.classification());
                events.add(event);
            }
            root.add("particleEvents", events);
            root.addProperty("interpretation",
                    "Zero observed particle events means only that the client observed none during this scan. It does not prove that no spawner exists. No hidden-block scan is performed.");
            root.addProperty("chunkEventNote",
                    "Chunk load/unload callbacks are client-observed events. Render invalidation is tracked separately; it may be caused by F3+A, resource reloads, or graphics changes.");

            Path output = directory.resolve(fileName);
            Files.writeString(output, GSON.toJson(root));
            lastReport = "Отчёт сохранён: " + fileName;
        } catch (IOException exception) {
            lastReport = "Ошибка сохранения отчёта: " + exception.getMessage();
            notify(client, lastReport);
        }
    }
}
