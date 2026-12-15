package pia.usershop.core;

import java.util.Locale;

/** 검색 분류. 커스텀 아이템은 ID 의 분류(food:, farm:)로, 바닐라 아이템은 종류로 나눈다. */
public enum Category {
    FOOD("요리"),
    FARM("농작물"),
    MINERAL("광물"),
    BLOCK("블록"),
    GEAR("도구·장비"),
    ETC("기타");

    private static final String[] MINERAL_WORDS = {"ore", "ingot", "raw_", "nugget", "diamond", "emerald",
            "coal", "lapis", "redstone", "quartz", "amethyst", "netherite", "copper", "iron", "gold"};

    private final String label;

    Category(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /**
     * @param itemKey       아이템 ID (예: food:tomato_soup, minecraft:iron_ingot)
     * @param isBlock       설치할 수 있는 블록인지
     * @param hasDurability 내구도가 있는 도구·장비인지
     */
    public static Category of(String itemKey, boolean isBlock, boolean hasDurability) {
        String key = itemKey.toLowerCase(Locale.ROOT);
        if (key.startsWith("food:")) {
            return FOOD;
        }
        if (key.startsWith("farm:")) {
            return FARM;
        }
        if (!key.startsWith("minecraft:")) {
            return ETC;
        }
        if (hasDurability) {
            return GEAR;
        }
        String name = key.substring("minecraft:".length());
        for (String word : MINERAL_WORDS) {
            if (name.contains(word)) {
                return MINERAL;
            }
        }
        return isBlock ? BLOCK : ETC;
    }

    public static Category parse(String name) {
        try {
            return valueOf(name);
        } catch (IllegalArgumentException ex) {
            return ETC;
        }
    }
}
