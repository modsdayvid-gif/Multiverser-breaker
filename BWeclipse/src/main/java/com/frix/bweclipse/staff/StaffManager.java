package com.frix.bweclipse.staff;

import com.frix.bweclipse.BWeclipsePlugin;
import com.frix.bweclipse.bedwars.BedWarsManager;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import java.util.*;

public final class StaffManager implements Listener, CommandExecutor, TabCompleter {
    private static final String INV_PREFIX = "§0BWeclipse staff: ";
    private static final String TROLL_PLAYERS_TITLE = "§0Trollar: jogadores";
    private static final String TROLL_ACTIONS_TITLE = "§0Trollar: ações";
    private final Map<UUID,List<UUID>> trollPlayerMenus = new HashMap<>();
    private final Map<UUID,UUID> trollActionMenus = new HashMap<>();
    private static final List<String> TROLL_ACTIONS = List.of(
        "prender","soltar","lancar","cegar","confundir","raio","lentidao","salto",
        "levitar","rodopiar","mensagem","explosao","som","fome","escuridao","chuva"
    );
    private final BWeclipsePlugin plugin;
    private final BedWarsManager bedWars;
    private final Set<UUID> vanished = new HashSet<>();
    private final Map<UUID, SpectateState> spectating = new HashMap<>();
    private final Map<UUID, String> observedArenas = new HashMap<>();
    private final Map<UUID, float[]> frozen = new HashMap<>();
    private final Map<UUID, UUID> inventoryEditors = new HashMap<>();
    private record SpectateState(GameMode mode, Location location, boolean wasFlying) {}

