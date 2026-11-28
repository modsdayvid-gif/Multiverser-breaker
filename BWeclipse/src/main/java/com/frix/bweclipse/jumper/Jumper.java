package com.frix.bweclipse.jumper;

import org.bukkit.Location;

/** Uma área de jumper (jump pad) definida por uma seleção do WorldEdit. */
public final class Jumper {

    public enum Mode {
        /** Lança na direção que o jogador está olhando (só horizontal). */
        LOOK,
        /** Lança numa direção fixa (yaw). */
        FIXED,
        /** Lança só para cima. */
        UP
    }

    private final String name;
    private String world;
    private int minX, minY, minZ, maxX, maxY, maxZ;

    /** Distância para frente, em blocos. */
    private double power;
    /** Altura máxima do arco, em blocos. */
    private double height;
    private Mode mode = Mode.LOOK;
    private float yaw;
    private long cooldownMs;
    private boolean sound = true;
    private boolean particles = true;
    private boolean enabled = true;
    /** Duração do voo em ticks (0 = automática, calculada pela distância/altura). */
    private int impulseTicks = 0;

    public Jumper(String name, double power, double height, long cooldownMs) {
        this.name = name;
        this.power = power;
        this.height = height;
        this.cooldownMs = cooldownMs;
    }

    public void setArea(String world, int x1, int y1, int z1, int x2, int y2, int z2) {
        this.world = world;
        this.minX = Math.min(x1, x2);
        this.minY = Math.min(y1, y2);
        this.minZ = Math.min(z1, z2);
        this.maxX = Math.max(x1, x2);
        this.maxY = Math.max(y1, y2);
        this.maxZ = Math.max(z1, z2);
    }

    /**
     * Verifica se a posição dos pés do jogador está na área. Também considera o bloco
     * logo abaixo dos pés, para funcionar quando a seleção é só o "piso" do jumper.
     */
    public boolean contains(double x, double y, double z) {
        if (x < minX || x >= maxX + 1 || z < minZ || z >= maxZ + 1) return false;
        return inY(y) || inY(y - 0.5);
    }

    private boolean inY(double y) {
        return y >= minY && y < maxY + 1;
    }

    public boolean contains(Location l) {
        return contains(l.getX(), l.getY(), l.getZ());
    }

    public long volume() {
        return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
    }

    public String getName() { return name; }
    public String getWorld() { return world; }
    public int getMinX() { return minX; }
    public int getMinY() { return minY; }
    public int getMinZ() { return minZ; }
    public int getMaxX() { return maxX; }
    public int getMaxY() { return maxY; }
    public int getMaxZ() { return maxZ; }
    public double getDistance() { return power; }
    public void setDistance(double power) { this.power = power; }
    public double getPeakHeight() { return height; }
    public void setPeakHeight(double height) { this.height = height; }
    public Mode getMode() { return mode; }
    public void setMode(Mode mode) { this.mode = mode; }
    public float getYaw() { return yaw; }
    public void setYaw(float yaw) { this.yaw = yaw; }
    public long getCooldownMs() { return cooldownMs; }
    public void setCooldownMs(long cooldownMs) { this.cooldownMs = cooldownMs; }
    public boolean isSound() { return sound; }
    public void setSound(boolean sound) { this.sound = sound; }
    public boolean isParticles() { return particles; }
    public void setParticles(boolean particles) { this.particles = particles; }
    public int getImpulseTicks() { return impulseTicks; }
    public void setImpulseTicks(int impulseTicks) { this.impulseTicks = impulseTicks; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
