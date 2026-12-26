package dev.vexline.crafttotems.database;

import dev.vexline.crafttotems.totem.TotemType;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerProfile {
    private final UUID uuid;
    private String name;
    private TotemType type;
    private int tier;
    private double xp;
    private UUID instanceId;
    private boolean awaitingChoice;
    private long lastRebirthAt;
    private final Set<String> discoveredBiomes;

    public PlayerProfile(UUID uuid, String name, TotemType type, int tier, double xp, UUID instanceId,
                         boolean awaitingChoice, long lastRebirthAt, Set<String> discoveredBiomes) {
        this.uuid = uuid;
        this.name = name;
        this.type = type;
        this.tier = tier;
        this.xp = xp;
        this.instanceId = instanceId == null ? UUID.randomUUID() : instanceId;
        this.awaitingChoice = awaitingChoice;
        this.lastRebirthAt = lastRebirthAt;
        this.discoveredBiomes = ConcurrentHashMap.newKeySet();
        if (discoveredBiomes != null) {
            this.discoveredBiomes.addAll(discoveredBiomes);
        }
    }

    public PlayerProfile copy() {
        return new PlayerProfile(uuid, name, type, tier, xp, instanceId, awaitingChoice, lastRebirthAt, discoveredBiomes);
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public TotemType getType() {
        return type;
    }

    public void setType(TotemType type) {
        this.type = type;
    }

    public int getTier() {
        return tier;
    }

    public void setTier(int tier) {
        this.tier = tier;
    }

    public double getXp() {
        return xp;
    }

    public void setXp(double xp) {
        this.xp = Math.max(0.0, xp);
    }

    public UUID getInstanceId() {
        return instanceId;
    }

    public void setInstanceId(UUID instanceId) {
        this.instanceId = instanceId == null ? UUID.randomUUID() : instanceId;
    }

    public boolean isAwaitingChoice() {
        return awaitingChoice;
    }

    public void setAwaitingChoice(boolean awaitingChoice) {
        this.awaitingChoice = awaitingChoice;
    }

    public boolean hasChosenTotem() {
        return type != null && !awaitingChoice;
    }

    public long getLastRebirthAt() {
        return lastRebirthAt;
    }

    public void setLastRebirthAt(long lastRebirthAt) {
        this.lastRebirthAt = lastRebirthAt;
    }

    public Set<String> getDiscoveredBiomes() {
        return discoveredBiomes;
    }
}
