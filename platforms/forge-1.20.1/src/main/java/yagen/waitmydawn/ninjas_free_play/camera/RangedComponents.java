package yagen.waitmydawn.ninjas_free_play.camera;

import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

final class RangedComponents {
    private RangedComponents() {}

    static boolean spins(ItemStack stack, LivingEntity user) {
        return EnchantmentHelper.getRiptide(stack) > 0;
    }

    static int rocketFlight(ItemStack stack) {
        if (!CrossbowItem.containsChargedProjectile(stack, Items.FIREWORK_ROCKET)) return -1;
        var load = stack.getTag().getList("ChargedProjectiles", Tag.TAG_COMPOUND);
        var fireworks = ItemStack.of(load.getCompound(0)).getTagElement("Fireworks");
        return fireworks == null ? 0 : Byte.toUnsignedInt(fireworks.getByte("Flight"));
    }
}
