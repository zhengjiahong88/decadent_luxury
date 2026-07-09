package com.quarantenn.decadent_luxury.inn;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public class InnMod {
    public static final String MOD_ID = "decadent_luxury";

    public static final EntityType<InnStaffEntity> INN_STAFF = Registry.register(
            Registries.ENTITY_TYPE,
            id("inn_staff"),
            FabricEntityTypeBuilder.create(SpawnGroup.MISC, InnStaffEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6F, 1.95F))
                    .trackable(8, 3)
                    .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("inn_staff")))
    );

    public static final EntityType<InnGuestEntity> INN_GUEST = Registry.register(
            Registries.ENTITY_TYPE,
            id("inn_guest"),
            FabricEntityTypeBuilder.create(SpawnGroup.MISC, InnGuestEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6F, 1.95F))
                    .trackable(8, 3)
                    .build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("inn_guest")))
    );

    public static void initialize() {
        FabricDefaultAttributeRegistry.register(INN_STAFF, createStaffAttributes());
        FabricDefaultAttributeRegistry.register(INN_GUEST, createGuestAttributes());
        InnCommands.register();
        InnOwnerGuiNetworking.registerServer();
        InnBalanceNetworking.registerServer();
        InnRoomSetupInput.register();
        InnBookingInput.register();
        InnRecommendationInput.register();
        ServerTickEvents.END_WORLD_TICK.register(InnPayrollService::tick);
        ServerTickEvents.END_WORLD_TICK.register(InnStayManager::tick);
        ServerTickEvents.END_WORLD_TICK.register(InnGuestManager::tick);
        ServerTickEvents.END_WORLD_TICK.register(InnBalanceNetworking::tick);
        ServerTickEvents.END_WORLD_TICK.register(SettingHammerPathParticles::tick);
    }

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    private static DefaultAttributeContainer.Builder createStaffAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 20.0D)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.45D)
                .add(EntityAttributes.FOLLOW_RANGE, 24.0D)
                .add(EntityAttributes.WAYPOINT_TRANSMIT_RANGE, 0.0D)
                .add(EntityAttributes.WAYPOINT_RECEIVE_RANGE, 0.0D);
    }

    private static DefaultAttributeContainer.Builder createGuestAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.MAX_HEALTH, 20.0D)
                .add(EntityAttributes.MOVEMENT_SPEED, 0.35D)
                .add(EntityAttributes.FOLLOW_RANGE, 24.0D)
                .add(EntityAttributes.WAYPOINT_TRANSMIT_RANGE, 0.0D)
                .add(EntityAttributes.WAYPOINT_RECEIVE_RANGE, 0.0D);
    }
}
