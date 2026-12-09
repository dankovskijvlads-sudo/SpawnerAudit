package com.spawneraudit.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShapes;
import org.lwjgl.glfw.GLFW;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reports and marks only particle events actually received by the client.
 * It does not infer or locate server-hidden blocks.
 */
public final class SpawnerAuditClient implements ClientModInitializer {
    private static final DiagnosticSession SESSION = new DiagnosticSession();
    private static final int MARKER_LIMIT = 24;
    private static final long MARKER_LIFETIME_MS = 10_000L;
    private static final int MARKER_COLOR = 0xFF101010;
    private static final Map<BlockPos, Long> MARKERS = new LinkedHashMap<>();
    private static KeyBinding scanKey;

    @Override
    public void onInitializeClient() {
        SESSION.configure(48, 1);
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("spawneraudit", "main"));
        scanKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.spawneraudit.scan", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            removeExpiredMarkers();

            while (scanKey.wasPressed()) {
                if (SESSION.isActive()) {
                    notify(client, "Проверка уже выполняется");
                } else if (client.player == null || client.world == null) {
                    notify(client, "Сначала войди в мир");
                } else {
                    SESSION.start(client);
                    notify(client, "Проверка видимых частиц началась (1 сек.)");
                }
            }

            if (SESSION.shouldFinish()) {
                SESSION.stop();
                boolean found = SESSION.particleEvents() > 0;
                if (found) {
                    showMarkers();
                    notify(client, "Найдено: видимые частицы. Их места обведены чёрным.");
                } else {
                    notify(client, "Не найдено: видимые частицы за время проверки.");
                }
            }
        });

        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (MARKERS.isEmpty() || context.consumers() == null) return;

            var cameraPos = context.gameRenderer().getCamera().getCameraPos();
            var matrices = context.matrices();
            matrices.push();
            matrices.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

            VertexConsumer lines = context.consumers().getBuffer(RenderLayers.LINES);
            for (BlockPos pos : MARKERS.keySet()) {
                VertexRendering.drawOutline(
                        matrices, lines, VoxelShapes.fullCube(),
                        pos.getX(), pos.getY(), pos.getZ(),
                        MARKER_COLOR, 2.0f
                );
            }

            matrices.pop();
        });
    }

    public static void observeParticle(String type, double x, double y, double z) {
        SESSION.recordParticle(type, x, y, z);
    }

    private static void showMarkers() {
        long expiresAt = System.currentTimeMillis() + MARKER_LIFETIME_MS;
        for (ParticleRecord record : SESSION.particles()) {
            if (MARKERS.size() >= MARKER_LIMIT) break;
            BlockPos pos = BlockPos.ofFloored(record.x(), record.y(), record.z());
            MARKERS.put(pos, expiresAt);
        }
    }

    private static void removeExpiredMarkers() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<BlockPos, Long>> iterator = MARKERS.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue() <= now) iterator.remove();
        }
    }

    private static void notify(MinecraftClient client, String message) {
        if (client.player != null) {
            client.player.sendMessage(Text.literal("[SpawnerAudit] " + message), false);
        }
    }
}
