package net.throwndiscs.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.throwndiscs.ThrownDiscs;
import net.throwndiscs.entity.DiscEntity;
import net.throwndiscs.entity.DroneEntity;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ThrownDiscs.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<DiscEntity>> DISC = ENTITIES.register("disc",
            () -> EntityType.Builder.<DiscEntity>of(DiscEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .fireImmune()
                    .build("disc"));

    /** FPV-дрон: управляется с пульта (DroneRemoteItem), клиентская часть - client/DroneFpv. */
    public static final DeferredHolder<EntityType<?>, EntityType<DroneEntity>> DRONE = ENTITIES.register("drone",
            () -> EntityType.Builder.<DroneEntity>of(DroneEntity::new, MobCategory.MISC)
                    .sized(0.7f, 0.35f)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune()
                    .build("drone"));
}
