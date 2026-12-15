package net.throwndiscs.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.throwndiscs.item.DiscAbilities;
import net.throwndiscs.item.DiscAbility;
import net.throwndiscs.item.DiscItem;
import net.throwndiscs.registry.ModEntities;
import net.throwndiscs.registry.ModItems;

public class DiscEntity extends ThrowableItemProjectile {

    public DiscEntity(EntityType<? extends DiscEntity> type, Level level) {
        super(type, level);
    }

    public DiscEntity(Level level, LivingEntity owner) {
        super(ModEntities.DISC.get(), owner, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.DIAMOND_DISC.get();
    }

    /** Диск летит почти прямо. */
    @Override
    protected double getDefaultGravity() {
        return 0.015;
    }

    public DiscAbility getAbility() {
        return getItem().getItem() instanceof DiscItem disc ? disc.getAbility() : DiscAbilities.DIAMOND;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (level().isClientSide) return;

        Entity target = hit.getEntity();
        DiscAbility ability = getAbility();
        target.hurt(damageSources().thrown(this, getOwner()), ability.damage());
        ability.onHitEntity(this, hit);
        dropAndDiscard();
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (level().isClientSide) return;

        getAbility().onHitBlock(this, hit);
        dropAndDiscard();
    }

    /** Диск можно подобрать обратно (в творческом режиме не выпадает). */
    private void dropAndDiscard() {
        boolean creativeOwner = getOwner() instanceof Player p && p.isCreative();
        if (!creativeOwner) {
            spawnAtLocation(getItem().copyWithCount(1));
        }
        discard();
    }
}
