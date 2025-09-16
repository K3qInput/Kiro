package me.kiro.kiroguard.listeners;

import me.kiro.kiroguard.KiroGuard;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.UUID;

public class FreezeListener implements Listener {
    private final KiroGuard plugin;
    
    public FreezeListener(KiroGuard plugin) { 
        this.plugin = plugin; 
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID playerUuid = player.getUniqueId();
        
        // Handle potential freeze evasion
        plugin.getFreezeManager().handlePlayerDisconnect(playerUuid, player.getName());
    }
    
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        UUID playerUuid = player.getUniqueId();
        
        if (plugin.getFreezeManager().isFrozen(playerUuid)) {
            String command = event.getMessage().toLowerCase();
            
            // Allow certain commands while frozen
            String[] allowedCommands = {
                "/msg", "/message", "/tell", "/r", "/reply", "/helpop"
            };
            
            boolean isAllowed = false;
            for (String allowed : allowedCommands) {
                if (command.startsWith(allowed + " ") || command.equals(allowed)) {
                    isAllowed = true;
                    break;
                }
            }
            
            if (!isAllowed) {
                event.setCancelled(true);
                player.sendMessage("§c§l[FREEZE] §cYou cannot use commands while frozen!");
                player.sendMessage("§c§l[FREEZE] §cPlease wait for a staff member to assist you.");
            }
        }
    }
    
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        UUID playerUuid = player.getUniqueId();
        
        if (plugin.getFreezeManager().isFrozen(playerUuid)) {
            event.setCancelled(true);
            player.sendMessage("§c§l[FREEZE] §cYou cannot interact with items while frozen!");
        }
    }
    
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        UUID playerUuid = player.getUniqueId();
        
        if (plugin.getFreezeManager().isFrozen(playerUuid)) {
            event.setCancelled(true);
            player.sendMessage("§c§l[FREEZE] §cYou cannot drop items while frozen!");
        }
    }
    
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) 
    public void onEntityPickupItem(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        
        Player player = (Player) event.getEntity();
        UUID playerUuid = player.getUniqueId();
        
        if (plugin.getFreezeManager().isFrozen(playerUuid)) {
            event.setCancelled(true);
        }
    }
    
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        UUID playerUuid = player.getUniqueId();
        
        if (plugin.getFreezeManager().isFrozen(playerUuid)) {
            event.setCancelled(true);
            player.sendMessage("§c§l[FREEZE] §cYou cannot break blocks while frozen!");
        }
    }
    
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        UUID playerUuid = player.getUniqueId();
        
        if (plugin.getFreezeManager().isFrozen(playerUuid)) {
            event.setCancelled(true);
            player.sendMessage("§c§l[FREEZE] §cYou cannot place blocks while frozen!");
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        UUID playerUuid = player.getUniqueId();
        
        if (plugin.getFreezeManager().isFrozen(playerUuid)) {
            // Allow chat but add frozen prefix and limit audience to staff
            event.getRecipients().removeIf(recipient -> 
                !recipient.hasPermission("kiroguard.notify"));
            
            // Add frozen prefix to message
            String originalFormat = event.getFormat();
            event.setFormat("§c[FROZEN] " + originalFormat);
            
            // Notify player their chat is limited
            if (event.getRecipients().size() > 1) { // More than just the sender
                player.sendMessage("§c§l[FREEZE] §cYour message is only visible to staff members.");
            } else {
                event.setCancelled(true);
                player.sendMessage("§c§l[FREEZE] §cNo staff members are online to see your message.");
                player.sendMessage("§c§l[FREEZE] §cPlease wait for a staff member to come online.");
            }
        }
    }
}
