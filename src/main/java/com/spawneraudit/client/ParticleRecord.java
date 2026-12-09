package com.spawneraudit.client;

public record ParticleRecord(long elapsedMs, String particleType, double x, double y, double z,
                             double distance, String classification) { }
