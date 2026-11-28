package com.frix.bweclipse.jumper;

import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.bukkit.WorldEditPlugin;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.world.World;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Única classe que toca na API do WorldEdit. Só é carregada quando o WorldEdit (ou FAWE)
 * está instalado, então o BWeclipse continua funcionando sem ele.
 */
final class WorldEditHook {

    static final class Selection {
        final String world;
        final int minX, minY, minZ, maxX, maxY, maxZ;

        Selection(String world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
            this.world = world;
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxY = maxY;
            this.maxZ = maxZ;
        }
    }

    private WorldEditHook() {
    }

    static WorldEditPlugin plugin() {
        Plugin p = Bukkit.getPluginManager().getPlugin("WorldEdit");
        if (p == null) p = Bukkit.getPluginManager().getPlugin("FastAsyncWorldEdit");
        return p instanceof WorldEditPlugin ? (WorldEditPlugin) p : null;
    }

    /** @return a seleção atual do jogador (usa a caixa que envolve a região) ou null se não houver. */
    static Selection getSelection(Player player) {
        WorldEditPlugin we = plugin();
        if (we == null) return null;
        try {
            LocalSession session = we.getSession(player);
            World weWorld = session.getSelectionWorld();
            if (weWorld == null) return null;
            Region region = session.getSelection(weWorld);
            BlockVector3 min = region.getMinimumPoint();
            BlockVector3 max = region.getMaximumPoint();
            org.bukkit.World bw = BukkitAdapter.adapt(weWorld);
            return new Selection(bw.getName(),
                    min.getBlockX(), min.getBlockY(), min.getBlockZ(),
                    max.getBlockX(), max.getBlockY(), max.getBlockZ());
        } catch (IncompleteRegionException e) {
            return null;
        }
    }
}
