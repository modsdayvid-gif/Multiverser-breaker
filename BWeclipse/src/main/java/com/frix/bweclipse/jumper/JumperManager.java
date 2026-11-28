package com.frix.bweclipse.jumper;

import com.frix.bweclipse.BWeclipsePlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.Registry;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Guarda os jumpers (jumpers.yml), detecta quando o jogador pisa neles e faz o lançamento. */
public class JumperManager implements Listener {

    public static final String PERM_USE = "bweclipse.jumper.use";
    public static final String PERM_ADMIN = "bweclipse.jumper.admin";

    private static final Map<String, String> DEFAULT_MESSAGES = new LinkedHashMap<>();

    static {
        Map<String, String> m = DEFAULT_MESSAGES;
        m.put("jumper-no-we", "{prefix}&cWorldEdit não encontrado. Instale o WorldEdit (ou FAWE) para marcar áreas.");
        m.put("jumper-no-selection", "{prefix}&cFaça uma seleção com o WorldEdit primeiro: &f//wand &c(pos1 e pos2).");
        m.put("jumper-invalid-name", "{prefix}&cNome inválido. Use letras, números, &f_ &ce &f- &c(até 24 caracteres).");
        m.put("jumper-exists", "{prefix}&cJá existe um jumper chamado &f{name}&c. Use &f/jumper redefine {name}&c.");
        m.put("jumper-not-found", "{prefix}&cJumper &f{name} &cnão encontrado.");
        m.put("jumper-created", "{prefix}&aJumper &f{name} &acriado em &f{world} &7({size} blocos)&a.");
        m.put("jumper-redefined", "{prefix}&aÁrea do jumper &f{name} &aatualizada &7({size} blocos)&a.");
        m.put("jumper-deleted", "{prefix}&aJumper &f{name} &aremovido.");
        m.put("jumper-list-empty", "{prefix}&7Nenhum jumper criado.");
        m.put("jumper-list-header", "&8&m   &r &6Jumpers &7({count}) &8&m   ");
        m.put("jumper-list-line", "&8• &f{name} &7[{world}] &8» &7frente &f{power}b &7cima &f{height}b &7modo &f{mode} {state}");
        m.put("jumper-info-header", "&8&m   &r &6Jumper &f{name} &8&m   ");
        m.put("jumper-info-line", "&7{key}: &f{value}");
        m.put("jumper-set-ok", "{prefix}&aJumper &f{name}&a: &e{key} &a= &f{value}");
        m.put("jumper-invalid-value", "{prefix}&cValor inválido para &f{key}&c: &f{value}");
        m.put("jumper-invalid-key", "{prefix}&cOpção inválida. Use: &ffrente, cima, mode, yaw, cooldown, sound, particles, enabled");
        m.put("jumper-tp", "{prefix}&aTeleportado para o jumper &f{name}&a.");
        m.put("jumper-show", "{prefix}&aMostrando a área de &f{name} &apor &e{seconds}s&a.");
        m.put("jumper-wand", "{prefix}&aUse a varinha do WorldEdit: clique esquerdo = pos1, direito = pos2. Depois &f/jumper create <nome>&a.");
        m.put("jumper-reload", "{prefix}&aJumpers recarregados &7({count})&a.");
        m.put("jumper-world-missing", "{prefix}&cO mundo &f{world} &cnão está carregado.");
    }

    private final BWeclipsePlugin plugin;
    private final File file;

    private final Map<String, Jumper> jumpers = new LinkedHashMap<>();
    private final Map<String, List<Jumper>> byWorld = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    /** uuid -> {momento do lançamento, expira em}. Evita dano de queda depois do lançamento. */
    private final Map<UUID, long[]> fallProtection = new HashMap<>();
    /** Jogadores em voo (impulso ativo). */
    private final Map<UUID, BukkitTask> flights = new HashMap<>();

    private Sound launchSound = Sound.ENTITY_FIREWORK_ROCKET_LAUNCH;
    private Particle launchParticle = Particle.CLOUD;

