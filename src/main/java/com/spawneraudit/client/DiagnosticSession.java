package com.spawneraudit.client;

import net.minecraft.client.MinecraftClient;

import java.util.*;

 /** Records client-observed particle and chunk lifecycle events during a test window. */
public final class DiagnosticSession {
    public static final int MAX_PARTICLES = 10_000;
    private static final int MAX_CHUNK_EVENTS = 256;

    private boolean active;
    private long startedAt;
    private long endedAt;
    private int radius = 48;
    private int durationSeconds = 10;
    private double centerX;
    private double centerY;
    private double centerZ;
    private int particleEvents;
    private int chunkLoads;
    private int chunkUnloads;
    private boolean truncated;
    private final List<ParticleRecord> particles = new ArrayList<>();
    private final List<String> chunkEvents = new ArrayList<>();
    private final Map<String, Integer> particleTypes = new TreeMap<>();

    public void configure(int radius, int durationSeconds) {
        this.radius = Math.max(8, Math.min(128, radius));
        this.durationSeconds = Math.max(1, Math.min(20, durationSeconds));
    }

    public void start(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        active = true;
        startedAt = System.currentTimeMillis();
        endedAt = 0;
        centerX = client.player.getX();
        centerY = client.player.getY();
        centerZ = client.player.getZ();
        particleEvents = 0;
        chunkLoads = 0;
        chunkUnloads = 0;
        truncated = false;
        particles.clear();
        chunkEvents.clear();
        particleTypes.clear();
    }

    public boolean shouldFinish() {
        return active && System.currentTimeMillis() - startedAt >= durationSeconds * 1000L;
    }

    public void stop() {
        if (!active) return;
        active = false;
        endedAt = System.currentTimeMillis();
    }

    public boolean isActive() { return active; }
    public int radius() { return radius; }
    public int durationSeconds() { return durationSeconds; }
    public int particleEvents() { return particleEvents; }
    public int chunkLoads() { return chunkLoads; }
    public int chunkUnloads() { return chunkUnloads; }
    public boolean truncated() { return truncated; }
    public long elapsedMs() {
        if (startedAt == 0) return 0;
        return (active ? System.currentTimeMillis() : endedAt) - startedAt;
    }
    public Map<String, Integer> particleTypes() { return Collections.unmodifiableMap(particleTypes); }
    public List<ParticleRecord> particles() { return Collections.unmodifiableList(particles); }
    public List<String> chunkEvents() { return Collections.unmodifiableList(chunkEvents); }

    public void onChunkLoad(int chunkX, int chunkZ) {
        if (!active) return;
        chunkLoads++;
        addChunkEvent("LOAD " + chunkX + "," + chunkZ);
    }

    public void onChunkUnload(int chunkX, int chunkZ) {
        if (!active) return;
        chunkUnloads++;
        addChunkEvent("UNLOAD " + chunkX + "," + chunkZ);
    }

    private void addChunkEvent(String event) {
        if (chunkEvents.size() < MAX_CHUNK_EVENTS) {
            chunkEvents.add(elapsedMs() + "ms " + event);
        }
    }

    public void recordParticle(String type, double x, double y, double z) {
        if (!active) return;
        double dx = centerX - x;
        double dy = centerY - y;
        double dz = centerZ - z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance > radius) return;
        if (particles.size() >= MAX_PARTICLES) {
            truncated = true;
            return;
        }
        particleEvents++;
        particleTypes.merge(type, 1, Integer::sum);
        particles.add(new ParticleRecord(elapsedMs(), type, x, y, z, distance, "UNKNOWN_SOURCE"));
    }
}
