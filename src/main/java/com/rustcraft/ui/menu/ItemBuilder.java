package com.rustcraft.ui.menu;

import com.rustcraft.ui.BlockVisualService;
import com.rustcraft.ui.Theme;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Fluent builder for GUI and special ItemStacks using Adventure MiniMessage
 * with automatic non-italic styling and Rust palette support.
 */
public final class ItemBuilder {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Material[] CLAN_BANNERS = {
            Material.RED_BANNER, Material.ORANGE_BANNER, Material.YELLOW_BANNER,
            Material.LIME_BANNER, Material.GREEN_BANNER, Material.CYAN_BANNER,
            Material.LIGHT_BLUE_BANNER, Material.BLUE_BANNER, Material.PURPLE_BANNER,
            Material.MAGENTA_BANNER, Material.PINK_BANNER
    };

    private final ItemStack stack;
    private final ItemMeta meta;

    private ItemBuilder(ItemStack stack) {
        this.stack = stack;
        this.meta = stack.getItemMeta();
    }

    public static ItemBuilder of(Material material) {
        return new ItemBuilder(new ItemStack(material == null ? Material.STONE : material, 1));
    }

    public static ItemBuilder pane(Material material) {
        return of(material).name("<gray> </gray>").hideAll();
    }

    public static ItemBuilder clanBanner(String tag) {
        int rgb = Theme.clanColorRgb(tag);
        int idx = Math.floorMod(rgb, CLAN_BANNERS.length);
        return of(CLAN_BANNERS[idx]).hideAll();
    }

    public static ItemBuilder playerHead(UUID uuid, String playerName) {
        ItemBuilder builder = of(Material.PLAYER_HEAD);
        if (builder.meta instanceof SkullMeta skullMeta) {
            if (uuid != null) {
                OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
                skullMeta.setOwningPlayer(offline);
            }
        }
        return builder;
    }

    public ItemBuilder amount(int amount) {
        stack.setAmount(Math.max(1, Math.min(64, amount)));
        return this;
    }

    public ItemBuilder name(String miniMessage) {
        if (meta != null && miniMessage != null) {
            Component comp = MM.deserialize(miniMessage, Theme.paletteResolver())
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
            meta.displayName(comp);
        }
        return this;
    }

    public ItemBuilder nameComponent(Component component) {
        if (meta != null && component != null) {
            meta.displayName(component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        return this;
    }

    public ItemBuilder lore(String... miniLines) {
        if (meta != null && miniLines != null) {
            List<Component> lines = new ArrayList<>(miniLines.length);
            for (String line : miniLines) {
                lines.add(MM.deserialize(line == null ? "" : line, Theme.paletteResolver())
                        .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            }
            meta.lore(lines);
        }
        return this;
    }

    public ItemBuilder lore(List<String> miniLines) {
        if (miniLines == null) return this;
        return lore(miniLines.toArray(new String[0]));
    }

    public ItemBuilder addLore(String miniLine) {
        if (meta != null && miniLine != null) {
            List<Component> current = meta.lore();
            List<Component> next = (current == null) ? new ArrayList<>() : new ArrayList<>(current);
            next.add(MM.deserialize(miniLine, Theme.paletteResolver())
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(next);
        }
        return this;
    }

    public ItemBuilder glow(boolean enabled) {
        if (meta != null && enabled) {
            meta.setEnchantmentGlintOverride(true);
        }
        return this;
    }

    public ItemBuilder hideAll() {
        if (meta != null) {
            meta.addItemFlags(
                    ItemFlag.HIDE_ATTRIBUTES,
                    ItemFlag.HIDE_ENCHANTS,
                    ItemFlag.HIDE_ADDITIONAL_TOOLTIP,
                    ItemFlag.HIDE_DYE
            );
        }
        return this;
    }

    public ItemBuilder customModelData(Integer modelData) {
        if (meta != null && modelData != null) {
            BlockVisualService.applyCustomModelData(meta, modelData);
        }
        return this;
    }

    public ItemStack build() {
        if (meta != null) {
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public static DyeColor dyeForClan(String tag) {
        int rgb = Theme.clanColorRgb(tag);
        DyeColor[] vibrant = {
                DyeColor.RED, DyeColor.ORANGE, DyeColor.YELLOW, DyeColor.LIME,
                DyeColor.GREEN, DyeColor.CYAN, DyeColor.LIGHT_BLUE, DyeColor.BLUE,
                DyeColor.PURPLE, DyeColor.MAGENTA, DyeColor.PINK
        };
        return vibrant[Math.floorMod(rgb, vibrant.length)];
    }
}
