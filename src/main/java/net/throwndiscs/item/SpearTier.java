package net.throwndiscs.item;

import java.util.function.Supplier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Характеристики копий - по minecraft.wiki/w/Spear (Java Edition 1.21.11).
 * Время в тиках (секунды вики * 20).
 */
public enum SpearTier {
    //       урон кулдаун прочн. множ.   задержка стадии 1/2/3    скорость выбивания из седла  зачар. ремонт
    WOOD     (1f, 13,   59, 0.700, 15,  100, 100, 100, 14, 15, () -> Ingredient.of(ItemTags.PLANKS)),
    GOLD     (1f, 19,   32, 0.700, 14,   70, 100, 105, 13, 22, () -> Ingredient.of(Items.GOLD_INGOT)),
    STONE    (2f, 15,  131, 0.820, 14,   90,  90,  95, 13,  5, () -> Ingredient.of(ItemTags.STONE_TOOL_MATERIALS)),
    COPPER   (2f, 17,  190, 0.820, 13,   80,  85,  85, 12, 13, () -> Ingredient.of(Items.COPPER_INGOT)),
    IRON     (3f, 19,  250, 0.950, 12,   50,  85,  90, 11, 14, () -> Ingredient.of(Items.IRON_INGOT)),
    DIAMOND  (4f, 21, 1561, 1.075, 10,   60,  70,  70, 10, 10, () -> Ingredient.of(Items.DIAMOND)),
    NETHERITE(5f, 23, 2031, 1.200,  8,   50,  60,  65,  9, 15, () -> Ingredient.of(Items.NETHERITE_INGOT));

    private final float damage;
    private final int cooldownTicks;
    private final int durability;
    private final double chargeMult;
    private final int delayTicks;
    private final int stage1, stage2, stage3;
    private final double dismountSpeed;
    private final int enchantability;
    private final Supplier<Ingredient> repair;

    SpearTier(float damage, int cooldownTicks, int durability, double chargeMult, int delayTicks,
              int stage1, int stage2, int stage3, double dismountSpeed, int enchantability,
              Supplier<Ingredient> repair) {
        this.damage = damage;
        this.cooldownTicks = cooldownTicks;
        this.durability = durability;
        this.chargeMult = chargeMult;
        this.delayTicks = delayTicks;
        this.stage1 = stage1;
        this.stage2 = stage2;
        this.stage3 = stage3;
        this.dismountSpeed = dismountSpeed;
        this.enchantability = enchantability;
        this.repair = repair;
    }

    public float damage() { return damage; }
    /** Атрибут скорости атаки: 20 / кулдаун в тиках (1.54, 1.33, 1.18, 1.05, 0.95, 0.87). */
    public double speed() { return 20.0 / cooldownTicks; }
    public int jabCooldownTicks() { return cooldownTicks; }
    public int durability() { return durability; }
    public double chargeMult() { return chargeMult; }
    /** Задержка до того, как заряженная атака начинает бить. */
    public int delayTicks() { return delayTicks; }
    public int stage1Ticks() { return stage1; }
    public int stage2Ticks() { return stage2; }
    public int stage3Ticks() { return stage3; }
    public int fullTicks() { return stage1 + stage2 + stage3; }
    /** Скорость атакующего (блоков/сек), с которой на стадии 1 выбивают из седла. */
    public double dismountSpeed() { return dismountSpeed; }
    public int enchantability() { return enchantability; }
    public Ingredient repair() { return repair.get(); }
}
