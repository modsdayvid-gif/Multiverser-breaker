package com.frix.bweclipse.jumper;

import com.frix.bweclipse.BWeclipsePlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** /jumper (alias /jumpers) - gerenciamento dos jumpers usando seleção do WorldEdit. */
public class JumperCommand implements TabExecutor {

    private static final List<String> SUBS = Arrays.asList(
            "create", "redefine", "delete", "list", "info", "set", "velocity", "toggle", "tp", "show", "wand", "reload");
    private static final List<String> KEYS = Arrays.asList(
            "frente", "cima", "impulso", "power", "height", "mode", "yaw", "cooldown", "sound", "particles", "enabled");

    private final BWeclipsePlugin plugin;
    private final JumperManager mgr;

    public JumperCommand(BWeclipsePlugin plugin, JumperManager mgr) {
        this.plugin = plugin;
        this.mgr = mgr;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission(JumperManager.PERM_ADMIN)) {
            plugin.getMsg().send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            help(sender, label);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create":
            case "criar":
                return create(sender, args, false);
            case "redefine":
            case "redefinir":
                return create(sender, args, true);
            case "delete":
            case "remove":
            case "remover":
                return delete(sender, args);
            case "list":
            case "lista":
                return list(sender);
            case "info":
                return info(sender, args);
            case "set":
                return set(sender, args);
            case "velocity":
            case "vel":
            case "lancar":
                return velocity(sender, args);
            case "toggle":
                return toggle(sender, args);
            case "tp":
                return tp(sender, args);
            case "show":
            case "ver":
                return show(sender, args);
            case "wand":
                return wand(sender);
            case "reload":
                mgr.load();
                sender.sendMessage(mgr.msg("jumper-reload", "count", String.valueOf(mgr.all().size())));
                return true;
            default:
                help(sender, label);
                return true;
        }
    }

    // ------------------------------------------------------------------ subcomandos

    private boolean create(CommandSender sender, String[] args, boolean redefine) {
        Player p = player(sender);
        if (p == null) return true;
        if (args.length < 2) {
            sender.sendMessage(color("&cUse: &f/jumper " + (redefine ? "redefine" : "create") + " <nome>"));
            return true;
        }
        String name = args[1];
        if (!mgr.hasWorldEdit()) {
            sender.sendMessage(mgr.msg("jumper-no-we"));
            return true;
        }
        Jumper existing = mgr.get(name);
        if (redefine && existing == null) {
            sender.sendMessage(mgr.msg("jumper-not-found", "name", name));
            return true;
        }
        if (!redefine) {
            if (!JumperManager.validName(name)) {
                sender.sendMessage(mgr.msg("jumper-invalid-name"));
                return true;
            }
            if (existing != null) {
                sender.sendMessage(mgr.msg("jumper-exists", "name", existing.getName()));
                return true;
            }
        }

        WorldEditHook.Selection sel = mgr.selectionOf(p);
        if (sel == null) {
            sender.sendMessage(mgr.msg("jumper-no-selection"));
            return true;
        }

        Jumper j;
        if (redefine) {
            j = existing;
            mgr.redefine(j, sel);
        } else {
            j = mgr.create(name, sel);
        }
        sender.sendMessage(mgr.msg(redefine ? "jumper-redefined" : "jumper-created",
                "name", j.getName(), "world", j.getWorld(), "size", String.valueOf(j.volume())));
        return true;
    }

    private boolean delete(CommandSender sender, String[] args) {
        Jumper j = find(sender, args, "delete");
        if (j == null) return true;
        mgr.delete(j);
        sender.sendMessage(mgr.msg("jumper-deleted", "name", j.getName()));
        return true;
    }

    private boolean list(CommandSender sender) {
        List<Jumper> all = mgr.all();
        if (all.isEmpty()) {
            sender.sendMessage(mgr.msg("jumper-list-empty"));
            return true;
        }
        sender.sendMessage(mgr.msg("jumper-list-header", "count", String.valueOf(all.size())));
        for (Jumper j : all) {
            sender.sendMessage(mgr.msg("jumper-list-line",
                    "name", j.getName(), "world", j.getWorld(),
                    "power", fmt(j.getDistance()), "height", fmt(j.getPeakHeight()),
                    "mode", j.getMode().name().toLowerCase(Locale.ROOT),
                    "state", j.isEnabled() ? "&a✔" : "&c✘"));
        }
        return true;
    }

    private boolean info(CommandSender sender, String[] args) {
        Jumper j = find(sender, args, "info");
        if (j == null) return true;
        sender.sendMessage(mgr.msg("jumper-info-header", "name", j.getName()));
        line(sender, "Mundo", j.getWorld());
        line(sender, "Pos1", j.getMinX() + ", " + j.getMinY() + ", " + j.getMinZ());
        line(sender, "Pos2", j.getMaxX() + ", " + j.getMaxY() + ", " + j.getMaxZ());
        line(sender, "Tamanho", j.volume() + " blocos");
        line(sender, "Frente (blocos)", fmt(j.getDistance()));
        line(sender, "Cima (altura máx., blocos)", fmt(j.getPeakHeight()));
        line(sender, "Modo", j.getMode().name().toLowerCase(Locale.ROOT)
                + (j.getMode() == Jumper.Mode.FIXED ? " (yaw " + fmt(j.getYaw()) + ")" : ""));
        line(sender, "Duração do voo", j.getImpulseTicks() == 0 ? "automático" : j.getImpulseTicks() + " ticks (mín. calculado se necessário)");
        line(sender, "Cooldown", j.getCooldownMs() + "ms");
        line(sender, "Som / Partículas", j.isSound() + " / " + j.isParticles());
        line(sender, "Ativo", String.valueOf(j.isEnabled()));
        return true;
    }

    private boolean set(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(mgr.msg("jumper-invalid-key"));
            return true;
        }
        Jumper j = mgr.get(args[1]);
        if (j == null) {
            sender.sendMessage(mgr.msg("jumper-not-found", "name", args[1]));
            return true;
        }
        String key = args[2].toLowerCase(Locale.ROOT);
        String value = args[3];
        try {
            switch (key) {
                case "power":
                case "forca":
                case "frente":
                case "forward":
                    j.setDistance(clamp(Double.parseDouble(value.replace(',', '.')), 0, 300));
                    break;
                case "height":
                case "altura":
                case "cima":
                case "up":
                    j.setPeakHeight(clamp(Double.parseDouble(value.replace(',', '.')), 0, 300));
                    break;
                case "mode":
                case "modo":
                    j.setMode(Jumper.Mode.valueOf(value.toUpperCase(Locale.ROOT)));
                    break;
                case "yaw":
                    if (value.equalsIgnoreCase("aqui") || value.equalsIgnoreCase("here")) {
                        Player p = player(sender);
                        if (p == null) return true;
                        j.setYaw(p.getLocation().getYaw());
                    } else {
                        j.setYaw(Float.parseFloat(value));
                    }
                    j.setMode(Jumper.Mode.FIXED);
                    value = fmt(j.getYaw());
                    break;
                case "impulse":
                case "impulso":
                case "duracao":
                    j.setImpulseTicks((int) clamp(Integer.parseInt(value), 0, 600));
                    break;
                case "cooldown":
                    j.setCooldownMs((long) clamp(Long.parseLong(value), 0, 60_000));
                    break;
                case "sound":
                case "som":
                    j.setSound(bool(value));
                    break;
                case "particles":
                case "particulas":
                    j.setParticles(bool(value));
                    break;
                case "enabled":
                case "ativo":
                    j.setEnabled(bool(value));
                    break;
                default:
                    sender.sendMessage(mgr.msg("jumper-invalid-key"));
                    return true;
            }
        } catch (IllegalArgumentException ex) {
            sender.sendMessage(mgr.msg("jumper-invalid-value", "key", key, "value", value));
            return true;
        }
        mgr.save();
        sender.sendMessage(mgr.msg("jumper-set-ok", "name", j.getName(), "key", key, "value", value));
        return true;
    }

    /** /jumper velocity <nome> <frente> <cima> */
    private boolean velocity(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(color("&cUse: &f/jumper velocity <nome> <frente> <cima> &7(em blocos, ex: 70 15)"));
            return true;
        }
        Jumper j = mgr.get(args[1]);
        if (j == null) {
            sender.sendMessage(mgr.msg("jumper-not-found", "name", args[1]));
            return true;
        }
        double forward, up;
        try {
            forward = clamp(Double.parseDouble(args[2].replace(',', '.')), 0, 300);
            up = clamp(Double.parseDouble(args[3].replace(',', '.')), 0, 300);
        } catch (NumberFormatException ex) {
            sender.sendMessage(mgr.msg("jumper-invalid-value", "key", "velocity", "value", args[2] + " " + args[3]));
            return true;
        }
        j.setDistance(forward);
        j.setPeakHeight(up);
        mgr.save();
        sender.sendMessage(mgr.msg("jumper-set-ok", "name", j.getName(), "key", "frente/cima", "value", fmt(forward) + " / " + fmt(up)));
        return true;
    }

    private boolean toggle(CommandSender sender, String[] args) {
        Jumper j = find(sender, args, "toggle");
        if (j == null) return true;
        j.setEnabled(!j.isEnabled());
        mgr.save();
        sender.sendMessage(mgr.msg("jumper-set-ok", "name", j.getName(), "key", "enabled", "value", String.valueOf(j.isEnabled())));
        return true;
    }

    private boolean tp(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return true;
        Jumper j = find(sender, args, "tp");
        if (j == null) return true;
        World w = Bukkit.getWorld(j.getWorld());
        if (w == null) {
            sender.sendMessage(mgr.msg("jumper-world-missing", "world", j.getWorld()));
            return true;
        }
        Location loc = new Location(w, (j.getMinX() + j.getMaxX() + 1) / 2.0, j.getMaxY() + 1,
                (j.getMinZ() + j.getMaxZ() + 1) / 2.0, p.getLocation().getYaw(), p.getLocation().getPitch());
        p.teleport(loc);
        sender.sendMessage(mgr.msg("jumper-tp", "name", j.getName()));
        return true;
    }

    private boolean show(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return true;
        Jumper j = find(sender, args, "show");
        if (j == null) return true;
        if (!p.getWorld().getName().equals(j.getWorld())) {
            sender.sendMessage(mgr.msg("jumper-world-missing", "world", j.getWorld()));
            return true;
        }
        final int seconds = 10;
        sender.sendMessage(mgr.msg("jumper-show", "name", j.getName(), "seconds", String.valueOf(seconds)));
        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!p.isOnline() || ticks >= seconds * 20 || !p.getWorld().getName().equals(j.getWorld())) {
                    cancel();
                    return;
                }
                drawBox(p, j);
                ticks += 5;
            }
        }.runTaskTimer(plugin, 0L, 5L);
        return true;
    }

    private boolean wand(CommandSender sender) {
        Player p = player(sender);
        if (p == null) return true;
        if (!mgr.hasWorldEdit()) {
            sender.sendMessage(mgr.msg("jumper-no-we"));
            return true;
        }
        p.performCommand("/wand");
        sender.sendMessage(mgr.msg("jumper-wand"));
        return true;
    }

    // ------------------------------------------------------------------ util

    private static void drawBox(Player p, Jumper j) {
        double x0 = j.getMinX(), y0 = j.getMinY(), z0 = j.getMinZ();
        double x1 = j.getMaxX() + 1, y1 = j.getMaxY() + 1, z1 = j.getMaxZ() + 1;
        for (double x : new double[]{x0, x1}) {
            for (double y : new double[]{y0, y1}) {
                edge(p, x, y, z0, x, y, z1);
            }
        }
        for (double x : new double[]{x0, x1}) {
            for (double z : new double[]{z0, z1}) {
                edge(p, x, y0, z, x, y1, z);
            }
        }
        for (double y : new double[]{y0, y1}) {
            for (double z : new double[]{z0, z1}) {
                edge(p, x0, y, z, x1, y, z);
            }
        }
    }

    private static void edge(Player p, double ax, double ay, double az, double bx, double by, double bz) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = (int) Math.max(1, Math.min(60, Math.ceil(len / 0.5)));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            p.spawnParticle(Particle.FLAME, ax + dx * t, ay + dy * t, az + dz * t, 1, 0, 0, 0, 0);
        }
    }

    private Jumper find(CommandSender sender, String[] args, String sub) {
        if (args.length < 2) {
            sender.sendMessage(color("&cUse: &f/jumper " + sub + " <nome>"));
            return null;
        }
        Jumper j = mgr.get(args[1]);
        if (j == null) sender.sendMessage(mgr.msg("jumper-not-found", "name", args[1]));
        return j;
    }

    private Player player(CommandSender sender) {
        if (sender instanceof Player) return (Player) sender;
        plugin.getMsg().send(sender, "only-players");
        return null;
    }

    private void help(CommandSender s, String label) {
        s.sendMessage(color("&8&m   &r &6Jumpers &8&m   "));
        s.sendMessage(color("&e/" + label + " wand &7- pega a varinha do WorldEdit"));
        s.sendMessage(color("&e/" + label + " create <nome> &7- cria usando sua seleção do WorldEdit"));
        s.sendMessage(color("&e/" + label + " redefine <nome> &7- troca a área pela nova seleção"));
        s.sendMessage(color("&e/" + label + " delete <nome> &7- remove"));
        s.sendMessage(color("&e/" + label + " list &7| &einfo <nome> &7| &etp <nome> &7| &eshow <nome>"));
        s.sendMessage(color("&e/" + label + " velocity <nome> <frente> <cima> &7- distância (blocos) pra frente e altura máx. (blocos)"));
        s.sendMessage(color("&e/" + label + " set <nome> <frente|cima|impulso|mode|yaw|cooldown|sound|particles|enabled> <valor>"));
        s.sendMessage(color("&e/" + label + " toggle <nome> &7- liga/desliga &7| &ereload"));
    }

    private static void line(CommandSender s, String key, String value) {
        s.sendMessage(ChatColor.GRAY + key + ": " + ChatColor.WHITE + value);
    }

    private static String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    private static String fmt(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.format(Locale.ROOT, "%.2f", d);
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static boolean bool(String v) {
        switch (v.toLowerCase(Locale.ROOT)) {
            case "true": case "on": case "sim": case "s": case "1": return true;
            case "false": case "off": case "nao": case "não": case "n": case "0": return false;
            default: throw new IllegalArgumentException("bool");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!sender.hasPermission(JumperManager.PERM_ADMIN)) return new ArrayList<>();
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(SUBS);
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (Arrays.asList("redefine", "delete", "info", "set", "velocity", "toggle", "tp", "show").contains(sub)) {
                for (Jumper j : mgr.all()) out.add(j.getName());
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("set")) {
            out.addAll(KEYS);
        } else if (args.length == 4 && args[0].equalsIgnoreCase("set")) {
            switch (args[2].toLowerCase(Locale.ROOT)) {
                case "mode": out.addAll(Arrays.asList("look", "fixed", "up")); break;
                case "yaw": out.add("aqui"); break;
                case "sound": case "particles": case "enabled": out.addAll(Arrays.asList("true", "false")); break;
                default: break;
            }
        }
        return out.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(last)).collect(Collectors.toList());
    }
}