    public JumperManager(BWeclipsePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "jumpers.yml");
    }

    // ------------------------------------------------------------------ ciclo de vida

    /** Chame no onEnable do BWeclipse. */
    public void enable() {
        load();
        Bukkit.getPluginManager().registerEvents(this, plugin);
        PluginCommand cmd = plugin.getCommand("jumper");
        if (cmd != null) {
            JumperCommand executor = new JumperCommand(plugin, this);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }
        plugin.getLogger().info("Sistema de jumpers carregado: " + jumpers.size() + " jumper(s)."
                + (WorldEditHook.plugin() == null ? " (WorldEdit não encontrado - /jumper create indisponível)" : ""));
    }

    public boolean hasWorldEdit() {
        try {
            return WorldEditHook.plugin() != null;
        } catch (NoClassDefFoundError e) {
            return false;
        }
    }

    /** Seleção atual do WorldEdit do jogador, ou null. Só chame se {@link #hasWorldEdit()}. */
    WorldEditHook.Selection selectionOf(Player player) {
        return WorldEditHook.getSelection(player);
    }

    // ------------------------------------------------------------------ dados

    public void load() {
        jumpers.clear();
        cooldowns.clear();
        fallProtection.clear();
        for (BukkitTask t : flights.values()) t.cancel();
        flights.clear();

        launchSound = parseSound(plugin.getConfig().getString("jumpers.sound"), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH);
        launchParticle = parseEnum(Particle.class, plugin.getConfig().getString("jumpers.particle"), Particle.CLOUD);

        if (file.exists()) {
            YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
            ConfigurationSection root = yml.getConfigurationSection("jumpers");
            if (root != null) {
                for (String key : root.getKeys(false)) {
                    ConfigurationSection s = root.getConfigurationSection(key);
                    if (s == null) continue;
                    Jumper j = new Jumper(key, s.getDouble("distance", defaultDistance()),
                            s.getDouble("peak-height", defaultPeakHeight()), s.getLong("cooldown-ms", defaultCooldown()));
                    j.setArea(s.getString("world", "world"),
                            s.getInt("min.x"), s.getInt("min.y"), s.getInt("min.z"),
                            s.getInt("max.x"), s.getInt("max.y"), s.getInt("max.z"));
                    j.setMode(parseEnum(Jumper.Mode.class, s.getString("mode"), Jumper.Mode.LOOK));
                    j.setYaw((float) s.getDouble("yaw", 0));
                    j.setSound(s.getBoolean("sound", true));
                    j.setParticles(s.getBoolean("particles", true));
                    j.setEnabled(s.getBoolean("enabled", true));
                    j.setImpulseTicks(s.getInt("impulse-ticks", defaultImpulse()));
                    jumpers.put(key.toLowerCase(Locale.ROOT), j);
                }
            }
        }
        rebuildIndex();
    }

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        for (Jumper j : jumpers.values()) {
            String p = "jumpers." + j.getName() + ".";
            yml.set(p + "world", j.getWorld());
            yml.set(p + "min.x", j.getMinX());
            yml.set(p + "min.y", j.getMinY());
            yml.set(p + "min.z", j.getMinZ());
            yml.set(p + "max.x", j.getMaxX());
            yml.set(p + "max.y", j.getMaxY());
            yml.set(p + "max.z", j.getMaxZ());
            yml.set(p + "distance", j.getDistance());
            yml.set(p + "peak-height", j.getPeakHeight());
            yml.set(p + "mode", j.getMode().name());
            yml.set(p + "yaw", j.getYaw());
            yml.set(p + "cooldown-ms", j.getCooldownMs());
            yml.set(p + "sound", j.isSound());
            yml.set(p + "particles", j.isParticles());
            yml.set(p + "enabled", j.isEnabled());
            yml.set(p + "impulse-ticks", j.getImpulseTicks());
        }
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Não foi possível salvar jumpers.yml: " + e.getMessage());
        }
    }

    private void rebuildIndex() {
        byWorld.clear();
        for (Jumper j : jumpers.values()) {
            byWorld.computeIfAbsent(j.getWorld(), k -> new ArrayList<>()).add(j);
        }
    }

    public Jumper get(String name) {
        return name == null ? null : jumpers.get(name.toLowerCase(Locale.ROOT));
    }

    public List<Jumper> all() {
        return Collections.unmodifiableList(new ArrayList<>(jumpers.values()));
    }

    public static boolean validName(String name) {
        return name != null && name.matches("[A-Za-z0-9_-]{1,24}");
    }

    public Jumper create(String name, WorldEditHook.Selection sel) {
        Jumper j = new Jumper(name, defaultDistance(), defaultPeakHeight(), defaultCooldown());
        j.setImpulseTicks(defaultImpulse());
        j.setArea(sel.world, sel.minX, sel.minY, sel.minZ, sel.maxX, sel.maxY, sel.maxZ);
        jumpers.put(name.toLowerCase(Locale.ROOT), j);
        rebuildIndex();
        save();
        return j;
    }

    public void redefine(Jumper j, WorldEditHook.Selection sel) {
        j.setArea(sel.world, sel.minX, sel.minY, sel.minZ, sel.maxX, sel.maxY, sel.maxZ);
        rebuildIndex();
        save();
    }

    public void delete(Jumper j) {
        jumpers.remove(j.getName().toLowerCase(Locale.ROOT));
        rebuildIndex();
        save();
    }

    public double defaultDistance() {
        return plugin.getConfig().getDouble("jumpers.default-distance", 20.0);
    }

    public double defaultPeakHeight() {
        return plugin.getConfig().getDouble("jumpers.default-peak-height", 8.0);
    }

    public int defaultImpulse() {
        return plugin.getConfig().getInt("jumpers.default-impulse-ticks", 0);
    }

    public long defaultCooldown() {
        return plugin.getConfig().getLong("jumpers.default-cooldown-ms", 500L);
    }

    // ------------------------------------------------------------------ mensagens

    /** Mensagem do config.yml (messages.&lt;chave&gt;) ou o padrão embutido. Pares chave/valor substituem {chave}. */
    public String msg(String key, String... kv) {
        String raw = plugin.getConfig().getString("messages." + key);
        if (raw == null) raw = DEFAULT_MESSAGES.getOrDefault(key, key);
        raw = raw.replace("{prefix}", plugin.getConfig().getString("messages.prefix", "&8[&6BW&8] "));
        String out = ChatColor.translateAlternateColorCodes('&', raw);
        for (int i = 0; i + 1 < kv.length; i += 2) {
            out = out.replace("{" + kv[i] + "}", kv[i + 1] == null ? "" : kv[i + 1]);
        }
        return out;
    }

    // ------------------------------------------------------------------ lançamento

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Location to = e.getTo();
        if (to == null) return;
        Player p = e.getPlayer();

        if (!fallProtection.isEmpty()) {
            long[] prot = fallProtection.get(p.getUniqueId());
            if (prot != null) {
                long now = System.currentTimeMillis();
                if (now > prot[1] || (now - prot[0] > 400 && p.isOnGround())) {
                    fallProtection.remove(p.getUniqueId());
                }
            }
        }

        Location from = e.getFrom();
        if (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY() && from.getBlockZ() == to.getBlockZ()) {
            return;
        }
        if (to.getWorld() == null) return;
        List<Jumper> list = byWorld.get(to.getWorld().getName());
        if (list == null || list.isEmpty()) return;
        if (p.getGameMode() == GameMode.SPECTATOR || p.isDead() || p.isInsideVehicle()) return;

        for (Jumper j : list) {
            if (j.isEnabled() && j.contains(to)) {
                if (p.hasPermission(PERM_USE)) launch(p, j);
                return;
            }
        }
    }

    /** Velocidade máxima por tick usada no voo (o limite do pacote de velocidade do Minecraft é ~3.9). */
    private static final double MAX_SPEED = 3.5;
    private static final int MIN_TICKS = 12;
    private static final int MAX_TICKS = 600;

    public void launch(Player p, Jumper j) {
        if (flights.containsKey(p.getUniqueId())) return;
        long now = System.currentTimeMillis();
        Long last = cooldowns.get(p.getUniqueId());
        if (last != null && now - last < j.getCooldownMs()) return;
        cooldowns.put(p.getUniqueId(), now);

        Vector dir = new Vector(0, 0, 0);
        switch (j.getMode()) {
            case LOOK:
                dir = p.getLocation().getDirection().setY(0);
                if (dir.lengthSquared() < 1.0E-4) {
                    dir = new Vector(0, 0, 0);
                } else {
                    dir.normalize();
                }
                break;
            case FIXED:
                double rad = Math.toRadians(j.getYaw());
                dir = new Vector(-Math.sin(rad), 0, Math.cos(rad));
                break;
            case UP:
            default:
                break;
        }

        p.setFallDistance(0f);
        fallProtection.put(p.getUniqueId(), new long[]{now, now + 120_000L});
        startFlight(p, dir, j.getDistance(), j.getPeakHeight(), j.getImpulseTicks());

        Location loc = p.getLocation();
        World w = loc.getWorld();
        if (w == null) return;
        if (j.isSound()) w.playSound(loc, launchSound, 1.0f, 1.0f);
        if (j.isParticles()) w.spawnParticle(launchParticle, loc, 20, 0.3, 0.1, 0.3, 0.05);
    }

    /** Duração do voo: a configurada ou a mínima necessária para não passar da velocidade máxima. */
    static int flightTicks(double distance, double peak, int configured) {
        int min = (int) Math.ceil(Math.max(2.0 * distance / MAX_SPEED, 4.0 * peak / MAX_SPEED));
        int t = Math.max(MIN_TICKS, Math.max(min, configured));
        return Math.min(t, MAX_TICKS);
    }

    /**
     * Conduz o jogador por um arco calculado: horizontalmente percorre exatamente {@code distance} blocos
     * (ease-out, arrancada forte que vai suavizando) e verticalmente sobe {@code peak} blocos e volta ao nível
     * de saída exatamente quando completa a distância. Os dois valores são independentes: a duração do voo
     * se ajusta, então a distância é sempre a mesma, não importa a altura.
     */
    private void startFlight(Player p, Vector dir, double distance, double peak, int configuredTicks) {
        final double dist = dir.lengthSquared() == 0 ? 0 : distance;
        final int total = flightTicks(dist, peak, configuredTicks);
        final Vector origin = p.getLocation().toVector();
        final Vector hdir = dir.clone();
        final UUID id = p.getUniqueId();

        BukkitTask task = new BukkitRunnable() {
            int i = 0;
            int off = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead()) {
                    stop();
                    return;
                }
                Vector now = p.getLocation().toVector();
                Vector target = point(i);
                // pousou antes do fim (ex.: chão mais alto) ou bateu em algo e ficou para trás
                if (i >= 8 && i < total && p.isOnGround()) {
                    stop();
                    return;
                }
                if (now.distance(target) > 5.0) {
                    if (++off >= 3) {
                        stop();
                        return;
                    }
                } else {
                    off = 0;
                }
                if (i >= total) {
                    p.setVelocity(new Vector(0, Math.min(0, p.getVelocity().getY()), 0));
                    stop();
                    return;
                }
                Vector v = point(i + 1).subtract(target);
                v.add(target.clone().subtract(now).multiply(0.4));
                if (v.length() > MAX_SPEED) v.multiply(MAX_SPEED / v.length());
                p.setFallDistance(0f);
                p.setVelocity(v);
                i++;
            }

            private Vector point(int t) {
                double u = Math.min(1.0, (double) t / total);
                double s = dist * (1 - (1 - u) * (1 - u));
                double y = 4 * peak * u * (1 - u);
                return origin.clone().add(hdir.clone().multiply(s)).add(new Vector(0, y, 0));
            }

            private void stop() {
                cancel();
                flights.remove(id);
            }
        }.runTaskTimer(plugin, 0L, 1L);
        flights.put(id, task);
    }

    /** Sem isso o servidor expulsa quem fica "voando" mais de ~4s (Flying is not enabled on this server). */
    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onKick(PlayerKickEvent e) {
        String reason = e.getReason();
        if (flights.containsKey(e.getPlayer().getUniqueId()) && reason != null
                && reason.toLowerCase(Locale.ROOT).contains("flying")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL || !(e.getEntity() instanceof Player)) return;
        Player p = (Player) e.getEntity();
        long[] prot = fallProtection.get(p.getUniqueId());
        if (prot == null) return;
        e.setCancelled(true);
        fallProtection.remove(p.getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        cooldowns.remove(e.getPlayer().getUniqueId());
        fallProtection.remove(e.getPlayer().getUniqueId());
        BukkitTask t = flights.remove(e.getPlayer().getUniqueId());
        if (t != null) t.cancel();
    }

    // ------------------------------------------------------------------ util

    private static <T extends Enum<T>> T parseEnum(Class<T> type, String value, T fallback) {
        if (value == null) return fallback;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private static Sound parseSound(String value, Sound fallback) {
        if (value == null) return fallback;
        for (Sound sound : Registry.SOUNDS) {
            if (sound.name().equalsIgnoreCase(value.trim())) return sound;
        }
        return fallback;
    }
}
