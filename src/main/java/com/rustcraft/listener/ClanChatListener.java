package com.rustcraft.listener;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanMember;
import com.rustcraft.service.ClanService;
import com.rustcraft.service.ConfigService;
import com.rustcraft.service.LocalizationService;
import com.rustcraft.ui.Theme;
import com.rustcraft.ui.menu.ChatPromptManager;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

public class ClanChatListener implements Listener {
    private final ClanService clanService;
    private final ConfigService configService;
    private final LocalizationService localizationService;
    private ChatPromptManager chatPromptManager;

    public ClanChatListener(ClanService clanService, ConfigService configService, LocalizationService localizationService) {
        this.clanService = clanService;
        this.configService = configService;
        this.localizationService = localizationService;
    }

    public void setChatPromptManager(ChatPromptManager chatPromptManager) {
        this.chatPromptManager = chatPromptManager;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAsyncChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        String rawMsg = PlainTextComponentSerializer.plainText().serialize(event.message());

        // Intercept pending GUI chat prompts (e.g., custom deposit/withdraw/disband)
        if (chatPromptManager != null && chatPromptManager.handleChatInput(player, rawMsg)) {
            event.setCancelled(true);
            return;
        }

        Clan clan = clanService.getClanByPlayer(player.getUniqueId());
        if (clan == null) {
            return;
        }

        // Clan Chat Mode (thread-safe via Adventure viewers & renderer)
        if (clanService.isClanChatActive(player.getUniqueId())) {
            event.setCancelled(true);
            sendClanChatMessage(clan, player, rawMsg);
            return;
        }

        // Global Chat with Clan Tag prepended (supports both MiniMessage and legacy '&')
        Component formatted = formatChatLine(
                configService.getChatFormatGlobal(),
                clan,
                "",
                player.getName(),
                rawMsg
        );
        event.renderer((source, sourceDisplayName, message, viewer) -> formatted);
    }

    /**
     * Thread-safe clan chat delivery: iterates over CopyOnWrite online players collection
     * and dispatches Adventure Component packets without touching non-thread-safe Bukkit world state.
     */
    public void sendClanChatMessage(Clan clan, Player sender, String message) {
        ClanMember member = clan.getMember(sender.getUniqueId());
        String roleStr = (member != null) ? clan.getMemberRoleDisplayName(member) : "Member";

        Component component = formatChatLine(
                configService.getChatFormatClan(),
                clan,
                roleStr,
                sender.getName(),
                message
        );

        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            if (clan.isMember(onlinePlayer.getUniqueId())) {
                onlinePlayer.sendMessage(component);
            }
        }
    }

    private Component formatChatLine(String template, Clan clan, String role, String playerName, String message) {
        if (LocalizationService.containsLegacyCodes(template)) {
            String legacy = template
                    .replace("{CLAN_TAG}", clan.getTag())
                    .replace("{CLAN_NAME}", clan.getName())
                    .replace("{ROLE}", role)
                    .replace("{PLAYER}", playerName);
            int msgIdx = legacy.indexOf("{MESSAGE}");
            if (msgIdx >= 0) {
                Component before = LegacyComponentSerializer.legacyAmpersand().deserialize(legacy.substring(0, msgIdx));
                Component after = LegacyComponentSerializer.legacyAmpersand().deserialize(legacy.substring(msgIdx + "{MESSAGE}".length()));
                return Component.empty().append(before).append(Component.text(message)).append(after);
            }
            return LegacyComponentSerializer.legacyAmpersand().deserialize(legacy);
        }

        String clanColor = Theme.clanColorHex(clan.getTag());
        String prepared = template
                .replace("{CLAN_COLOR}", clanColor)
                .replace("{CLAN_TAG}", "<clan_tag>")
                .replace("{CLAN_NAME}", "<clan_name>")
                .replace("{ROLE}", "<role>")
                .replace("{PLAYER}", "<player>")
                .replace("{MESSAGE}", "<message>");

        return localizationService.parse(prepared,
                Placeholder.unparsed("clan_tag", clan.getTag()),
                Placeholder.unparsed("clan_name", clan.getName()),
                Placeholder.unparsed("role", role),
                Placeholder.unparsed("player", playerName),
                Placeholder.unparsed("message", message));
    }
}
