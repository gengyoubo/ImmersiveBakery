package github.com.gengyoubo.immersivebakery.mixin;

import org.spongepowered.asm.mixin.Final;
import com.renyigesai.bakeries.common.blocks.blander.BlenderBlockEntity;
import com.renyigesai.bakeries.common.inventory.blender.BlenderMenu;
import github.com.gengyoubo.immersivebakery.blender.BlenderPower;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlenderMenu.class, remap = false)
abstract class BlenderMenuMixin {
    @Shadow @Final private BlenderBlockEntity blockEntity;

    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void immersiveBakery$closeWhilePowered(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (!BlenderPower.allowsNativeMenu(blockEntity)) {
            cir.setReturnValue(false);
        }
    }
}
