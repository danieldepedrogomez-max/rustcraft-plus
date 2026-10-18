package com.rustcraft.listener;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.service.ClanService;
import com.rustcraft.service.ConfigService;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

public class ClanChatListener implements Listener {
    private final ClanService clanService;
    private final ConfigService configService;

    public ClanChatListener(ClanService clanService, ConfigService configService) {
        this.clanService = clanService;
        this.configService = configService;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAsyncChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Clan clan = clanService.getClanByPlayer(player.getUniqueId());

        String rawMsg = PlainTextComponentSerializer.plainText().serialize(event.message());

        // Clan Chat Mode
        if (clan != null && clanService.isClanChatActive(player.getUniqueId())) {
            event.setCancelled(true);
            sendClanChatMessage(clan, player, rawMsg);
            return;
        }

        // Global Chat with Clan Tag prepended
        if (clan != null) {
            String format = configService.getChatFormatGlobal()
                    .replace("{CLAN_TAG}", clan.getTag())
                    .replace("{CLAN_NAME}", clan.getName())
                    .replace("{PLAYER}", player.getName())
                    .replace("{MESSAGE}", rawMsg);
            Component formatted = LegacyComponentSerializer.legacyAmpersand().deserialize(format);
            event.renderer((source, sourceDisplayName, message, viewer) -> formatted);
        }
    }

    public void sendClanChatMessage(Clan clan, Player sender, String message) {
        ClanMember member = clan.getMember(sender.getUniqueId());
        String roleStr = (member != null) ? member.getRole().getDisplayName() : "Member";

        String formattedStr = configService.getChatFormatClan()
                .replace("{CLAN_TAG}", clan.getTag())
                .replace("{CLAN_NAME}", clan.getName())
                .replace("{ROLE}", roleStr)
                .replace("{PLAYER}", sender.getName())
                .replace("{MESSAGE}", message);

        Component component = LegacyComponentSerializer.legacyAmpersand().deserialize(formattedStr);

        for (ClanMember m : clan.getMembers().values()) {
            Player p = Bukkit.getPlayer(m.getUniqueId());
            if (p != null && p.isOnline()) {
                p.sendMessage(component);
            }
        }
    }
}
