package com.spawneraudit.client;

import net.minecraft.client.MinecraftClient;
import java.util.*;

/** A bounded, client-observed diagnostic window. It never inspects hidden server blocks. */
public final class DiagnosticSession {
    public static final int MAX_PARTICLES = 10_000;

    private boolean active;
    private long startedAt;
    private long endedAt;
    private int radius = 48;
    private int durationSeconds = 1;
    private double centerX;
    private double centerY;
    private double centerZ;
    private int particleEvents;
    private int chunkLoads;
    private int chunkUnloads;
    private int renderInvalidations;
    private boolean automaticReloadRequested;
    private boolean manualReloadRequested;
    private boolean truncated;
    private final List<ParticleRecord> particles = new ArrayList<>();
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
        renderInvalidations = 0;
        automaticReloadRequested = false;
        manualReloadRequested = false;
        truncated = false;
        particles.clear();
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
    public int renderInvalidations() { return renderInvalidations; }
    public boolean truncated() { return truncated; }
    public long startedAt() { return startedAt; }
    public long endedAt() { return endedAt; }
    public long elapsedMs() {
        if (startedAt == 0) return 0;
        return (active ? System.currentTimeMillis() : endedAt) - startedAt;
    }
    public double centerX() { return centerX; }
    public double centerY() { return centerY; }
    public double centerZ() { return centerZ; }
    public Map<String, Integer> particleTypes() { return Collections.unmodifiableMap(particleTypes); }
    public List<ParticleRecord> particles() { return Collections.unmodifiableList(particles); }

    public boolean automaticReloadRequested() { return automaticReloadRequested; }
    public boolean manualReloadRequested() { return manualReloadRequested; }
    public void markAutomaticReload() { if (active) automaticReloadRequested = true; }
    public void markManualReload() { if (active) manualReloadRequested = true; }

    public void onChunkLoad() { if (active) chunkLoads++; }
    public void onChunkUnload() { if (active) chunkUnloads++; }
    public void onRenderInvalidation() { if (active) renderInvalidations++; }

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
