package pia.usershop;

import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import pia.usershop.core.ShopRules;

import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/** config.yml 을 읽은 값. */
public record ShopSettings(ShopRules rules, Material stallBlock, Material permitMaterial, int minPlaytimeMinutes,
                           long retentionMillis, Set<String> bannedItems) {

    public static ShopSettings load(FileConfiguration config, Logger log) {
        ShopRules rules = new ShopRules(
                Math.max(0, config.getInt("stall.island-limit", 2)),
                clamp(config.getInt("stall.listing-slots", 9), 1, 45),
                Math.max(1, config.getInt("stall.max-stock", 1728)),
                Math.max(1, config.getLong("price.min", 1)),
                Math.max(1, config.getLong("price.max", 1_000_000_000L)),
                clamp(config.getInt("price.fee-permille", 50), 0, 1000),
                Math.max(0, config.getLong("plaza.rent", 10_000)),
                Math.max(1, config.getLong("plaza.rent-days", 7)) * ShopRules.DAY,
                Math.max(1, config.getLong("plaza.max-rent-days", 14)) * ShopRules.DAY,
                Math.max(1, config.getLong("search.average-days", 7)) * ShopRules.DAY);
        return new ShopSettings(rules,
                material(config.getString("stall.block"), Material.FLETCHING_TABLE, true, log),
                material(config.getString("stall.permit-material"), Material.PAPER, false, log),
                Math.max(0, config.getInt("stall.min-playtime-minutes", 60)),
                Math.max(1, config.getLong("log.retention-days", 90)) * ShopRules.DAY,
                config.getStringList("banned-items").stream()
                        .map(s -> s.toLowerCase(Locale.ROOT).strip())
                        .collect(Collectors.toUnmodifiableSet()));
    }

    private static Material material(String name, Material fallback, boolean block, Logger log) {
        Material m = name == null ? null : Material.matchMaterial(name);
        if (m == null || (block ? !m.isBlock() : !m.isItem())) {
            log.warning("설정의 재료 이름이 잘못되어 " + fallback + " 을 씁니다: " + name);
            return fallback;
        }
        return m;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
