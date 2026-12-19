package yagen.waitmydawn.ninjas_free_play.camera;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

final class RangedComponents {
    private RangedComponents() {}

    static boolean spins(ItemStack stack, LivingEntity user) {
        return EnchantmentHelper.getTridentSpinAttackStrength(stack, user) > 0;
    }

    static int rocketFlight(ItemStack stack) {
        var load = stack.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
        if (!load.contains(Items.FIREWORK_ROCKET)) return -1;
        var fireworks = load.items().get(0).create().get(DataComponents.FIREWORKS);
        return fireworks == null ? 0 : fireworks.flightDuration();
    }
}