    public StaffManager(BWeclipsePlugin plugin, BedWarsManager bedWars) { this.plugin=plugin; this.bedWars=bedWars; }
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        for (String n : List.of("spectarstaff","trollar","invee")) {
            PluginCommand c=plugin.getCommand(n); if(c!=null){c.setExecutor(this);c.setTabCompleter(this);}
        }
        Bukkit.getScheduler().runTaskTimer(plugin,this::refreshVisibility,10L,10L);
    }
    public void shutdown() {
        for(UUID id:new HashSet<>(frozen.keySet()))unfreeze(Bukkit.getPlayer(id));
        for(UUID id:new HashSet<>(spectating.keySet()))stopSpectating(Bukkit.getPlayer(id),false);
        for(Player p:Bukkit.getOnlinePlayers())for(Player viewer:Bukkit.getOnlinePlayers())if(!p.equals(viewer))viewer.showPlayer(plugin,p);
    }
    private String color(String s){return BWeclipsePlugin.color(s);}
    private void tell(CommandSender s,String m){s.sendMessage(color("&8[&bBWeclipse&8] "+m));}
    private boolean staff(CommandSender s){if(s.hasPermission("bweclipse.staff"))return true;tell(s,"&cVocê não tem permissão. (bweclipse.staff)");return false;}

    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(!staff(sender))return true;
        if(!(sender instanceof Player p)){tell(sender,"&cApenas jogadores podem usar este comando.");return true;}
        switch(command.getName().toLowerCase(Locale.ROOT)){
            case "spectarstaff" -> {
                if(args.length==0||args[0].equalsIgnoreCase("off")){
                    if(!spectating.containsKey(p.getUniqueId())&&!vanished.contains(p.getUniqueId())){tell(p,"&eUso: /spectarstaff <jogador> ou /spectarstaff off");return true;}
                    stopSpectating(p,true);return true;
                }
                Player target=Bukkit.getPlayerExact(args[0]);
                if(target==null||target.equals(p)){tell(p,"&cJogador não encontrado ou inválido.");return true;}
                if(!spectating.containsKey(p.getUniqueId())){
                    spectating.put(p.getUniqueId(),new SpectateState(p.getGameMode(),p.getLocation(),p.isFlying()));
                    vanished.add(p.getUniqueId());p.setGameMode(GameMode.CREATIVE);p.setAllowFlight(true);p.setFlying(true);
                }
                observedArenas.put(p.getUniqueId(),bedWars.getArenaName(target));p.teleport(target.getLocation());
                refreshVisibility();tell(p,"&aVocê está invisível para jogadores e observando &f"+target.getName()+"&a. Criativo liberado. Use /spectarstaff off para sair.");return true;
            }
            case "trollar" -> {if(args.length==0)openTrollPlayers(p);else troll(p,args);return true;}
            case "invee" -> {inventory(p,args);return true;}
        }
        return false;
    }
    private void stopSpectating(Player p,boolean notify){
        if(p==null)return;SpectateState st=spectating.remove(p.getUniqueId());vanished.remove(p.getUniqueId());observedArenas.remove(p.getUniqueId());
        if(st!=null){p.setGameMode(st.mode());p.setFlying(false);p.setAllowFlight(st.mode()==GameMode.CREATIVE||st.mode()==GameMode.SPECTATOR);if(st.wasFlying()&&p.getAllowFlight())p.setFlying(true);if(st.location()!=null&&st.location().getWorld()!=null)p.teleport(st.location());}
        refreshVisibility();if(notify)tell(p,"&aModo staff encerrado.");
    }
    private void refreshVisibility(){
        List<Player> all=new ArrayList<>(Bukkit.getOnlinePlayers());
        for(Player viewer:all)for(Player subject:all){if(viewer.equals(subject))continue;
            boolean same=Objects.equals(bedWars.getArenaName(viewer),bedWars.getArenaName(subject));
            boolean visible=vanished.contains(subject.getUniqueId())?viewer.hasPermission("bweclipse.staff"):(same||viewer.hasPermission("bweclipse.staff"));
            if(visible)viewer.showPlayer(plugin,subject);else viewer.hidePlayer(plugin,subject);
        }
    }
    @EventHandler public void onJoin(PlayerJoinEvent e){Bukkit.getScheduler().runTask(plugin,this::refreshVisibility);}
    @EventHandler public void onQuit(PlayerQuitEvent e){vanished.remove(e.getPlayer().getUniqueId());spectating.remove(e.getPlayer().getUniqueId());observedArenas.remove(e.getPlayer().getUniqueId());frozen.remove(e.getPlayer().getUniqueId());inventoryEditors.values().removeIf(id->id.equals(e.getPlayer().getUniqueId()));trollPlayerMenus.remove(e.getPlayer().getUniqueId());trollActionMenus.remove(e.getPlayer().getUniqueId());Bukkit.getScheduler().runTask(plugin,this::refreshVisibility);}
    @EventHandler public void onTeleport(PlayerTeleportEvent e){Bukkit.getScheduler().runTask(plugin,this::refreshVisibility);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void onFrozenMove(PlayerMoveEvent e){
        if(!frozen.containsKey(e.getPlayer().getUniqueId())||e.getTo()==null)return;
        Location from=e.getFrom(),to=e.getTo();
        if(from.getX()!=to.getX()||from.getY()!=to.getY()||from.getZ()!=to.getZ())e.setTo(from);
    }

    private void openTrollPlayers(Player staff){
        String arena=bedWars.getArenaName(staff);
        if(arena==null)arena=observedArenas.get(staff.getUniqueId());
        if(arena==null){tell(staff,"&cEntre em uma partida ou use /spectarstaff para observar uma.");return;}
        List<Player> players=bedWars.getArenaPlayers(arena);
        if(players.isEmpty()){tell(staff,"&cNão há jogadores online nessa partida.");return;}
        int size=Math.min(54,Math.max(27,((players.size()+8)/9)*9));
        Inventory inv=Bukkit.createInventory(null,size,TROLL_PLAYERS_TITLE);
        List<UUID> ids=new ArrayList<>();
        for(int i=0;i<players.size()&&i<size;i++){
            Player target=players.get(i);ids.add(target.getUniqueId());
            ItemStack head=new ItemStack(Material.PLAYER_HEAD);SkullMeta meta=(SkullMeta)head.getItemMeta();
            meta.setOwningPlayer(target);ChatColor team=bedWars.getTeamColor(target);
            meta.setDisplayName(team+target.getName());
            meta.setLore(List.of(color("&7Time: ")+bedWars.getTeamDisplayName(target),color("&eClique para ver as trollagens")));
            head.setItemMeta(meta);inv.setItem(i,head);
        }
        trollPlayerMenus.put(staff.getUniqueId(),ids);staff.openInventory(inv);
    }
    private void openTrollActions(Player staff,Player target){
        Inventory inv=Bukkit.createInventory(null,27,TROLL_ACTIONS_TITLE);
        Material[] icons={Material.IRON_BARS,Material.SHEARS,Material.SLIME_BLOCK,Material.BLACK_DYE,Material.NAUTILUS_SHELL,Material.LIGHTNING_ROD,Material.COBWEB,Material.RABBIT_FOOT,Material.FEATHER,Material.COMPASS,Material.PAPER,Material.TNT,Material.NOTE_BLOCK,Material.ROTTEN_FLESH,Material.SPIDER_EYE,Material.WATER_BUCKET};
        String[] labels={"Prender","Soltar","Lançar","Cegar","Confundir","Raio visual","Lentidão","Super salto","Levitar","Rodopiar","Mensagem falsa","Explosão visual","Som surpresa","Fome","Escuridão","Chuva de água"};
        for(int i=0;i<TROLL_ACTIONS.size();i++){
            ItemStack item=new ItemStack(icons[i]);var meta=item.getItemMeta();meta.setDisplayName(color("&e"+labels[i]));
            meta.setLore(List.of(color("&7Alvo: &f"+target.getName()),color("&aClique para aplicar")));item.setItemMeta(meta);inv.setItem(i,item);
        }
        ItemStack info=new ItemStack(Material.NAME_TAG);var m=info.getItemMeta();m.setDisplayName(color("&bAlvo selecionado: &f"+target.getName()));info.setItemMeta(m);inv.setItem(22,info);
        trollActionMenus.put(staff.getUniqueId(),target.getUniqueId());staff.openInventory(inv);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void onTrollMenuClick(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player staff))return;
        String title=e.getView().getTitle();
        if(title.equals(TROLL_PLAYERS_TITLE)){
            e.setCancelled(true);if(e.getClickedInventory()==null||e.getClickedInventory()!=e.getView().getTopInventory())return;
            List<UUID> ids=trollPlayerMenus.get(staff.getUniqueId());int slot=e.getRawSlot();
            if(ids==null||slot<0||slot>=ids.size())return;Player target=Bukkit.getPlayer(ids.get(slot));
            if(target==null){tell(staff,"&cEsse jogador não está mais online.");openTrollPlayers(staff);return;}
            String arena=bedWars.getArenaName(target);String observed=observedArenas.get(staff.getUniqueId());
            if(!Objects.equals(arena,bedWars.getArenaName(staff))&&!Objects.equals(arena,observed)){tell(staff,"&cO jogador não pertence à partida permitida.");staff.closeInventory();return;}
            openTrollActions(staff,target);return;
        }
        if(title.equals(TROLL_ACTIONS_TITLE)){
            e.setCancelled(true);if(e.getClickedInventory()==null||e.getClickedInventory()!=e.getView().getTopInventory())return;
            int slot=e.getRawSlot();if(slot<0||slot>=TROLL_ACTIONS.size())return;
            UUID targetId=trollActionMenus.get(staff.getUniqueId());Player target=targetId==null?null:Bukkit.getPlayer(targetId);
            if(target==null){tell(staff,"&cO jogador não está mais online.");staff.closeInventory();return;}
            troll(staff,new String[]{target.getName(),TROLL_ACTIONS.get(slot)});staff.closeInventory();
        }
    }

    private void troll(Player staff,String[] args){
        if(args.length<2){tell(staff,"&eUso: /trollar <jogador> <prender|soltar|lancar|cegar|confundir|raio>");return;}
        Player target=Bukkit.getPlayerExact(args[0]);if(target==null){tell(staff,"&cJogador não encontrado.");return;}
        String sa=bedWars.getArenaName(staff),ta=bedWars.getArenaName(target);
        String observed=observedArenas.get(staff.getUniqueId());
        boolean observing=spectating.containsKey(staff.getUniqueId())&&Objects.equals(observed,ta);
        if(!((sa!=null&&Objects.equals(sa,ta))||observing)){tell(staff,"&cVocê só pode trollar jogadores da partida em que está ou que está observando.");return;}
        switch(args[1].toLowerCase(Locale.ROOT)){
            case "prender" -> {if(!frozen.containsKey(target.getUniqueId()))frozen.put(target.getUniqueId(),new float[]{target.getWalkSpeed(),target.getFlySpeed()});target.setWalkSpeed(0f);target.setFlySpeed(0f);tell(staff,"&a"+target.getName()+" foi preso. Use soltar para liberar.");tell(target,"&cVocê foi preso por um membro da staff.");}
            case "soltar" -> {unfreeze(target);tell(staff,"&a"+target.getName()+" foi solto.");tell(target,"&aVocê foi solto.");}
            case "lancar" -> {target.setVelocity(new Vector(0,1.7,0));tell(staff,"&aVocê lançou "+target.getName()+" para o alto.");}
            case "cegar" -> {target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS,120,0));tell(staff,"&aCegueira aplicada em "+target.getName()+".");}
            case "confundir" -> {target.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA,160,0));tell(staff,"&aConfusão aplicada em "+target.getName()+".");}
            case "raio" -> {target.getWorld().strikeLightningEffect(target.getLocation());tell(staff,"&aRaio visual em "+target.getName()+" (sem dano).");}
            case "lentidao" -> {target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,160,3));tell(staff,"&aLentidão aplicada.");}
            case "salto" -> {target.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST,160,4));tell(staff,"&aSuper salto aplicado.");}
            case "levitar" -> {target.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION,50,1));tell(staff,"&aLevitação aplicada.");}
            case "rodopiar" -> {target.setVelocity(new Vector(1.2,0.35,1.2));tell(staff,"&aJogador lançado de lado.");}
            case "mensagem" -> {target.sendTitle(color("&cOPA!"),color("&eA staff está de olho em você."),5,35,10);target.sendMessage(color("&8[&cSTAFF&8] &eVocê recebeu uma trollagem."));tell(staff,"&aMensagem enviada.");}
            case "explosao" -> {target.getWorld().createExplosion(target.getLocation(),2.0f,false,false);tell(staff,"&aExplosão visual sem dano ou blocos.");}
            case "som" -> {target.playSound(target.getLocation(),Sound.ENTITY_WARDEN_ROAR,1.0f,1.5f);tell(staff,"&aSom surpresa reproduzido.");}
            case "fome" -> {target.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER,160,2));tell(staff,"&aFome aplicada.");}
            case "escuridao" -> {target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS,100,0));tell(staff,"&aEscuridão aplicada.");}
            case "chuva" -> {Location at=target.getLocation();for(int i=0;i<24;i++){double x=(Math.random()-0.5)*3,z=(Math.random()-0.5)*3;at.getWorld().spawnParticle(Particle.SPLASH,at.clone().add(x,1.8,z),3,0.1,0.1,0.1,0.02);}target.playSound(at,Sound.WEATHER_RAIN,0.8f,1.2f);tell(staff,"&aChuva de água visual aplicada.");}
            default -> tell(staff,"&cAção inválida. Abra /trollar para ver o menu.");
        }
    }
    private void unfreeze(Player p){if(p==null)return;float[] a=frozen.remove(p.getUniqueId());if(a!=null){p.setWalkSpeed(a[0]);p.setFlySpeed(a[1]);}p.setFreezeTicks(0);}

    private void inventory(Player staff,String[] args){
        if(args.length<1){tell(staff,"&eUso: /invee <jogador>");return;}Player target=Bukkit.getPlayerExact(args[0]);if(target==null){tell(staff,"&cJogador não encontrado.");return;}
        Inventory inv=Bukkit.createInventory(null,54,INV_PREFIX+target.getName());PlayerInventory src=target.getInventory();
        for(int i=0;i<36;i++)inv.setItem(i,copy(src.getItem(i)));
        inv.setItem(45,copy(src.getBoots()));inv.setItem(46,copy(src.getLeggings()));inv.setItem(47,copy(src.getChestplate()));inv.setItem(48,copy(src.getHelmet()));inv.setItem(49,copy(src.getItemInOffHand()));
        ItemStack info=new ItemStack(Material.PAPER);var meta=info.getItemMeta();meta.setDisplayName(color("&eEditando: &f"+target.getName()));meta.setLore(List.of(color("&7Slots 1-36: inventário/hotbar"),color("&7Slots 46-50: botas, calças, peitoral, capacete e offhand"),color("&cAlterações aplicadas ao fechar")));info.setItemMeta(meta);inv.setItem(53,info);
        inventoryEditors.put(staff.getUniqueId(),target.getUniqueId());staff.openInventory(inv);
    }
    private ItemStack copy(ItemStack i){return i==null?null:i.clone();}
    @EventHandler(priority=EventPriority.HIGHEST) public void onInventoryClose(InventoryCloseEvent e){
        if(!(e.getPlayer() instanceof Player staff))return;
        if(e.getView().getTitle().equals(TROLL_PLAYERS_TITLE))trollPlayerMenus.remove(staff.getUniqueId());
        if(e.getView().getTitle().equals(TROLL_ACTIONS_TITLE))trollActionMenus.remove(staff.getUniqueId());
        if(!e.getView().getTitle().startsWith(INV_PREFIX))return;
        UUID id=inventoryEditors.remove(staff.getUniqueId());if(id==null)return;Player target=Bukkit.getPlayer(id);if(target==null){tell(staff,"&cO jogador saiu; alterações não aplicadas.");return;}
        Inventory inv=e.getInventory();PlayerInventory dest=target.getInventory();for(int i=0;i<36;i++)dest.setItem(i,copy(inv.getItem(i)));
        dest.setBoots(copy(inv.getItem(45)));dest.setLeggings(copy(inv.getItem(46)));dest.setChestplate(copy(inv.getItem(47)));dest.setHelmet(copy(inv.getItem(48)));dest.setItemInOffHand(copy(inv.getItem(49)));target.updateInventory();tell(staff,"&aInventário de "+target.getName()+" atualizado.");
    }
    @Override public List<String> onTabComplete(CommandSender s,Command c,String a,String[] args){
        if(!s.hasPermission("bweclipse.staff")||args.length==0)return List.of();
        List<String> options=new ArrayList<>();String name=c.getName().toLowerCase(Locale.ROOT);
        if(args.length==1){
            if(name.equals("spectarstaff")){options.add("off");for(Player p:Bukkit.getOnlinePlayers())options.add(p.getName());}
            else if(name.equals("trollar")||name.equals("invee")){for(Player p:Bukkit.getOnlinePlayers())options.add(p.getName());}
        }else if(args.length==2&&name.equals("trollar"))options.addAll(TROLL_ACTIONS);
        String prefix=args[args.length-1].toLowerCase(Locale.ROOT);
        return options.stream().filter(v->v.toLowerCase(Locale.ROOT).startsWith(prefix)).sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }
}
