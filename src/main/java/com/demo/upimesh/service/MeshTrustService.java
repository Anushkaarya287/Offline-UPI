package com.demo.upimesh.service;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Adaptive trust layer for the offline mesh.
 *
 * Each relay/bridge starts trusted and its score changes with observed
 * behaviour. This is deliberately in-memory for the demo; production would
 * persist reputation in a shared store.
 */
@Service
public class MeshTrustService {

    public static final int START_SCORE = 100;
    public static final int QUARANTINE_THRESHOLD = 20;

    private final Map<String, DeviceTrust> devices = new ConcurrentHashMap<>();

    public DeviceTrust registerDevice(String deviceId) {
        return devices.computeIfAbsent(deviceId, id -> new DeviceTrust(id, START_SCORE));
    }

    public boolean isAllowed(String deviceId) {
        DeviceTrust d = registerDevice(deviceId);
        return !d.quarantined && d.score >= QUARANTINE_THRESHOLD;
    }

    public DeviceTrust rewardForward(String deviceId) {
        return change(deviceId, 2, "valid delivery");
    }

    public DeviceTrust recordDuplicate(String deviceId) {
        return change(deviceId, -5, "duplicate delivery");
    }

    public DeviceTrust recordTampered(String deviceId) {
        return change(deviceId, -25, "tampered/invalid ciphertext");
    }

    public DeviceTrust recordReplay(String deviceId) {
        return change(deviceId, -20, "replay/stale packet");
    }

    public DeviceTrust recordFlood(String deviceId) {
        return change(deviceId, -15, "packet flooding");
    }

    public DeviceTrust simulateAttack(String deviceId, String type) {
        return switch (type.toUpperCase(Locale.ROOT)) {
            case "REPLAY" -> recordReplay(deviceId);
            case "TAMPERED" -> recordTampered(deviceId);
            case "DUPLICATE" -> recordDuplicate(deviceId);
            case "FLOOD" -> recordFlood(deviceId);
            default -> throw new IllegalArgumentException(
                    "Unknown attack type. Use REPLAY, TAMPERED, DUPLICATE or FLOOD");
        };
    }

    public List<DeviceTrust> snapshots() {
        return devices.values().stream()
                .sorted(Comparator.comparing(DeviceTrust::deviceId))
                .toList();
    }

    public DeviceTrust snapshot(String deviceId) {
        return registerDevice(deviceId);
    }

    public int healthyCount() {
        return (int) devices.values().stream()
                .filter(d -> !d.quarantined && d.score >= 70).count();
    }

    public int watchCount() {
        return (int) devices.values().stream()
                .filter(d -> !d.quarantined && d.score >= QUARANTINE_THRESHOLD && d.score < 70).count();
    }

    public int quarantinedCount() {
        return (int) devices.values().stream().filter(d -> d.quarantined).count();
    }

    public void reset() {
        devices.clear();
    }

    private DeviceTrust change(String deviceId, int delta, String reason) {
        DeviceTrust d = registerDevice(deviceId);
        synchronized (d) {
            d.score = Math.max(0, Math.min(100, d.score + delta));
            if (delta < 0) d.threats++;
            d.lastEvent = reason;
            d.lastUpdated = Instant.now().toEpochMilli();
            if (d.score < QUARANTINE_THRESHOLD) d.quarantined = true;
            return d;
        }
    }

    public static final class DeviceTrust {
        private final String deviceId;
        private volatile int score;
        private volatile int threats;
        private volatile boolean quarantined;
        private volatile String lastEvent = "registered";
        private volatile long lastUpdated = Instant.now().toEpochMilli();

        public DeviceTrust(String deviceId, int score) {
            this.deviceId = deviceId;
            this.score = score;
        }

        public String deviceId() { return deviceId; }
        public int score() { return score; }
        public int threats() { return threats; }
        public boolean quarantined() { return quarantined; }
        public String lastEvent() { return lastEvent; }
        public long lastUpdated() { return lastUpdated; }

        public String status() {
            if (quarantined) return "QUARANTINED";
            if (score >= 70) return "SAFE";
            return "WATCH";
        }
    }
}
