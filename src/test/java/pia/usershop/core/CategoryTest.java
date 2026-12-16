package pia.usershop.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CategoryTest {

    @Test
    void customItemsUseTheirIdCategory() {
        assertEquals(Category.FOOD, Category.of("food:tomato_soup", false, false));
        assertEquals(Category.FARM, Category.of("farm:tomato", false, false));
        assertEquals(Category.ETC, Category.of("shop:stall_permit", false, false));
    }

    @Test
    void vanillaItemsUseTheirKind() {
        assertEquals(Category.MINERAL, Category.of("minecraft:iron_ingot", false, false));
        assertEquals(Category.MINERAL, Category.of("minecraft:diamond_ore", true, false));
        assertEquals(Category.GEAR, Category.of("minecraft:diamond_pickaxe", false, true));
        assertEquals(Category.BLOCK, Category.of("minecraft:oak_planks", true, false));
        assertEquals(Category.ETC, Category.of("minecraft:stick", false, false));
    }
}
