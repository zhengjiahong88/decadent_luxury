package com.quarantenn.decadent_luxury;

import com.quarantenn.decadent_luxury.inn.InnMod;
import net.fabricmc.api.ModInitializer;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public class DecadentLuxury implements ModInitializer {

    public static final String MOD_ID = "decadent_luxury";

    public static final Item SETTING_HAMMER = registerSettingHammer("setting_hammer");

    private static Item registerSettingHammer(String name) {
        Identifier id = Identifier.of(MOD_ID, name);
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id);

        return Registry.register(Registries.ITEM, key, new SettingHammerItem(new Item.Settings().registryKey(key).maxCount(1)));
    }

    @Override
    public void onInitialize() {
        InnMod.initialize();
    }
}
