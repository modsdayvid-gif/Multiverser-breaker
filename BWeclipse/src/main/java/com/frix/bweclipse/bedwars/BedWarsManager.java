package com.frix.bweclipse.bedwars;

import com.frix.bweclipse.BWeclipsePlugin;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Entity;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

/** Core Bed Wars: arenas, teams, beds, respawns, generators, shop, countdown and victory. */
public final class BedWarsManager implements Listener, TabExecutor {
    private final BWeclipsePlugin plugin;
    private final File file;
    private final Map<String,Arena> arenas = new LinkedHashMap<>(); // mapas-modelo configurados
    private final Map<String,Arena> instances = new LinkedHashMap<>(); // partidas isoladas, cada uma em seu próprio mundo
    private long instanceSequence = 0;
    private final Map<UUID,Arena> playerArena = new HashMap<>();
    private final Map<UUID,Team> playerTeam = new HashMap<>();
    private final Map<UUID,Location> deathLocations = new HashMap<>();
    private final Map<UUID,Location> eliminated = new HashMap<>();
    private final Map<UUID,BukkitTask> respawns = new HashMap<>();
    private final Map<UUID,Long> protection = new HashMap<>();
    private final Map<UUID,Long> itemCooldowns = new HashMap<>();
    private BukkitTask generatorTask;

    enum State { WAITING, STARTING, RUNNING, ENDING }
    enum Mode {
        SOLO(8,1,"Solo"), DOUBLES(8,2,"Duplas"), THREE_V_THREE_V_THREE_V_THREE(4,3,"3v3v3v3"), FOUR_V_FOUR_V_FOUR_V_FOUR(4,4,"4v4v4v4"), FOUR_V_FOUR(2,4,"4v4"), EIGHT_V_EIGHT(2,8,"8v8");
        final int teamCount, teamSize; final String label;
        Mode(int teamCount,int teamSize,String label){this.teamCount=teamCount;this.teamSize=teamSize;this.label=label;}
        static Mode parse(String value){String v=value.toLowerCase(Locale.ROOT).replace("-","").replace("_","");return switch(v){case "solo"->SOLO;case "duplas","duo","doubles"->DOUBLES;case "3v3v3v3"->THREE_V_THREE_V_THREE_V_THREE;case "4v4v4v4"->FOUR_V_FOUR_V_FOUR_V_FOUR;case "4v4"->FOUR_V_FOUR;case "8v8"->EIGHT_V_EIGHT;default->null;};}
    }
    enum Team {
        RED(ChatColor.RED, DyeColor.RED), BLUE(ChatColor.BLUE,DyeColor.BLUE), GREEN(ChatColor.GREEN,DyeColor.GREEN), YELLOW(ChatColor.YELLOW,DyeColor.YELLOW), AQUA(ChatColor.AQUA,DyeColor.LIGHT_BLUE), WHITE(ChatColor.WHITE,DyeColor.WHITE), PINK(ChatColor.LIGHT_PURPLE,DyeColor.PINK), GRAY(ChatColor.GRAY,DyeColor.GRAY);
        final ChatColor color; final DyeColor dye;
        Team(ChatColor c,DyeColor d){color=c;dye=d;}
        String title(){return color+name();}
    }
    static final class Generator { Location loc; String type; int elapsed; Generator(Location l,String t){loc=l;type=t;} }
    static final class Arena {
        String name, world, templateName; State state=State.WAITING; int countdown; boolean runtime; Mode mode=Mode.DOUBLES;
        Location lobby; final EnumMap<Team,Location> spawns=new EnumMap<>(Team.class), beds=new EnumMap<>(Team.class);
        final List<Generator> generators=new ArrayList<>(); final EnumMap<Team,Boolean> bedAlive=new EnumMap<>(Team.class);
        final EnumMap<Team,Set<UUID>> members=new EnumMap<>(Team.class); final EnumMap<Team,Set<String>> upgrades=new EnumMap<>(Team.class); final Set<UUID> alive=new HashSet<>(); final Set<UUID> participants=new LinkedHashSet<>();
        Arena(String n,String w){name=n;world=w;templateName=n; for(Team t:Team.values()){members.put(t,new LinkedHashSet<>());upgrades.put(t,new HashSet<>());bedAlive.put(t,true);}}
        int count(){return alive.size();}
    }

    public BedWarsManager(BWeclipsePlugin p){plugin=p;file=new File(p.getDataFolder(),"arenas.yml");}
    public void enable(){load(); Bukkit.getPluginManager().registerEvents(this,plugin); PluginCommand c=plugin.getCommand("bw"); if(c!=null){c.setExecutor(this);c.setTabCompleter(this);} generatorTask=Bukkit.getScheduler().runTaskTimer(plugin,this::tickGenerators,20L,20L);}
    public void shutdown(){
        for(BukkitTask t:respawns.values())t.cancel();
        if(generatorTask!=null)generatorTask.cancel();
        // onDisable cancels scheduled tasks, so runtime worlds must be removed synchronously here.
        for(Arena a:new ArrayList<>(instances.values())){
            String runtimeWorld=a.runtime?a.world:null;
            stop(a,false);
            if(runtimeWorld!=null)unloadAndDeleteRuntimeWorld(runtimeWorld);
        }
        save();
    }

    private void load(){arenas.clear(); if(!file.exists())return; YamlConfiguration y=YamlConfiguration.loadConfiguration(file); ConfigurationSection root=y.getConfigurationSection("arenas"); if(root==null)return;
        for(String n:root.getKeys(false)){ConfigurationSection s=root.getConfigurationSection(n); if(s==null)continue; Arena a=new Arena(n,s.getString("world","world")); a.lobby=loc(s.getString("lobby"));
            for(Team t:Team.values()){a.spawns.put(t,loc(s.getString("spawns."+t.name())));a.beds.put(t,loc(s.getString("beds."+t.name())));}
            for(String k:s.getStringList("generators")){String[] z=k.split("\\|",2);if(z.length==2){Location l=loc(z[0]);if(l!=null)a.generators.add(new Generator(l,z[1]));}}
            arenas.put(n.toLowerCase(Locale.ROOT),a);
        }
    }
    private void save(){YamlConfiguration y=new YamlConfiguration(); for(Arena a:arenas.values()){String b="arenas."+a.name+".";y.set(b+"world",a.world);y.set(b+"lobby",str(a.lobby)); for(Team t:Team.values()){y.set(b+"spawns."+t.name(),str(a.spawns.get(t)));y.set(b+"beds."+t.name(),str(a.beds.get(t)));} List<String> gs=new ArrayList<>();for(Generator g:a.generators)gs.add(str(g.loc)+"|"+g.type);y.set(b+"generators",gs);}
        try{y.save(file);}catch(IOException e){plugin.getLogger().severe("Falha ao salvar arenas: "+e.getMessage());}}
    private String str(Location l){return l==null?null:l.getWorld().getName()+","+l.getX()+","+l.getY()+","+l.getZ()+","+l.getYaw()+","+l.getPitch();}
    private Location loc(String s){if(s==null)return null;try{String[] p=s.split(",");World w=Bukkit.getWorld(p[0]);if(w==null)w=Bukkit.createWorld(new WorldCreator(p[0]));if(w==null)return null;return new Location(w,Double.parseDouble(p[1]),Double.parseDouble(p[2]),Double.parseDouble(p[3]),Float.parseFloat(p[4]),Float.parseFloat(p[5]));}catch(Exception e){return null;}}
    private Arena get(String n){return n==null?null:arenas.get(n.toLowerCase(Locale.ROOT));}

