package github.com.gengyoubo.immersivebakery.mixin;

import com.renyigesai.bakeries.common.blocks.oven.OvenBlockEntity;
import com.renyigesai.bakeries.common.inventory.oven.OvenMenu;
import github.com.gengyoubo.immersivebakery.oven.OvenPower;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = OvenMenu.class, remap = false)
abstract class OvenMenuMixin {
    @Shadow public OvenBlockEntity ovenBlockEntity;

    // The native menu may already be open when another player powers on the oven.
    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void immersiveBakery$closeWhilePowered(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (ovenBlockEntity != null && OvenPower.isPowered(ovenBlockEntity)) {
            cir.setReturnValue(false);
        }
    }
}
