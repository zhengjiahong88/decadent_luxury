package com.quarantenn.decadent_luxury.inn;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

import java.util.Locale;
import java.util.Optional;

public enum InnServiceMenu {
    BREAD("bread", Items.BREAD, 2),
    BAKED_POTATO("baked_potato", Items.BAKED_POTATO, 2),
    COOKED_BEEF("cooked_beef", Items.COOKED_BEEF, 4),
    HONEY_BOTTLE("honey_bottle", Items.HONEY_BOTTLE, 3);

    private final String id;
    private final Item item;
    private final int price;

    InnServiceMenu(String id, Item item, int price) {
        this.id = id;
        this.item = item;
        this.price = price;
    }

    public String getId() {
        return id;
    }

    public Item getItem() {
        return item;
    }

    public int getPrice() {
        return price;
    }

    public static Optional<InnServiceMenu> byId(String id) {
        String normalized = id.toLowerCase(Locale.ROOT);
        for (InnServiceMenu menuItem : values()) {
            if (menuItem.id.equals(normalized)) {
                return Optional.of(menuItem);
            }
        }
        return Optional.empty();
    }

    public static String describe() {
        return "bread=2, baked_potato=2, cooked_beef=4, honey_bottle=3";
    }
}
