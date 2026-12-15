package net.throwndiscs.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.throwndiscs.ThrownDiscs;
import net.throwndiscs.entity.DiscEntity;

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
}
