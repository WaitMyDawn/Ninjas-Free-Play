package yagen.waitmydawn.ninjas_free_play.camera;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Active use takes priority over an idle loaded stack in the other hand. */
public record RangedUse(Kind kind, InteractionHand hand, ItemStack stack) {
    public enum Kind { BOW, TRIDENT, CROSSBOW }

    public static RangedUse current(LivingEntity player) {
        if (player.isUsingItem()) {
            var stack = player.getUseItem();
            if (stack.is(Items.BOW)) return new RangedUse(Kind.BOW, player.getUsedItemHand(), stack);
            if (stack.is(Items.TRIDENT) && !RangedComponents.spins(stack, player))
                return new RangedUse(Kind.TRIDENT, player.getUsedItemHand(), stack);
            return null;
        }
        for (var hand : InteractionHand.values()) {
            var stack = player.getItemInHand(hand);
            if (stack.is(Items.CROSSBOW) && CrossbowItem.isCharged(stack))
                return new RangedUse(Kind.CROSSBOW, hand, stack);
        }
        return null;
    }

    public boolean continues(LivingEntity player) {
        var current = current(player);
        return current != null && current.kind == kind && current.hand == hand && current.stack == stack;
    }
}
