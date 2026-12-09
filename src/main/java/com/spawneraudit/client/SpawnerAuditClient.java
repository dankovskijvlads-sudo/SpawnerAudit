package com.spawneraudit.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Reports only particle events actually received by the client.
 * It does not infer or locate server-hidden blocks.
 */
public final class SpawnerAuditClient implements ClientModInitializer {
    private static final DiagnosticSession SESSION = new DiagnosticSession();
    private static final int MARKER_LIMIT = 24;
    private static KeyBinding scanKey;

    @Override
    public void onInitializeClient() {
        SESSION.configure(48, 1);
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("spawneraudit", "main"));
        scanKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.spawneraudit.scan", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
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
                    showMarkers(client);
                    notify(client, "Найдено: видимые частицы. Отмечены их места.");
                } else {
                    notify(client, "Не найдено: видимые частицы за время проверки.");
                }
            }
        });
    }

    public static void observeParticle(String type, double x, double y, double z) {
        SESSION.recordParticle(type, x, y, z);
    }

    private static void showMarkers(MinecraftClient client) {
        if (client.world == null) return;
        List<double[]> shown = new ArrayList<>();
        for (ParticleRecord record : SESSION.particles()) {
            if (shown.size() >= MARKER_LIMIT) break;
            boolean duplicate = false;
            for (double[] point : shown) {
                double dx = point[0] - record.x();
                double dy = point[1] - record.y();
                double dz = point[2] - record.z();
                if (dx * dx + dy * dy + dz * dz < 0.25) {
                    duplicate = true;
                    break;
                }
            }
            if (duplicate) continue;
            shown.add(new double[]{record.x(), record.y(), record.z()});
            // Add a client-side marker at a particle position the client actually observed.
            client.world.addParticleClient(ParticleTypes.END_ROD,
                    record.x(), record.y(), record.z(), 0.0, 0.015, 0.0);
        }
    }

    private static void notify(MinecraftClient client, String message) {
        if (client.player != null) {
            client.player.sendMessage(Text.literal("[SpawnerAudit] " + message), false);
        }
    }
}
