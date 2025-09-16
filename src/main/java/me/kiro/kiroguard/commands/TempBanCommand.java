package me.kiro.kiroguard.commands;

import me.kiro.kiroguard.KiroGuard;
import me.kiro.kiroguard.models.Ban;
import me.kiro.kiroguard.utils.Logger;
import me.kiro.kiroguard.utils.TimeUtils;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class TempBanCommand extends BaseCommand {
    
    public TempBanCommand(KiroGuard plugin) { 
        super(plugin, "tempban"); 
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Check permission
        if (!sender.hasPermission("kiroguard.tempban")) {
            sender.sendMessage("§cYou don't have permission to use this command.");
            return true;
        }
        
        // Check arguments - minimum: /tempban <player> <duration> <reason>
        if (args.length < 3) {
            sender.sendMessage("§cUsage: /tempban <player> <duration> <reason> [-s] [-t template] [--ip]");
            sender.sendMessage("§cDuration examples: 1h, 30m, 2d, 1w");
            return true;
        }
        
        String targetPlayerName = args[0];
        String duration = args[1];
        
        // Validate duration format
        if (!TimeUtils.isValidDuration(duration)) {
            sender.sendMessage("§cInvalid duration format. Use examples: 1d, 2h, 30m, 1w");
            return true;
        }
        
        // Parse arguments and flags
        List<String> reasonParts = new ArrayList<>();
        boolean silentFlag = false;
        String templateFlag = null;
        boolean ipBanFlag = false;
        
        for (int i = 2; i < args.length; i++) {
            String arg = args[i];
            
            switch (arg) {
                case "-s" -> silentFlag = true;
                case "--ip" -> ipBanFlag = true;
                case "-t" -> {
                    if (i + 1 < args.length) {
                        templateFlag = args[++i];
                    } else {
                        sender.sendMessage("§cTemplate flag requires a value.");
                        return true;
                    }
                }
                default -> reasonParts.add(arg);
            }
        }
        
        // Validate reason
        if (reasonParts.isEmpty()) {
            sender.sendMessage("§cYou must provide a reason for the temporary ban.");
            return true;
        }
        
        String reason = String.join(" ", reasonParts);
        
        // Validate reason length from config
        int minReasonLength = plugin.getConfig().getInt("punishment.reasons.min_reason_length", 5);
        int maxReasonLength = plugin.getConfig().getInt("punishment.reasons.max_reason_length", 200);
        
        if (reason.length() < minReasonLength) {
            sender.sendMessage("§cReason must be at least " + minReasonLength + " characters long.");
            return true;
        }
        
        if (reason.length() > maxReasonLength) {
            sender.sendMessage("§cReason cannot exceed " + maxReasonLength + " characters.");
            return true;
        }
        
        // Parse expiration time
        LocalDateTime expiresAt = TimeUtils.parseDuration(duration);
        
        // Make final copies for lambda usage
        final boolean silent = silentFlag;
        final String template = templateFlag;
        final boolean ipBan = ipBanFlag;
        
        // Resolve target player
        OfflinePlayer targetPlayer = Bukkit.getOfflinePlayer(targetPlayerName);
        UUID targetUuid = targetPlayer.getUniqueId();
        String actualPlayerName = targetPlayer.getName() != null ? targetPlayer.getName() : targetPlayerName;
        
        // Check if player exists
        if (!targetPlayer.hasPlayedBefore() && !targetPlayer.isOnline()) {
            sender.sendMessage("§cPlayer '" + targetPlayerName + "' has never joined this server.");
            return true;
        }
        
        // Check if sender is trying to ban themselves
        if (sender instanceof Player && ((Player) sender).getUniqueId().equals(targetUuid)) {
            sender.sendMessage("§cYou cannot ban yourself!");
            return true;
        }
        
        // Check if target has bypass permission
        if (targetPlayer.isOnline()) {
            Player onlineTarget = targetPlayer.getPlayer();
            if (onlineTarget.hasPermission("kiroguard.bypass")) {
                // Check if staff can override bypass
                if (!(sender instanceof Player) || !((Player) sender).hasPermission("kiroguard.bypass.override")) {
                    sender.sendMessage("§cYou cannot ban " + actualPlayerName + " - they have bypass permission.");
                    return true;
                }
            }
        }
        
        // Check for existing active ban
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                CompletableFuture<Ban> banCheckFuture = plugin.getPunishmentManager().getActiveBan(targetUuid);
                Ban existingBan = banCheckFuture.get();
                if (existingBan != null) {
                    Bukkit.getScheduler().runTask(plugin, () -> 
                        sender.sendMessage("§c" + actualPlayerName + " is already banned!"));
                    return;
                }
                
                // Get staff UUID if sender is player
                UUID staffUuid = sender instanceof Player ? ((Player) sender).getUniqueId() : null;
                
                // Delegate to PunishmentManager
                CompletableFuture<Ban> banFuture = plugin.getPunishmentManager().banPlayer(
                    actualPlayerName, targetUuid, sender.getName(), staffUuid, 
                    reason, expiresAt, silent, template, ipBan
                );
                
                banFuture.thenAccept(ban -> {
                    if (ban != null) {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            // Kick player if online
                            if (targetPlayer.isOnline()) {
                                Player onlinePlayer = targetPlayer.getPlayer();
                                onlinePlayer.kickPlayer(generateBanMessage(ban));
                            }
                            
                            // Send confirmation to staff
                            String remainingTime = TimeUtils.getHumanReadableDuration(LocalDateTime.now(), expiresAt);
                            String staffMessage = "§a✓ " + actualPlayerName + " has been temporarily banned for " + remainingTime + ".";
                            
                            if (!silent) {
                                // Broadcast to all staff
                                Bukkit.getOnlinePlayers().stream()
                                    .filter(p -> p.hasPermission("kiroguard.notify"))
                                    .forEach(p -> p.sendMessage(staffMessage));
                                    
                                // Console notification
                                Logger.info("[STAFF NOTIFY] " + staffMessage);
                            } else {
                                // Only send to command sender
                                sender.sendMessage(staffMessage);
                            }
                        });
                    } else {
                        Bukkit.getScheduler().runTask(plugin, () -> 
                            sender.sendMessage("§cFailed to ban player. Check console for errors.")
                        );
                    }
                }).exceptionally(ex -> {
                    Logger.severe("Error creating temporary ban: " + ex.getMessage());
                    ex.printStackTrace();
                    
                    Bukkit.getScheduler().runTask(plugin, () -> 
                        sender.sendMessage("§cFailed to ban player. Check console for errors.")
                    );
                    return null;
                });
                
            } catch (Exception e) {
                Logger.severe("Error checking existing ban: " + e.getMessage());
                e.printStackTrace();
                
                Bukkit.getScheduler().runTask(plugin, () -> 
                    sender.sendMessage("§cFailed to ban player. Check console for errors.")
                );
            }
        });
        
        return true;
    }
    
    private String generateBanMessage(Ban ban) {
        StringBuilder message = new StringBuilder();
        message.append("§c§lYou have been temporarily banned from this server!\n\n");
        message.append("§7Reason: §f").append(ban.getReason()).append("\n");
        message.append("§7Banned by: §f").append(ban.getStaffName()).append("\n");
        message.append("§7Duration: §f").append(TimeUtils.getHumanReadableDuration(LocalDateTime.now(), ban.getExpiresAt())).append("\n");
        message.append("§7Expires: §f").append(TimeUtils.formatDateTime(ban.getExpiresAt())).append("\n");
        message.append("§7Ban ID: §f").append(ban.getId().toString().substring(0, 8)).append("\n");
        
        String appealUrl = plugin.getConfig().getString("appeal_system.url");
        if (appealUrl != null && !appealUrl.isEmpty()) {
            message.append("\n§7Appeal at: §f").append(appealUrl);
        }
        
        return message.toString();
    }
}
