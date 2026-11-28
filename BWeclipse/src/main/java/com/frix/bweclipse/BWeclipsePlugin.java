package com.frix.bweclipse;

import com.frix.bweclipse.bedwars.BedWarsManager;
import com.frix.bweclipse.jumper.JumperManager;
import com.frix.bweclipse.npc.NPCManager;
import com.frix.bweclipse.staff.StaffManager;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public final class BWeclipsePlugin extends JavaPlugin {
    private BedWarsManager bedWars;
    private JumperManager jumpers;
    private NPCManager npcs;
    private StaffManager staff;
    private final Msg msg = new Msg();

    @Override public void onEnable() {
        saveDefaultConfig();
        bedWars = new BedWarsManager(this);
        bedWars.enable();
        jumpers = new JumperManager(this);
        jumpers.enable();
        npcs = new NPCManager(this);
        npcs.enable();
        staff = new StaffManager(this, bedWars);
        staff.enable();
        getLogger().info("BWeclipse carregado: Bed Wars + Jumpers + Staff.");
    }
    @Override public void onDisable() {
        if (staff != null) staff.shutdown();
        if (npcs != null) npcs.shutdown();
        if (bedWars != null) bedWars.shutdown();
    }
    public Msg getMsg() { return msg; }
    public BedWarsManager getBedWars() { return bedWars; }
    public final class Msg {
        public void send(CommandSender sender, String key) {
            String raw = getConfig().getString("messages." + key, key.equals("no-permission") ? "&cVocê não tem permissão." : "&cApenas jogadores podem usar este comando.");
            sender.sendMessage(color(raw));
        }
    }
    public static String color(String s) { return ChatColor.translateAlternateColorCodes('&', s); }
}
