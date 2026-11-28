package com.frix.bweclipse.npc;

import com.frix.bweclipse.BWeclipsePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Persistent configurable NPCs for lobby selectors and in-match shopkeepers. */
public final class NPCManager implements Listener, TabExecutor {
    private enum ActionType { MODE, SHOP, UPGRADE, COMMAND }
    private record NpcData(String id, Location location, String entityType, ActionType action,
                           String value, String displayName) {}

    private final BWeclipsePlugin plugin;
    private final File file;
    private final Map<String, NpcData> npcs = new LinkedHashMap<>();
    private final NamespacedKey idKey, actionKey, valueKey;

    public NPCManager(BWeclipsePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "npcs.yml");
        this.idKey = new NamespacedKey(plugin, "bweclipse_npc_id");
        this.actionKey = new NamespacedKey(plugin, "bweclipse_npc_action");
        this.valueKey = new NamespacedKey(plugin, "bweclipse_npc_value");
    }

    public void enable() {
        load();
        Bukkit.getPluginManager().registerEvents(this, plugin);
        PluginCommand command = plugin.getCommand("bwnpc");
        if (command != null) { command.setExecutor(this); command.setTabCompleter(this); }
        Bukkit.getScheduler().runTask(plugin, this::respawnAll);
    }

    public void shutdown() { save(); }

    private void load() {
        npcs.clear();
        if (!file.exists()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String id : yaml.getKeys(false)) {
            ConfigurationSection section = yaml.getConfigurationSection(id);
            if (section == null) continue;
            Location location = parse(section.getString("location"));
            if (location == null) continue;
            String type = section.getString("entity", "VILLAGER").toUpperCase(Locale.ROOT);
            ActionType action;
            try { action = ActionType.valueOf(section.getString("action", "MODE").toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ex) { action = ActionType.MODE; }
            String value = section.getString("value", section.getString("mode", "solo"));
            npcs.put(id.toLowerCase(Locale.ROOT), new NpcData(id.toLowerCase(Locale.ROOT), location, type,
                    action, value, section.getString("name", defaultName(action, value))));
        }
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (NpcData npc : npcs.values()) {
            String path = npc.id();
            yaml.set(path + ".location", serialize(npc.location()));
            yaml.set(path + ".entity", npc.entityType());
            yaml.set(path + ".action", npc.action().name());
            yaml.set(path + ".value", npc.value());
            yaml.set(path + ".name", npc.displayName());
        }
        try { yaml.save(file); }
        catch (IOException ex) { plugin.getLogger().severe("Não foi possível salvar npcs.yml: " + ex.getMessage()); }
    }

    private String serialize(Location location) {
        return location.getWorld().getName() + "," + location.getX() + "," + location.getY() + "," +
                location.getZ() + "," + location.getYaw() + "," + location.getPitch();
    }

    private Location parse(String raw) {
        if (raw == null) return null;
        try {
            String[] parts = raw.split(",");
            org.bukkit.World world = Bukkit.getWorld(parts[0]);
            if (world == null) return null;
            return new Location(world, Double.parseDouble(parts[1]), Double.parseDouble(parts[2]),
                    Double.parseDouble(parts[3]), Float.parseFloat(parts[4]), Float.parseFloat(parts[5]));
        } catch (Exception ex) { return null; }
    }

    private void respawnAll() {
        for (org.bukkit.World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity.getPersistentDataContainer().has(idKey, PersistentDataType.STRING)) entity.remove();
            }
        }
        for (NpcData npc : npcs.values()) spawn(npc);
    }

    private void spawn(NpcData npc) {
        Location location = npc.location();
        if (location == null || location.getWorld() == null) return;
        Entity entity;
        if (npc.entityType().equalsIgnoreCase("PLAYER")) {
            // Bukkit cannot spawn a real Player without a client connection. Use a player-shaped mannequin.
            ArmorStand stand = (ArmorStand) location.getWorld().spawnEntity(location, EntityType.ARMOR_STAND);
            stand.setArms(true);
            stand.setBasePlate(false);
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setPersistent(true);
            stand.getEquipment().setHelmet(new ItemStack(Material.PLAYER_HEAD));
            stand.getEquipment().setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
            stand.getEquipment().setLeggings(new ItemStack(Material.LEATHER_LEGGINGS));
            stand.getEquipment().setBoots(new ItemStack(Material.LEATHER_BOOTS));
            entity = stand;
        } else {
            EntityType type;
            try { type = EntityType.valueOf(npc.entityType().toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ex) { plugin.getLogger().warning("Tipo de NPC inválido: " + npc.entityType()); return; }
            try { entity = location.getWorld().spawnEntity(location, type); }
            catch (Exception ex) { plugin.getLogger().warning("Não foi possível criar NPC " + npc.id() + " do tipo " + type); return; }
            if (!(entity instanceof LivingEntity living)) { entity.remove(); plugin.getLogger().warning("NPC precisa ser uma entidade viva: " + type); return; }
            living.setInvulnerable(true);
            living.setSilent(true);
            living.setCollidable(false);
            living.setCanPickupItems(false);
            if (living instanceof Mob mob) { mob.setAI(false); mob.setAware(false); mob.setRemoveWhenFarAway(false); }
        }
        entity.setCustomName(BWeclipsePlugin.color(npc.displayName()));
        entity.setCustomNameVisible(true);
        entity.setPersistent(true);
        entity.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, npc.id());
        entity.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, npc.action().name());
        entity.getPersistentDataContainer().set(valueKey, PersistentDataType.STRING, npc.value());
    }

    @EventHandler(ignoreCancelled = true)
    public void onNpcClick(PlayerInteractEntityEvent event) {
        Entity entity = event.getRightClicked();
        String id = entity.getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
        if (id == null) return;
        event.setCancelled(true);
        String rawAction = entity.getPersistentDataContainer().get(actionKey, PersistentDataType.STRING);
        String value = entity.getPersistentDataContainer().get(valueKey, PersistentDataType.STRING);
        if (rawAction == null || value == null) return;
        ActionType action;
        try { action = ActionType.valueOf(rawAction); } catch (IllegalArgumentException ex) { return; }
        Player player = event.getPlayer();
        switch (action) {
            case MODE -> plugin.getBedWars().openNpcModeMenu(player, value);
            case SHOP -> plugin.getBedWars().openNpcShop(player);
            case UPGRADE -> plugin.getBedWars().buyNpcUpgrade(player, value);
            case COMMAND -> {
                String command = value.replace("{player}", player.getName());
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            }
        }
    }

    private static String defaultName(ActionType action, String value) {
        return switch (action) {
            case MODE -> "&a" + value.toUpperCase(Locale.ROOT) + "\n&eCLICK TO PLAY";
            case SHOP -> "&eITEM SHOP\n&7Right-click";
            case UPGRADE -> "&bTEAM UPGRADES\n&7Right-click";
            case COMMAND -> "&e" + value;
        };
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("bweclipse.npc.admin")) { sender.sendMessage(BWeclipsePlugin.color("&cVocê não tem permissão.")); return true; }
        if (args.length == 0) { help(sender); return true; }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("create") && sender instanceof Player player && args.length >= 3) {
            String id = args[1].toLowerCase(Locale.ROOT);
            if (!id.matches("[a-z0-9_-]{1,32}")) { sender.sendMessage(BWeclipsePlugin.color("&cID inválido.")); return true; }
            if (npcs.containsKey(id)) { sender.sendMessage(BWeclipsePlugin.color("&cJá existe um NPC com esse ID.")); return true; }

            // Backward-compatible syntax: /bwnpc create <id> <mode>
            String third = args[2].toLowerCase(Locale.ROOT);
            ActionType action;
            String entityType;
            String value;
            int nameStart;
            if (isMode(third) && args.length == 3) {
                entityType = "VILLAGER"; action = ActionType.MODE; value = third; nameStart = 3;
            } else {
                if (args.length < 4) { help(sender); return true; }
                entityType = third.toUpperCase(Locale.ROOT);
                try { action = ActionType.valueOf(args[3].toUpperCase(Locale.ROOT)); }
                catch (IllegalArgumentException ex) { sender.sendMessage(BWeclipsePlugin.color("&cAção inválida: mode, shop, upgrade ou command.")); return true; }
                value = args.length >= 5 ? args[4] : (action == ActionType.SHOP ? "shop" : action == ActionType.UPGRADE ? "sharpness" : "solo");
                nameStart = 5;
                if (!entityType.equals("PLAYER")) {
                    try { EntityType.valueOf(entityType); }
                    catch (IllegalArgumentException ex) { sender.sendMessage(BWeclipsePlugin.color("&cTipo de entidade inválido. Ex.: VILLAGER, ZOMBIE, SKELETON, WITCH, PLAYER.")); return true; }
                }
                if (action == ActionType.MODE && !isMode(value)) { sender.sendMessage(BWeclipsePlugin.color("&cModo inválido.")); return true; }
                if (action == ActionType.UPGRADE && !Set.of("sharpness", "protection", "haste", "heal-pool", "trap").contains(value.toLowerCase(Locale.ROOT))) { sender.sendMessage(BWeclipsePlugin.color("&cMelhoria inválida.")); return true; }
            }
            String display = args.length > nameStart ? String.join(" ", Arrays.copyOfRange(args, nameStart, args.length)).replace('_', ' ') : defaultName(action, value);
            NpcData npc = new NpcData(id, player.getLocation().clone(), entityType, action, value, display);
            npcs.put(id, npc); save(); spawn(npc);
            sender.sendMessage(BWeclipsePlugin.color("&aNPC &f" + id + " &acriado: &f" + entityType + " &7/ &f" + action.name().toLowerCase(Locale.ROOT) + "&a."));
            if (entityType.equals("PLAYER")) sender.sendMessage(BWeclipsePlugin.color("&eNota: PLAYER cria um manequim com aparência humanoide; um jogador falso com skin exige integração com Citizens/PacketEvents."));
            return true;
        }
        if (sub.equals("remove") && args.length >= 2) {
            String id = args[1].toLowerCase(Locale.ROOT);
            if (npcs.remove(id) == null) { sender.sendMessage(BWeclipsePlugin.color("&cNPC não encontrado.")); return true; }
            removeEntity(id); save(); sender.sendMessage(BWeclipsePlugin.color("&aNPC removido.")); return true;
        }
        if (sub.equals("list")) {
            if (npcs.isEmpty()) sender.sendMessage(BWeclipsePlugin.color("&7Nenhum NPC configurado."));
            else for (NpcData npc : npcs.values()) sender.sendMessage(BWeclipsePlugin.color("&e" + npc.id() + " &7| " + npc.entityType() + " | " + npc.action() + " | " + npc.value()));
            return true;
        }
        if (sub.equals("reload")) { load(); respawnAll(); sender.sendMessage(BWeclipsePlugin.color("&aNPCs recarregados.")); return true; }
        help(sender); return true;
    }

    private void removeEntity(String id) {
        for (org.bukkit.World world : Bukkit.getWorlds()) for (Entity entity : world.getEntities()) {
            if (id.equals(entity.getPersistentDataContainer().get(idKey, PersistentDataType.STRING))) entity.remove();
        }
    }
    private boolean isMode(String value) { return Set.of("solo", "duplas", "3v3v3v3", "4v4v4v4", "4v4", "8v8").contains(value.toLowerCase(Locale.ROOT)); }
    private void help(CommandSender sender) {
        sender.sendMessage(BWeclipsePlugin.color("&b/bwnpc create <id> <tipo> <ação> [valor] [nome]"));
        sender.sendMessage(BWeclipsePlugin.color("&7Tipos: VILLAGER, ZOMBIE, SKELETON, WITCH, PLAYER ou qualquer entidade viva."));
        sender.sendMessage(BWeclipsePlugin.color("&7Ações: mode <modo>, shop, upgrade <melhoria>, command <comando>"));
        sender.sendMessage(BWeclipsePlugin.color("&b/bwnpc remove <id> &7| &b/bwnpc list &7| &b/bwnpc reload"));
        sender.sendMessage(BWeclipsePlugin.color("&7Compatível: /bwnpc create <id> <modo> (aldeão seletor antigo)."));
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("bweclipse.npc.admin")) return Collections.emptyList();
        List<String> options = new ArrayList<>();
        if (args.length == 1) options.addAll(List.of("create", "remove", "list", "reload"));
        else if (args.length == 2 && args[0].equalsIgnoreCase("remove")) options.addAll(npcs.keySet());
        else if (args.length == 3 && args[0].equalsIgnoreCase("create")) {
            options.addAll(List.of("PLAYER", "VILLAGER", "WANDERING_TRADER", "ZOMBIE", "HUSK", "DROWNED", "SKELETON", "STRAY", "BOGGED", "WITHER_SKELETON", "CREEPER", "SPIDER", "CAVE_SPIDER", "ENDERMAN", "WITCH", "PIGLIN", "PIGLIN_BRUTE", "BLAZE", "GHAST", "MAGMA_CUBE", "SLIME", "PHANTOM", "VEX", "VINDICATOR", "PILLAGER", "RAVAGER", "EVOKER", "IRON_GOLEM", "SNOW_GOLEM", "ALLAY", "BEE", "WOLF", "CAT", "FOX", "PANDA", "POLAR_BEAR", "CAMEL", "HORSE", "DONKEY", "MULE", "LLAMA", "TRADER_LLAMA", "SHEEP", "COW", "MOOSHROOM", "PIG", "CHICKEN", "RABBIT", "GOAT", "TURTLE", "AXOLOTL", "DOLPHIN", "SQUID", "GLOW_SQUID", "COD", "SALMON", "PUFFERFISH", "TROPICAL_FISH", "FROG", "TADPOLE", "BAT", "PARROT", "OCELOT", "STRIDER", "HOGLIN", "ZOGLIN", "WARDEN", "ENDER_DRAGON", "WITHER"));
        } else if (args.length == 4 && args[0].equalsIgnoreCase("create")) options.addAll(List.of("mode", "shop", "upgrade", "command"));
        else if (args.length == 5 && args[0].equalsIgnoreCase("create")) {
            switch (args[3].toLowerCase(Locale.ROOT)) {
                case "mode" -> options.addAll(List.of("solo", "duplas", "3v3v3v3", "4v4v4v4", "4v4", "8v8"));
                case "upgrade" -> options.addAll(List.of("sharpness", "protection", "haste", "heal-pool", "trap"));
                case "shop" -> options.add("shop");
                default -> { }
            }
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
