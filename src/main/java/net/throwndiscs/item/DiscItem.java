package net.throwndiscs.item;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.throwndiscs.entity.DiscEntity;

public class DiscItem extends Item {
    private final DiscAbility ability;

    public DiscItem(Properties properties, DiscAbility ability) {
        super(properties);
        this.ability = ability;
    }

    public DiscAbility getAbility() {
        return ability;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.5F,
                0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));

        if (!level.isClientSide) {
            DiscEntity disc = new DiscEntity(level, player);
            disc.setItem(stack.copyWithCount(1));
            disc.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.6F, 1.0F);
            level.addFreshEntity(disc);
        }

        player.awardStat(Stats.ITEM_USED.get(this));
        player.getCooldowns().addCooldown(this, 10);
        stack.consume(1, player); // в творческом режиме не тратится
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