    // Menus acionados pelos NPCs do lobby: seleção por modo e por mapa.
    private static final String NPC_MODE_PREFIX = "§8Bed Wars ";
    private static final String NPC_MAP_PREFIX = "§8Mapas: ";
    public void openNpcModeMenu(Player player, String modeName) {
        Mode mode = Mode.parse(modeName);
        if (mode == null) { player.sendMessage(BWeclipsePlugin.color("&cModo de Bed Wars inválido.")); return; }
        Inventory inv = Bukkit.createInventory(null, 27, NPC_MODE_PREFIX + mode.label);
        ItemStack quick = new ItemStack(Material.RED_BED);
        ItemMeta qm = quick.getItemMeta(); qm.setDisplayName(BWeclipsePlugin.color("&aJogar " + mode.label));
        qm.setLore(List.of(BWeclipsePlugin.color("&7Entrar automaticamente em uma partida"), "§0BWNPC:QUICK:" + mode.name())); quick.setItemMeta(qm); inv.setItem(11, quick);
        // A seleção manual de mapa é um benefício VIP; a entrada rápida continua liberada.
        if (hasMapSelectorPermission(player)) {
            ItemStack maps = new ItemStack(Material.OAK_SIGN);
            ItemMeta mm = maps.getItemMeta(); mm.setDisplayName(BWeclipsePlugin.color("&eSelecionar mapa &6[VIP]"));
            mm.setLore(List.of(BWeclipsePlugin.color("&7Escolha em qual mapa jogar"), BWeclipsePlugin.color("&6Disponível para VIP"), "§0BWNPC:MAPS:" + mode.name()));
            maps.setItemMeta(mm); inv.setItem(15, maps);
        } else {
            ItemStack locked = new ItemStack(Material.GRAY_DYE);
            ItemMeta lm = locked.getItemMeta(); lm.setDisplayName(BWeclipsePlugin.color("&cSeletor de mapas &6[VIP]"));
            lm.setLore(List.of(BWeclipsePlugin.color("&7Escolher um mapa manualmente é exclusivo VIP."), BWeclipsePlugin.color("&eUse a cama para entrar automaticamente.")));
            locked.setItemMeta(lm); inv.setItem(15, locked);
        }
        ItemStack leave = new ItemStack(Material.BARRIER); ItemMeta lm=leave.getItemMeta(); lm.setDisplayName(BWeclipsePlugin.color("&cFechar")); leave.setItemMeta(lm); inv.setItem(22,leave);
        player.openInventory(inv);
    }
    private String mapSelectorPermission() {
        return plugin.getConfig().getString("bedwars.map-selector-permission", "bweclipse.vip");
    }
    private boolean hasMapSelectorPermission(Player player) {
        String permission = mapSelectorPermission();
        return permission == null || permission.isBlank() || player.hasPermission(permission);
    }
    private void openNpcMapMenu(Player player, Mode mode) {
        if (!hasMapSelectorPermission(player)) {
            player.closeInventory();
            player.sendMessage(BWeclipsePlugin.color("&cO seletor de mapas é exclusivo para VIP. &7Use a opção Jogar para entrar automaticamente."));
            return;
        }
        Inventory inv=Bukkit.createInventory(null, Math.max(27, ((arenas.size()+8)/9)*9), NPC_MAP_PREFIX+mode.label);
        int slot=0; for(Arena arena:arenas.values()) { ItemStack item=new ItemStack(Material.MAP); ItemMeta meta=item.getItemMeta(); meta.setDisplayName(BWeclipsePlugin.color("&a"+arena.name)); meta.setLore(List.of(BWeclipsePlugin.color("&7Clique para entrar neste mapa"), "§0BWNPC:JOIN:"+mode.name()+":"+arena.name)); item.setItemMeta(meta); inv.setItem(slot++,item); }
        if(arenas.isEmpty()){ItemStack none=new ItemStack(Material.BARRIER);ItemMeta m=none.getItemMeta();m.setDisplayName(BWeclipsePlugin.color("&cNenhum mapa configurado"));none.setItemMeta(m);inv.setItem(13,none);}
        player.openInventory(inv);
    }
    @EventHandler public void onNpcMenuClick(InventoryClickEvent e) {
        if(!(e.getWhoClicked() instanceof Player player)) return;
        String title=e.getView().getTitle(); if(!title.startsWith(NPC_MODE_PREFIX)&&!title.startsWith(NPC_MAP_PREFIX)) return;
        e.setCancelled(true); if(e.getClickedInventory()!=e.getView().getTopInventory()) return;
        ItemStack item=e.getCurrentItem(); if(item==null||!item.hasItemMeta()||item.getItemMeta().getLore()==null)return;
        String marker=item.getItemMeta().getLore().stream().filter(x->x.startsWith("§0BWNPC:")).findFirst().orElse(null); if(marker==null)return;
        String[] data=marker.split(":",-1); if(data.length<3)return;
        try { Mode mode=Mode.valueOf(data[2]); if(data[1].equals("MAPS")){if(!hasMapSelectorPermission(player)){player.closeInventory();player.sendMessage(BWeclipsePlugin.color("&cO seletor de mapas é exclusivo para VIP."));return;}openNpcMapMenu(player,mode);return;} if(data[1].equals("QUICK")){Arena first=arenas.values().stream().findFirst().orElse(null);if(first==null){player.closeInventory();player.sendMessage(BWeclipsePlugin.color("&cNenhum mapa está configurado."));return;}player.closeInventory();join(player,first.name,mode);return;} if(data[1].equals("JOIN")&&data.length>=4){player.closeInventory();join(player,data[3],mode);} } catch(Exception ignored) { player.sendMessage(BWeclipsePlugin.color("&cNão foi possível abrir essa opção.")); }
    }
    private String prefix(){return BWeclipsePlugin.color(plugin.getConfig().getString("prefix","&8[&bBWeclipse&8] "));}
    private void msg(CommandSender s,String m){s.sendMessage(prefix()+BWeclipsePlugin.color(m));}
    private void broadcast(Arena a,String m){for(UUID id:a.alive){Player p=Bukkit.getPlayer(id);if(p!=null)p.sendMessage(prefix()+BWeclipsePlugin.color(m));}for(Team t:Team.values())for(UUID id:a.members.get(t)){Player p=Bukkit.getPlayer(id);if(p!=null&&!a.alive.contains(id))p.sendMessage(prefix()+BWeclipsePlugin.color(m));}}

    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(args.length==0){help(sender);return true;} String sub=args[0].toLowerCase(Locale.ROOT);
        if(sub.equals("join")||sub.equals("entrar")){if(!(sender instanceof Player p)){msg(sender,"Apenas jogadores.");return true;} if(args.length<2){msg(sender,"Use /bw join <arena> [solo|duplas|3v3v3v3|4v4v4v4|4v4|8v8]");return true;}Mode mode=args.length>=3?Mode.parse(args[2]):Mode.DOUBLES;if(mode==null){msg(sender,"&cModo inválido. Use solo, duplas, 3v3v3v3, 4v4v4v4, 4v4 ou 8v8.");return true;}join(p,args[1],mode);return true;}
        if(sub.equals("leave")||sub.equals("sair")){if(sender instanceof Player p)leave(p,true);return true;}
        if(sub.equals("list")||sub.equals("arenas")){msg(sender,"Arenas: "+(arenas.isEmpty()?"nenhuma":String.join(", ",arenas.keySet())));return true;}
        if(sub.equals("shop")&&sender instanceof Player p){if(!inRunningMatch(p)){msg(p,"&cA loja só pode ser usada durante uma partida.");return true;}openShop(p);return true;}
        if(sub.equals("upgrade")&&sender instanceof Player p){if(args.length<2){msg(p,"&eUpgrades: sharpness, protection, haste, heal-pool, trap");return true;}buyTeamUpgrade(p,args[1]);return true;}
        if(!sender.hasPermission("bweclipse.admin")){msg(sender,"&cVocê não tem permissão.");return true;}
        if(sub.equals("create")&&args.length>=2){String n=args[1];if(get(n)!=null){msg(sender,"&cArena já existe.");return true;}String w=sender instanceof Player p?p.getWorld().getName():"world";arenas.put(n.toLowerCase(Locale.ROOT),new Arena(n,w));save();msg(sender,"&aArena criada: "+n);return true;}
        if(sub.equals("delete")&&args.length>=2){Arena a=get(args[1]);if(a==null){msg(sender,"&cArena não encontrada.");return true;}for(Arena match:new ArrayList<>(instances.values()))if(match.templateName.equalsIgnoreCase(a.name))stop(match,false);arenas.remove(a.name.toLowerCase(Locale.ROOT));save();msg(sender,"&aMapa removido.");return true;}
        if(sub.equals("setlobby")&&args.length>=2&&sender instanceof Player p){Arena a=need(sender,args[1]);if(a!=null){a.lobby=p.getLocation();save();msg(sender,"&aLobby da arena definido.");}return true;}
        if((sub.equals("setspawn")||sub.equals("setbed"))&&args.length>=3&&sender instanceof Player p){Arena a=need(sender,args[1]);if(a==null)return true;Team t=team(args[2]);if(t==null){msg(sender,"&cTime inválido. RED BLUE GREEN YELLOW AQUA WHITE PINK GRAY");return true;}if(sub.equals("setspawn"))a.spawns.put(t,p.getLocation());else{Block b=p.getTargetBlockExact(6);if(b==null){msg(sender,"&cOlhe para a cama ou fique perto dela.");return true;}a.beds.put(t,b.getLocation());}save();msg(sender,"&a"+(sub.equals("setspawn")?"Spawn":"Cama")+" de "+t.title()+" definido.");return true;}
        if(sub.equals("setgenerator")&&args.length>=3&&sender instanceof Player p){Arena a=need(sender,args[1]);if(a==null)return true;String type=args[2].toLowerCase(Locale.ROOT);if(!List.of("iron","gold","diamond","emerald").contains(type)){msg(sender,"&cTipo: iron, gold, diamond ou emerald.");return true;}a.generators.add(new Generator(p.getLocation(),type));save();msg(sender,"&aGerador "+type+" adicionado.");return true;}
        if(sub.equals("start")&&args.length>=2){Arena template=need(sender,args[1]);if(template!=null){Arena match=null;for(Arena candidate:instances.values())if(candidate.templateName.equalsIgnoreCase(template.name)&&(candidate.state==State.WAITING||candidate.state==State.STARTING)&&candidate.alive.size()>=2){match=candidate;break;}if(match==null)msg(sender,"&cNão há uma sala com jogadores aguardando nesse mapa.");else start(match,true);}return true;}
        if(sub.equals("stop")&&args.length>=2){Arena template=need(sender,args[1]);if(template!=null){for(Arena match:new ArrayList<>(instances.values()))if(match.templateName.equalsIgnoreCase(template.name))stop(match,true);msg(sender,"&ePartidas desse mapa encerradas.");}return true;}
        if(sub.equals("reload")){plugin.reloadConfig();load();msg(sender,"&aConfiguração recarregada.");return true;}
        help(sender);return true;
    }
    private Arena need(CommandSender s,String n){Arena a=get(n);if(a==null)msg(s,"&cArena não encontrada.");return a;}
    private Team team(String s){try{return Team.valueOf(s.toUpperCase(Locale.ROOT));}catch(Exception e){return null;}}
    private void help(CommandSender s){msg(s,"&bComandos: /bw create <arena>, delete <arena>, setlobby <arena>, setspawn <arena> <time>, setbed <arena> <time>, setgenerator <arena> <iron|gold|diamond|emerald>, join <arena> [modo], leave, start <arena>, stop <arena>, list, shop, upgrade <melhoria>, reload");}

    /** Returns the arena identifier for players currently registered in a match, or null outside a match. */
    public String getArenaName(Player player){ Arena arena=playerArena.get(player.getUniqueId()); return arena==null?null:arena.name.toLowerCase(Locale.ROOT); }

    /** Online members of the same arena, including eliminated players still registered in it. */
    public List<Player> getArenaPlayers(String arenaName){
        Arena arena=get(arenaName); List<Arena> selected=new ArrayList<>();if(arena!=null){for(Arena match:instances.values())if(match.templateName.equalsIgnoreCase(arena.name))selected.add(match);}else{Arena match=instances.get(arenaName.toLowerCase(Locale.ROOT));if(match!=null)selected.add(match);}
        List<Player> result=new ArrayList<>();
        for(Arena selectedArena:selected)for(Set<UUID> members:selectedArena.members.values())for(UUID id:members){Player player=Bukkit.getPlayer(id);if(player!=null)result.add(player);}
        result.sort(Comparator.comparing(Player::getName,String.CASE_INSENSITIVE_ORDER));
        return result;
    }
    public String getTeamDisplayName(Player player){Team team=playerTeam.get(player.getUniqueId());return team==null?"&7Sem time":team.color+team.name();}
    public ChatColor getTeamColor(Player player){Team team=playerTeam.get(player.getUniqueId());return team==null?ChatColor.GRAY:team.color;}

    private Arena createInstance(Arena template){
        World source=Bukkit.getWorld(template.world);
        if(source==null){source=Bukkit.createWorld(new WorldCreator(template.world));}
        if(source==null){plugin.getLogger().severe("Não foi possível carregar o mundo-modelo "+template.world);return null;}
        String generatedWorldName=null;
        try{
            source.save();
            String safe=template.name.replaceAll("[^A-Za-z0-9_-]","_");
            String worldName="bwe_"+safe+"_"+(++instanceSequence)+"_"+UUID.randomUUID().toString().substring(0,8);
            generatedWorldName=worldName;
            Path sourceDir=source.getWorldFolder().toPath();
            Path targetDir=Bukkit.getWorldContainer().toPath().resolve(worldName);
            copyWorldFolder(sourceDir,targetDir);
            World copied=Bukkit.createWorld(new WorldCreator(worldName).environment(source.getEnvironment()).type(source.getWorldType()));
            if(copied==null)throw new IOException("Bukkit não conseguiu carregar a cópia do mapa");
            Arena match=new Arena(template.name+"-"+instanceSequence,worldName);
            match.templateName=template.name;match.runtime=true;match.world=worldName;
            match.lobby=remap(template.lobby,copied);
            for(Team team:Team.values()){
                match.spawns.put(team,remap(template.spawns.get(team),copied));
                match.beds.put(team,remap(template.beds.get(team),copied));
            }
            for(Generator generator:template.generators){Location location=remap(generator.loc,copied);if(location!=null)match.generators.add(new Generator(location,generator.type));}
            instances.put(match.name.toLowerCase(Locale.ROOT),match);
            plugin.getLogger().info("Instância "+match.name+" criada usando cópia independente de "+template.name+" ("+worldName+")");
            return match;
        }catch(Exception ex){
            plugin.getLogger().severe("Falha ao copiar mapa "+template.name+": "+ex.getMessage());
            // Remove only the exact partial directory created by this attempt.
            if(generatedWorldName!=null){
                World partial=Bukkit.getWorld(generatedWorldName);
                if(partial!=null)Bukkit.unloadWorld(partial,false);
                try{deleteDirectory(Bukkit.getWorldContainer().toPath().resolve(generatedWorldName));}
                catch(IOException cleanupError){plugin.getLogger().warning("Não foi possível limpar cópia incompleta: "+cleanupError.getMessage());}
            }
            return null;
        }
    }
    private Location remap(Location original,World target){return original==null?null:new Location(target,original.getX(),original.getY(),original.getZ(),original.getYaw(),original.getPitch());}
    private void copyWorldFolder(Path source,Path target)throws IOException{
        Files.walkFileTree(source,new SimpleFileVisitor<>(){
            @Override public FileVisitResult preVisitDirectory(Path dir,BasicFileAttributes attrs)throws IOException{
                String name=dir.getFileName()==null?"":dir.getFileName().toString();
                if(dir.equals(source.resolve("playerdata"))||dir.equals(source.resolve("advancements"))||dir.equals(source.resolve("stats")))return FileVisitResult.SKIP_SUBTREE;
                Files.createDirectories(target.resolve(source.relativize(dir)));return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path file,BasicFileAttributes attrs)throws IOException{
                String name=file.getFileName().toString();if(name.equals("session.lock")||name.equals("uid.dat"))return FileVisitResult.CONTINUE;
                Files.copy(file,target.resolve(source.relativize(file)),StandardCopyOption.REPLACE_EXISTING);return FileVisitResult.CONTINUE;
            }
        });
    }
    public void join(Player p,String arenaName){join(p,arenaName,Mode.DOUBLES);}
    public void join(Player p,String arenaName,Mode requestedMode){Arena template=get(arenaName);if(template==null){msg(p,"&cMapa não encontrado.");return;}if(playerArena.containsKey(p.getUniqueId())){msg(p,"&cVocê já está em uma partida.");return;}int max=requestedMode.teamCount*requestedMode.teamSize;Arena a=null;for(Arena candidate:instances.values())if(candidate.templateName.equalsIgnoreCase(template.name)&&candidate.mode==requestedMode&&(candidate.state==State.WAITING||candidate.state==State.STARTING)&&candidate.alive.size()<max){a=candidate;break;}if(a==null)a=createInstance(template);if(a==null){msg(p,"&cNão foi possível preparar uma cópia do mapa. Avise a administração.");return;}if(a.alive.isEmpty())a.mode=requestedMode;else if(a.mode!=requestedMode){msg(p,"&cEsta sala está configurada para "+a.mode.label+".");return;}if(a.alive.size()>=max){msg(p,"&cEssa partida está cheia.");return;}
        Team chosen=null;int min=Integer.MAX_VALUE;Team[] teams=Team.values();for(int i=0;i<requestedMode.teamCount;i++){Team t=teams[i];int size=a.members.get(t).size();if(size<requestedMode.teamSize&&size<min){min=size;chosen=t;}}if(chosen==null){msg(p,"&cNão há vaga nesta partida.");return;}a.members.get(chosen).add(p.getUniqueId());a.alive.add(p.getUniqueId());a.participants.add(p.getUniqueId());playerArena.put(p.getUniqueId(),a);playerTeam.put(p.getUniqueId(),chosen);p.getInventory().clear();p.setGameMode(GameMode.SURVIVAL);Location target=a.lobby!=null?a.lobby:a.spawns.get(chosen);if(target!=null)p.teleport(target);broadcast(a,"&a"+p.getName()+" entrou! (&f"+a.alive.size()+"/"+max+" jogadores &7| "+requestedMode.label+"&a)");int minPlayers=plugin.getConfig().getInt("settings.min-players",2);if(a.alive.size()>=minPlayers&&a.state==State.WAITING)countdown(a);}
    private void countdown(Arena a){a.state=State.STARTING;a.countdown=plugin.getConfig().getInt("settings.countdown-seconds",30);new org.bukkit.scheduler.BukkitRunnable(){public void run(){if(a.state!=State.STARTING){cancel();return;}if(a.alive.size()<plugin.getConfig().getInt("settings.min-players",2)){a.state=State.WAITING;broadcast(a,"&cContagem cancelada: jogadores insuficientes.");cancel();return;}if(a.countdown<=0){start(a,false);cancel();return;}if(a.countdown<=10||a.countdown%10==0)broadcast(a,"&eA partida começa em "+a.countdown+"s!");a.countdown--;}}.runTaskTimer(plugin,0L,20L);}
    private void start(Arena a,boolean forced){if(a.state==State.RUNNING){return;}if(!forced&&a.state!=State.STARTING)return;if(a.alive.size()<2){broadcast(a,"&cSão necessários pelo menos 2 jogadores.");a.state=State.WAITING;return;}for(int i=0;i<a.mode.teamCount;i++){Team t=Team.values()[i];if(!a.members.get(t).isEmpty()&&(a.spawns.get(t)==null||a.beds.get(t)==null)){broadcast(a,"&cConfiguração incompleta: defina spawn e cama de cada time participante.");a.state=State.WAITING;return;}a.bedAlive.put(t,true);}a.state=State.RUNNING;for(UUID id:new ArrayList<>(a.alive)){Player p=Bukkit.getPlayer(id);Team t=playerTeam.get(id);if(p!=null){p.getInventory().clear();p.setHealth(20);p.setFoodLevel(20);p.setGameMode(GameMode.SURVIVAL);p.teleport(a.spawns.get(t));giveStartItems(p);applyTeamUpgrades(p,a,t);}}broadcast(a,"&aA partida começou! Proteja sua cama!");}
    private void giveStartItems(Player p){p.getInventory().addItem(new ItemStack(Material.WOODEN_SWORD));}
    public void leave(Player p,boolean teleport){Arena a=playerArena.remove(p.getUniqueId());Team t=playerTeam.remove(p.getUniqueId());if(a==null)return;a.alive.remove(p.getUniqueId());if(t!=null)a.members.get(t).remove(p.getUniqueId());a.participants.remove(p.getUniqueId());BukkitTask task=respawns.remove(p.getUniqueId());if(task!=null)task.cancel();protection.remove(p.getUniqueId());p.getInventory().clear();if(teleport){Location exit=exitLocation(a);if(exit!=null)p.teleport(exit);}broadcast(a,"&e"+p.getName()+" saiu da partida.");checkWinner(a);}
    private Location exitLocation(Arena match){Arena template=get(match.templateName);if(template!=null&&template.lobby!=null)return template.lobby;return match.runtime?null:match.lobby;}
    private void stop(Arena a,boolean announce){
        Location exit=exitLocation(a);
        if(announce)broadcast(a,"&ePartida encerrada.");
        for(UUID id:new ArrayList<>(a.participants)){
            Player p=Bukkit.getPlayer(id);
            if(p!=null){p.getInventory().clear();if(exit!=null)p.teleport(exit);p.setGameMode(GameMode.SURVIVAL);}
            playerArena.remove(id);playerTeam.remove(id);eliminated.remove(id);
            BukkitTask task=respawns.remove(id);if(task!=null)task.cancel();
        }
        a.participants.clear();for(Team t:Team.values()){a.members.get(t).clear();a.upgrades.get(t).clear();}a.alive.clear();a.state=State.WAITING;
        for(Team t:Team.values())a.bedAlive.put(t,true);
        if(a.runtime){
            instances.remove(a.name.toLowerCase(Locale.ROOT));
            String worldName=a.world;
            // Wait two ticks so teleports and inventory/state changes finish before unloading.
            Bukkit.getScheduler().runTaskLater(plugin,()->unloadAndDeleteRuntimeWorld(worldName,3),2L);
        }
    }

    /** Unloads and physically deletes one generated match world; never touches a template world. */
    private void unloadAndDeleteRuntimeWorld(String worldName){unloadAndDeleteRuntimeWorld(worldName,0);}
    private void unloadAndDeleteRuntimeWorld(String worldName,int retriesRemaining){
        if(worldName==null||!worldName.startsWith("bwe_")){
            plugin.getLogger().warning("Recusada a remoção de mundo que não parece ser uma instância BWeclipse: "+worldName);
            return;
        }
        World world=Bukkit.getWorld(worldName);
        if(world!=null&&!Bukkit.unloadWorld(world,false)){
            if(retriesRemaining>0&&plugin.isEnabled()){
                Bukkit.getScheduler().runTaskLater(plugin,()->unloadAndDeleteRuntimeWorld(worldName,retriesRemaining-1),20L);
            }else plugin.getLogger().severe("Não foi possível descarregar o mundo temporário "+worldName+"; pasta preservada para evitar corrupção.");
            return;
        }
        Path container=Bukkit.getWorldContainer().toPath().toAbsolutePath().normalize();
        Path folder=container.resolve(worldName).normalize();
        if(!folder.getParent().equals(container)){
            plugin.getLogger().severe("Caminho inseguro recusado ao apagar mundo temporário: "+folder);
            return;
        }
        try{
            if(Files.exists(folder))deleteDirectory(folder);
            plugin.getLogger().info("Mundo replicado da partida removido: "+worldName);
        }catch(IOException ex){plugin.getLogger().severe("Não foi possível remover o mundo temporário "+worldName+": "+ex.getMessage());}
    }
    private void deleteDirectory(Path folder)throws IOException{
        if(!Files.exists(folder))return;
        try(var paths=Files.walk(folder)){
            for(Path path:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(path);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void onBreak(BlockBreakEvent e){Player p=e.getPlayer();Arena a=playerArena.get(p.getUniqueId());if(a==null||a.state!=State.RUNNING)return;Team own=playerTeam.get(p.getUniqueId());for(Team t:Team.values()){Location bed=a.beds.get(t);if(bed!=null&&isConfiguredBedBlock(e.getBlock(),bed)&&a.bedAlive.getOrDefault(t,false)){if(own==t){e.setCancelled(true);msg(p,"&cVocê não pode destruir sua própria cama.");return;}a.bedAlive.put(t,false);e.setDropItems(false);e.setExpToDrop(0);broadcast(a,t.title()+"&c perdeu a cama! Agora não pode mais renascer.");return;}}}
    private boolean isConfiguredBedBlock(Block block,Location configured){if(sameBlock(block.getLocation(),configured))return true;if(!(block.getBlockData() instanceof org.bukkit.block.data.type.Bed bed))return false;Block other=block.getRelative(bed.getPart()==org.bukkit.block.data.type.Bed.Part.HEAD?bed.getFacing().getOppositeFace():bed.getFacing());return sameBlock(other.getLocation(),configured); }
    @EventHandler(ignoreCancelled=true) public void onMove(PlayerMoveEvent e){if(e.getTo()==null||e.getFrom().getBlockX()==e.getTo().getBlockX()&&e.getFrom().getBlockY()==e.getTo().getBlockY()&&e.getFrom().getBlockZ()==e.getTo().getBlockZ())return;Player intruder=e.getPlayer();Arena a=playerArena.get(intruder.getUniqueId());if(a==null||a.state!=State.RUNNING)return;Team enemy=playerTeam.get(intruder.getUniqueId());for(Team defender:Team.values()){if(defender==enemy||!a.upgrades.get(defender).contains("trap"))continue;Location bed=a.beds.get(defender);if(bed==null||!bed.getWorld().equals(e.getTo().getWorld())||bed.distanceSquared(e.getTo())>36)continue;a.upgrades.get(defender).remove("trap");intruder.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS,100,0));intruder.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOWNESS,100,0));broadcast(a,defender.title()+"&c ativou uma armadilha! Invasor detectado.");for(UUID id:a.members.get(defender)){Player ally=Bukkit.getPlayer(id);if(ally!=null)ally.playSound(ally.getLocation(),Sound.BLOCK_NOTE_BLOCK_BELL,1f,0.7f);}return;}}
    @EventHandler(ignoreCancelled=true) public void onPlace(BlockPlaceEvent e){Arena a=playerArena.get(e.getPlayer().getUniqueId());if(a!=null&&a.state==State.RUNNING){e.getPlayer().sendActionBar(BWeclipsePlugin.color("&aConstrua e proteja sua cama!"));}}
    private boolean sameBlock(Location a,Location b){return a.getWorld().equals(b.getWorld())&&a.getBlockX()==b.getBlockX()&&a.getBlockY()==b.getBlockY()&&a.getBlockZ()==b.getBlockZ();}
    @EventHandler public void onDeath(PlayerDeathEvent e){Player p=e.getEntity();Arena a=playerArena.get(p.getUniqueId());if(a==null||a.state!=State.RUNNING)return;e.getDrops().clear();e.setDroppedExp(0);Team t=playerTeam.get(p.getUniqueId());if(a.bedAlive.getOrDefault(t,false)){deathLocations.put(p.getUniqueId(),a.spawns.get(t));int seconds=plugin.getConfig().getInt("settings.respawn-seconds",5);broadcast(a,"&e"+p.getName()+" morreu e renascerá em "+seconds+"s.");BukkitTask old=respawns.remove(p.getUniqueId());if(old!=null)old.cancel();BukkitTask task=Bukkit.getScheduler().runTaskLater(plugin,()->{if(!p.isOnline()||!a.alive.contains(p.getUniqueId())||a.state!=State.RUNNING)return;p.spigot().respawn();},seconds*20L);respawns.put(p.getUniqueId(),task);}else{a.alive.remove(p.getUniqueId());a.members.get(t).remove(p.getUniqueId());playerArena.remove(p.getUniqueId());playerTeam.remove(p.getUniqueId());eliminated.put(p.getUniqueId(),a.lobby);broadcast(a,t.title()+"&c foi eliminado! "+p.getName()+" não tinha cama.");checkWinner(a);}}
    @EventHandler public void onRespawn(PlayerRespawnEvent e){Player p=e.getPlayer();if(eliminated.containsKey(p.getUniqueId())){Location lobby=eliminated.remove(p.getUniqueId());if(lobby!=null)e.setRespawnLocation(lobby);Bukkit.getScheduler().runTaskLater(plugin,()->{if(p.isOnline())p.setGameMode(GameMode.SPECTATOR);},2L);return;}Arena a=playerArena.get(p.getUniqueId());if(a==null)return;Team t=playerTeam.get(p.getUniqueId());Location l=a.spawns.get(t);if(l!=null)e.setRespawnLocation(l);Bukkit.getScheduler().runTaskLater(plugin,()->{if(p.isOnline()&&a.alive.contains(p.getUniqueId())){p.getInventory().clear();giveStartItems(p);p.setHealth(20);p.setFoodLevel(20);applyTeamUpgrades(p,a,t);}},2L);}
    @EventHandler public void onQuit(PlayerQuitEvent e){Player p=e.getPlayer();if(playerArena.containsKey(p.getUniqueId()))leave(p,false);}
    @EventHandler(ignoreCancelled=true) public void onDamage(EntityDamageEvent e){if(!(e.getEntity() instanceof Player p))return;Arena a=playerArena.get(p.getUniqueId());if(a!=null&&a.state!=State.RUNNING)e.setCancelled(true);Long until=protection.get(p.getUniqueId());if(until!=null&&until>System.currentTimeMillis())e.setCancelled(true);}
    private void checkWinner(Arena a){if(a.state!=State.RUNNING)return;Set<Team> active=new HashSet<>();for(Team t:Team.values())if(!a.members.get(t).isEmpty())active.add(t);if(active.size()<=1){Team win=active.isEmpty()?null:active.iterator().next();broadcast(a,win==null?"&ePartida terminou sem vencedor.":"&6★ "+win.title()+"&a venceu o Bed Wars!");a.state=State.ENDING;Bukkit.getScheduler().runTaskLater(plugin,()->stop(a,false),100L);}}


    private void buyTeamUpgrade(Player p,String key){Arena a=playerArena.get(p.getUniqueId());Team t=playerTeam.get(p.getUniqueId());if(a==null||a.state!=State.RUNNING||t==null){msg(p,"&cEntre em uma partida ativa para comprar melhorias.");return;}String upgrade=key.toLowerCase(Locale.ROOT);Map<String,Integer> costs=Map.of("sharpness",4,"protection",2,"haste",2,"heal-pool",3,"trap",2);Integer cost=costs.get(upgrade);if(cost==null){msg(p,"&cUpgrade inválido: sharpness, protection, haste, heal-pool ou trap.");return;}if(a.upgrades.get(t).contains(upgrade)){msg(p,"&cSua equipe já possui essa melhoria.");return;}if(count(p,Material.DIAMOND)<cost){msg(p,"&cVocê precisa de "+cost+" diamantes.");return;}remove(p,Material.DIAMOND,cost);a.upgrades.get(t).add(upgrade);for(UUID id:a.members.get(t)){Player member=Bukkit.getPlayer(id);if(member!=null)applyTeamUpgrades(member,a,t);}broadcast(a,t.title()+"&a comprou a melhoria &f"+upgrade+"&a!");}
    private void applyTeamUpgrades(Player p,Arena a,Team t){Set<String> upgrades=a.upgrades.get(t);if(upgrades==null)return;if(upgrades.contains("sharpness")){for(ItemStack item:p.getInventory().getContents())if(item!=null&&item.getType().name().endsWith("_SWORD")&&!item.containsEnchantment(Enchantment.SHARPNESS))item.addEnchantment(Enchantment.SHARPNESS,1);}
        if(upgrades.contains("protection")){for(ItemStack item:p.getInventory().getArmorContents())if(item!=null&&!item.containsEnchantment(Enchantment.PROTECTION))item.addEnchantment(Enchantment.PROTECTION,1);}
        if(upgrades.contains("haste"))p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.HASTE,20*60*60,0,true,false));
        if(upgrades.contains("heal-pool")&&p.getLocation().distanceSquared(a.spawns.get(t))<=100)p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.REGENERATION,100,0,true,false));}

    private void tickGenerators(){for(Arena a:instances.values())if(a.state==State.RUNNING){for(Generator g:a.generators){if(g.loc==null||g.loc.getWorld()==null)continue;int interval=switch(g.type){case "gold"->3;case "diamond"->20;case "emerald"->30;default->1;};if(++g.elapsed<interval)continue;g.elapsed=0;Material m=switch(g.type){case "gold"->Material.GOLD_INGOT;case "diamond"->Material.DIAMOND;case "emerald"->Material.EMERALD;default->Material.IRON_INGOT;};Item item=g.loc.getWorld().dropItemNaturally(g.loc.clone().add(.5,.3,.5),new ItemStack(m));item.setVelocity(new Vector(0,.12,0));}for(Team team:Team.values())if(a.upgrades.get(team).contains("heal-pool")){Location spawn=a.spawns.get(team);if(spawn==null)continue;for(UUID id:a.members.get(team)){Player member=Bukkit.getPlayer(id);if(member!=null&&member.getWorld().equals(spawn.getWorld())&&member.getLocation().distanceSquared(spawn)<=100)member.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.REGENERATION,40,0,true,false));}}}}

    private static final String SHOP_MAIN="§8Loja Bed Wars", SHOP_PREFIX="§8Loja: ";
    private record ShopProduct(Material material,String name,int amount,int cost,Material currency,String category,String extra) {}
    private List<ShopProduct> products(String category){
        return switch(category){
            case "Blocos" -> List.of(prod(Material.WHITE_WOOL,"&fLã x16",16,4,Material.IRON_INGOT,category),prod(Material.TERRACOTTA,"&6Terracota x16",16,12,Material.IRON_INGOT,category),prod(Material.END_STONE,"&ePedra do Fim x12",12,24,Material.IRON_INGOT,category),prod(Material.GLASS,"&bVidro x4",4,12,Material.IRON_INGOT,category),prod(Material.LADDER,"&fEscada x16",16,4,Material.IRON_INGOT,category),prod(Material.OAK_PLANKS,"&6Tábuas x16",16,4,Material.GOLD_INGOT,category),prod(Material.OBSIDIAN,"&5Obsidiana x4",4,4,Material.EMERALD,category),prod(Material.SPONGE,"&eEsponja x4",4,3,Material.GOLD_INGOT,category));
            case "Combate" -> List.of(prod(Material.STONE_SWORD,"&7Espada de Pedra",1,10,Material.IRON_INGOT,category),prod(Material.IRON_SWORD,"&fEspada de Ferro",1,7,Material.GOLD_INGOT,category),prod(Material.DIAMOND_SWORD,"&bEspada de Diamante",1,4,Material.EMERALD,category),prod(Material.STICK,"&fGraveto Repulsor",1,5,Material.GOLD_INGOT,category,"KNOCKBACK"),prod(Material.ARROW,"&fFlechas x8",8,2,Material.GOLD_INGOT,category));
            case "Armadura" -> List.of(prod(Material.CHAINMAIL_BOOTS,"&7Botas de Malha",1,40,Material.IRON_INGOT,category),prod(Material.IRON_BOOTS,"&fBotas de Ferro",1,12,Material.GOLD_INGOT,category),prod(Material.DIAMOND_BOOTS,"&bBotas de Diamante",1,6,Material.EMERALD,category),prod(Material.CHAINMAIL_LEGGINGS,"&7Calças de Malha",1,40,Material.IRON_INGOT,category),prod(Material.IRON_LEGGINGS,"&fCalças de Ferro",1,12,Material.GOLD_INGOT,category),prod(Material.DIAMOND_LEGGINGS,"&bCalças de Diamante",1,6,Material.EMERALD,category),prod(Material.IRON_CHESTPLATE,"&fPeitoral de Ferro",1,12,Material.GOLD_INGOT,category),prod(Material.DIAMOND_CHESTPLATE,"&bPeitoral de Diamante",1,6,Material.EMERALD,category));
            case "Ferramentas" -> List.of(prod(Material.WOODEN_PICKAXE,"&6Picareta de Madeira",1,10,Material.IRON_INGOT,category),prod(Material.IRON_PICKAXE,"&fPicareta de Ferro",1,10,Material.GOLD_INGOT,category),prod(Material.GOLDEN_PICKAXE,"&ePicareta de Ouro",1,3,Material.GOLD_INGOT,category),prod(Material.DIAMOND_PICKAXE,"&bPicareta de Diamante",1,6,Material.GOLD_INGOT,category),prod(Material.WOODEN_AXE,"&6Machado de Madeira",1,10,Material.IRON_INGOT,category),prod(Material.IRON_AXE,"&fMachado de Ferro",1,10,Material.GOLD_INGOT,category),prod(Material.DIAMOND_AXE,"&bMachado de Diamante",1,6,Material.GOLD_INGOT,category),prod(Material.SHEARS,"&fTesoura",1,20,Material.IRON_INGOT,category));
            case "Distância" -> List.of(prod(Material.BOW,"&6Arco",1,12,Material.GOLD_INGOT,category),prod(Material.BOW,"&eArco Poder I",1,6,Material.EMERALD,category,"POWER"),prod(Material.BOW,"&cArco Repulsão I",1,6,Material.EMERALD,category,"PUNCH"),prod(Material.ARROW,"&fFlechas x16",16,2,Material.GOLD_INGOT,category),prod(Material.STICK,"&bEstilingue",1,24,Material.IRON_INGOT,category,"SLINGSHOT"),prod(Material.FIRE_CHARGE,"&cBola de Fogo",1,40,Material.IRON_INGOT,category,"FIREBALL"));
            case "Utilidades" -> List.of(prod(Material.GOLDEN_APPLE,"&6Maçã Dourada",1,3,Material.GOLD_INGOT,category),prod(Material.TNT,"&cTNT",1,4,Material.GOLD_INGOT,category),prod(Material.ENDER_PEARL,"&5Pérola do Fim",1,4,Material.EMERALD,category),prod(Material.WATER_BUCKET,"&bBalde de Água",1,3,Material.GOLD_INGOT,category),prod(Material.EGG,"&fOvo",1,2,Material.EMERALD,category),prod(Material.SILVERFISH_SPAWN_EGG,"&7Traça",1,40,Material.IRON_INGOT,category),prod(Material.IRON_GOLEM_SPAWN_EGG,"&fGolem de Ferro",1,120,Material.IRON_INGOT,category),prod(Material.POTION,"&dPoção de Velocidade",1,1,Material.EMERALD,category,"SPEED"),prod(Material.POTION,"&5Poção de Invisibilidade",1,2,Material.EMERALD,category,"INVISIBILITY"),prod(Material.MILK_BUCKET,"&fLeite",1,4,Material.GOLD_INGOT,category),prod(Material.POTION,"&aPoção de Pulo",1,1,Material.EMERALD,category,"JUMP"));
            default -> List.of();
        };
    }
    private ShopProduct prod(Material m,String name,int amount,int cost,Material currency,String category){return prod(m,name,amount,cost,currency,category,"");}
    private ShopProduct prod(Material m,String name,int amount,int cost,Material currency,String category,String extra){return new ShopProduct(m,name,amount,cost,currency,category,extra);}
    public void openNpcShop(Player p){openShop(p);}
    public void buyNpcUpgrade(Player p,String upgrade){buyTeamUpgrade(p,upgrade);}
    private void openShop(Player p){Arena a=playerArena.get(p.getUniqueId());if(a==null||a.state!=State.RUNNING){msg(p,"&cEntre em uma partida para usar a loja.");return;}Inventory inv=Bukkit.createInventory(null,54,SHOP_MAIN);category(inv,10,Material.WHITE_WOOL,"&fBlocos","&7Lã, terracota, obsidiana e mais");category(inv,12,Material.IRON_SWORD,"&cCombate","&7Espadas, graveto e flechas");category(inv,14,Material.IRON_CHESTPLATE,"&bArmadura","&7Peças de armadura");category(inv,16,Material.DIAMOND_PICKAXE,"&eFerramentas","&7Picaretas, machados e tesoura");category(inv,30,Material.BOW,"&6Distância","&7Arcos, flechas e bolas de fogo");category(inv,32,Material.ENDER_PEARL,"&dUtilidades","&7Poções, TNT, pérola e itens especiais");p.openInventory(inv);}
    private void category(Inventory inv,int slot,Material icon,String name,String description){ItemStack i=new ItemStack(icon);ItemMeta m=i.getItemMeta();m.setDisplayName(BWeclipsePlugin.color(name));m.setLore(List.of(BWeclipsePlugin.color(description),"§8Clique para abrir"));i.setItemMeta(m);inv.setItem(slot,i);}
    private void openCategory(Player p,String category){Inventory inv=Bukkit.createInventory(null,54,SHOP_PREFIX+category);List<ShopProduct> list=products(category);int[] slots={10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34};for(int n=0;n<list.size()&&n<slots.length;n++){ShopProduct product=list.get(n);ItemStack icon=new ItemStack(product.material(),product.amount());ItemMeta meta=icon.getItemMeta();meta.setDisplayName(BWeclipsePlugin.color(product.name()));List<String> lore=new ArrayList<>();lore.add(BWeclipsePlugin.color("&7Preço: &e"+product.cost()+" "+currencyName(product.currency())));lore.add(BWeclipsePlugin.color("&aClique para comprar"));lore.add("§0BUY:"+product.category()+":"+product.material().name()+":"+product.amount()+":"+product.cost()+":"+product.currency().name()+":"+product.extra());meta.setLore(lore);icon.setItemMeta(meta);inv.setItem(slots[n],icon);}ItemStack back=new ItemStack(Material.ARROW);ItemMeta bm=back.getItemMeta();bm.setDisplayName(BWeclipsePlugin.color("&cVoltar"));back.setItemMeta(bm);inv.setItem(49,back);p.openInventory(inv);}
    private String currencyName(Material m){return switch(m){case IRON_INGOT->"ferros";case GOLD_INGOT->"ouros";case DIAMOND->"diamantes";default->"esmeraldas";};}
    private boolean inRunningMatch(Player p){Arena a=playerArena.get(p.getUniqueId());return a!=null&&a.state==State.RUNNING;}
    private boolean ready(Player p,String key,long millis){long now=System.currentTimeMillis();String k=p.getUniqueId()+":"+key;Long last=itemCooldowns.get(UUID.nameUUIDFromBytes(k.getBytes(java.nio.charset.StandardCharsets.UTF_8)));if(last!=null&&now-last<millis){p.sendActionBar(BWeclipsePlugin.color("&cAguarde "+Math.max(1,(millis-(now-last)+999)/1000)+"s"));return false;}itemCooldowns.put(UUID.nameUUIDFromBytes(k.getBytes(java.nio.charset.StandardCharsets.UTF_8)),now);return true;}
    @EventHandler(ignoreCancelled=true) public void onSpecialItemUse(PlayerInteractEvent e){
        Player p=e.getPlayer();if(!inRunningMatch(p))return;ItemStack hand=e.getItem();if(hand==null||!hand.hasItemMeta())return;
        String name=hand.getItemMeta().hasDisplayName()?ChatColor.stripColor(hand.getItemMeta().getDisplayName()):"";
        if(e.getAction()!=Action.RIGHT_CLICK_AIR&&e.getAction()!=Action.RIGHT_CLICK_BLOCK)return;
        if(name.equalsIgnoreCase("Estilingue")&&hand.getType()==Material.STICK){e.setCancelled(true);if(!ready(p,"slingshot",1000))return;Snowball shot=p.launchProjectile(Snowball.class);shot.setVelocity(p.getEyeLocation().getDirection().multiply(2.5));shot.setShooter(p);p.getWorld().playSound(p.getLocation(),Sound.ENTITY_SNOWBALL_THROW,1f,1.25f);p.getWorld().spawnParticle(Particle.CRIT,p.getEyeLocation(),5,.08,.08,.08,.03);return;}
        if((name.equalsIgnoreCase("Bola de Fogo")||hand.getType()==Material.FIRE_CHARGE)&&hand.getType()==Material.FIRE_CHARGE){e.setCancelled(true);if(!ready(p,"fireball",900))return;Fireball fire=p.launchProjectile(Fireball.class);fire.setVelocity(p.getEyeLocation().getDirection().multiply(1.25));fire.setIsIncendiary(false);fire.setYield(2.0f);fire.setShooter(p);p.getWorld().playSound(p.getLocation(),Sound.ENTITY_GHAST_SHOOT,1f,1.2f);p.getWorld().spawnParticle(Particle.FLAME,p.getEyeLocation(),12,.12,.12,.12,.04);if(hand.getAmount()>1)hand.setAmount(hand.getAmount()-1);else p.getInventory().setItemInMainHand(null);return;}
    }
    @EventHandler(ignoreCancelled=true) public void onProjectileHit(ProjectileHitEvent e){
        if(!(e.getEntity().getShooter() instanceof Player shooter))return;Arena a=playerArena.get(shooter.getUniqueId());if(a==null||a.state!=State.RUNNING)return;
        Entity hit=e.getHitEntity();if(hit instanceof Player target){Arena other=playerArena.get(target.getUniqueId());if(other==a&&!Objects.equals(playerTeam.get(shooter.getUniqueId()),playerTeam.get(target.getUniqueId()))){
            if(e.getEntity() instanceof Snowball){target.damage(1.5,shooter);target.setVelocity(target.getVelocity().add(shooter.getLocation().getDirection().multiply(.65)).setY(Math.max(.25,target.getVelocity().getY()+.2)));}
            else if(e.getEntity() instanceof org.bukkit.entity.Egg){target.setVelocity(target.getVelocity().add(shooter.getLocation().getDirection().multiply(.9)).setY(Math.max(.35,target.getVelocity().getY()+.3)));}
            target.getWorld().spawnParticle(Particle.CRIT,target.getLocation().add(0,1,0),12,.25,.35,.25,.08);
        }}
    }
    @EventHandler(ignoreCancelled=true) public void onCombatDamage(EntityDamageByEntityEvent e){
        Player attacker=null;if(e.getDamager() instanceof Player p)attacker=p;else if(e.getDamager() instanceof Projectile projectile&&projectile.getShooter() instanceof Player p)attacker=p;
        if(attacker==null||!(e.getEntity() instanceof Player victim))return;Arena a=playerArena.get(attacker.getUniqueId());Arena b=playerArena.get(victim.getUniqueId());if(a!=null&&a==b&&Objects.equals(playerTeam.get(attacker.getUniqueId()),playerTeam.get(victim.getUniqueId()))){e.setCancelled(true);}
    }
    @EventHandler(ignoreCancelled=true) public void onFireballExplosion(EntityExplodeEvent e){if(!(e.getEntity() instanceof Fireball fire)||!(fire.getShooter() instanceof Player shooter))return;Arena a=playerArena.get(shooter.getUniqueId());if(a==null||a.state!=State.RUNNING)return;for(Block block:new ArrayList<>(e.blockList())){boolean isBed=false;for(Team team:Team.values()){Location bed=a.beds.get(team);if(bed!=null&&sameBlock(block.getLocation(),bed)){isBed=true;break;}}if(isBed||block.getType()==Material.BEDROCK||block.getType()==Material.END_PORTAL_FRAME)e.blockList().remove(block);}}

    @EventHandler public void onShop(InventoryClickEvent e){if(!(e.getWhoClicked() instanceof Player p))return;String title=e.getView().getTitle();if(!title.equals(SHOP_MAIN)&&!title.startsWith(SHOP_PREFIX))return;e.setCancelled(true);if(e.getClickedInventory()==null||e.getClickedInventory()!=e.getView().getTopInventory())return;ItemStack clicked=e.getCurrentItem();if(clicked==null||!clicked.hasItemMeta())return;if(title.equals(SHOP_MAIN)){String category=switch(clicked.getType()){case WHITE_WOOL->"Blocos";case IRON_SWORD->"Combate";case IRON_CHESTPLATE->"Armadura";case DIAMOND_PICKAXE->"Ferramentas";case BOW->"Distância";case ENDER_PEARL->"Utilidades";default->null;};if(category!=null)openCategory(p,category);return;}if(clicked.getType()==Material.ARROW){openShop(p);return;}List<String> lore=clicked.getItemMeta().getLore();if(lore==null)return;String marker=lore.stream().filter(line->line.startsWith("§0BUY:")).findFirst().orElse(null);if(marker==null)return;try{String[] data=marker.substring(6).split(":",-1);Material material=Material.valueOf(data[1]);int amount=Integer.parseInt(data[2]),cost=Integer.parseInt(data[3]);Material currency=Material.valueOf(data[4]);String extra=data.length>5?data[5]:"";if(count(p,currency)<cost){msg(p,"&cVocê não tem recursos suficientes.");return;}if(material==Material.IRON_SWORD||material==Material.STONE_SWORD||material==Material.DIAMOND_SWORD){int current=bestSword(p);if(swordTier(material)<=current){msg(p,"&cVocê já possui uma espada igual ou superior.");return;}}if(material==Material.IRON_BOOTS||material==Material.DIAMOND_BOOTS||material==Material.CHAINMAIL_BOOTS||material==Material.IRON_LEGGINGS||material==Material.DIAMOND_LEGGINGS||material==Material.CHAINMAIL_LEGGINGS||material==Material.IRON_CHESTPLATE||material==Material.DIAMOND_CHESTPLATE){if(hasEqualOrBetterArmor(p,material)){msg(p,"&cVocê já possui essa peça ou uma superior.");return;}}remove(p,currency,cost);ItemStack reward=new ItemStack(material,amount);if(extra.equals("KNOCKBACK")){ItemMeta meta=reward.getItemMeta();meta.addEnchant(Enchantment.KNOCKBACK,1,true);meta.setDisplayName(BWeclipsePlugin.color("&fGraveto Repulsor"));reward.setItemMeta(meta);}else if(extra.equals("SLINGSHOT")){ItemMeta meta=reward.getItemMeta();meta.setDisplayName(BWeclipsePlugin.color("&bEstilingue"));meta.setLore(List.of(BWeclipsePlugin.color("&7Clique com o botão direito para disparar"),BWeclipsePlugin.color("&7Recarga: 1 segundo")));meta.addEnchant(Enchantment.KNOCKBACK,1,true);meta.setEnchantmentGlintOverride(true);reward.setItemMeta(meta);}else if(extra.equals("POWER")||extra.equals("PUNCH")){ItemMeta meta=reward.getItemMeta();meta.addEnchant(extra.equals("POWER")?Enchantment.POWER:Enchantment.PUNCH,1,true);reward.setItemMeta(meta);}else if(extra.equals("SPEED")||extra.equals("INVISIBILITY")||extra.equals("JUMP")){org.bukkit.inventory.meta.PotionMeta pm=(org.bukkit.inventory.meta.PotionMeta)reward.getItemMeta();pm.setBasePotionType(extra.equals("SPEED")?org.bukkit.potion.PotionType.SWIFTNESS:extra.equals("JUMP")?org.bukkit.potion.PotionType.LEAPING:org.bukkit.potion.PotionType.INVISIBILITY);reward.setItemMeta(pm);}if(material==Material.IRON_SWORD||material==Material.STONE_SWORD||material==Material.DIAMOND_SWORD){for(ItemStack it:p.getInventory().getContents())if(it!=null&&(it.getType()==Material.WOODEN_SWORD||it.getType()==Material.STONE_SWORD||it.getType()==Material.IRON_SWORD))p.getInventory().remove(it.getType());}if(material.name().endsWith("_BOOTS"))p.getInventory().setBoots(reward);else if(material.name().endsWith("_LEGGINGS"))p.getInventory().setLeggings(reward);else if(material.name().endsWith("_CHESTPLATE"))p.getInventory().setChestplate(reward);else{Map<Integer,ItemStack> overflow=p.getInventory().addItem(reward);for(ItemStack rest:overflow.values())p.getWorld().dropItemNaturally(p.getLocation(),rest);}Arena match=playerArena.get(p.getUniqueId());Team team=playerTeam.get(p.getUniqueId());if(match!=null&&team!=null)applyTeamUpgrades(p,match,team);msg(p,"&aCompra realizada: &f"+material.name()+"&a!");}catch(Exception ex){msg(p,"&cNão foi possível concluir essa compra.");}}
    private int swordTier(Material m){return switch(m){case DIAMOND_SWORD->3;case IRON_SWORD->2;case STONE_SWORD->1;default->0;};}
    private int bestSword(Player p){int tier=0;for(ItemStack i:p.getInventory().getContents())if(i!=null)tier=Math.max(tier,swordTier(i.getType()));return tier;}
    private boolean hasEqualOrBetterArmor(Player p,Material target){int tier=armorTier(target);for(ItemStack i:p.getInventory().getArmorContents())if(i!=null&&armorSlot(i.getType())==armorSlot(target)&&armorTier(i.getType())>=tier)return true;return false;}
    private int armorSlot(Material m){String n=m.name();return n.endsWith("_BOOTS")?1:n.endsWith("_LEGGINGS")?2:n.endsWith("_CHESTPLATE")?3:0;}
    private int armorTier(Material m){String n=m.name();return n.startsWith("DIAMOND_")?3:n.startsWith("IRON_")?2:n.startsWith("CHAINMAIL_")?1:0;}
    private int count(Player p,Material m){int n=0;for(ItemStack i:p.getInventory().getContents())if(i!=null&&i.getType()==m)n+=i.getAmount();return n;}
    private void remove(Player p,Material m,int n){for(int slot=0;slot<p.getInventory().getSize()&&n>0;slot++){ItemStack i=p.getInventory().getItem(slot);if(i==null||i.getType()!=m)continue;int take=Math.min(n,i.getAmount());i.setAmount(i.getAmount()-take);n-=take;if(i.getAmount()<=0)p.getInventory().setItem(slot,null);}}
    @Override public List<String> onTabComplete(CommandSender s,Command c,String a,String[] args){
        if(args.length==0)return Collections.emptyList();
        List<String> options=new ArrayList<>();String sub=args[0].toLowerCase(Locale.ROOT);
        if(args.length==1)options.addAll(List.of("create","delete","setlobby","setspawn","setbed","setgenerator","join","leave","start","stop","list","shop","upgrade","reload"));
        else if(args.length==2&&List.of("delete","setlobby","setspawn","setbed","setgenerator","join","start","stop").contains(sub))options.addAll(arenas.keySet());
        else if(args.length==3&&sub.equals("join"))options.addAll(List.of("solo","duplas","3v3v3v3","4v4v4v4","4v4","8v8"));
        else if(args.length==2&&sub.equals("upgrade"))options.addAll(List.of("sharpness","protection","haste","heal-pool","trap"));
        else if(args.length==3&&(sub.equals("setspawn")||sub.equals("setbed")))Arrays.stream(Team.values()).map(Enum::name).forEach(options::add);
        else if(args.length==3&&sub.equals("setgenerator"))options.addAll(List.of("iron","gold","diamond","emerald"));
        String prefix=args[args.length-1].toLowerCase(Locale.ROOT);
        return options.stream().filter(v->v.toLowerCase(Locale.ROOT).startsWith(prefix)).sorted().toList();
    }
}
