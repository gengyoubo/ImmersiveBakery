package github.com.gengyoubo.immersivebakery.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.renyigesai.bakeries.common.blocks.powder_tank.PowderTankBlockEntity;
import com.renyigesai.bakeries.common.client.render.block.PowderTankRenderer;
import github.com.gengyoubo.immersivebakery.client.TankClient;
import github.com.gengyoubo.immersivebakery.tank.StackedTanks;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PowderTankRenderer.class, remap = false)
abstract class PowderTankRendererMixin {
    // The tank is drawn by its block entity only, which hiding the block does not stop.
    @Inject(method = "startRender(Lcom/renyigesai/bakeries/common/blocks/powder_tank/PowderTankBlockEntity;F"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("HEAD"), cancellable = true)
    private void immersiveBakery$leaveToScene(PowderTankBlockEntity tank, float partialTick, PoseStack pose, MultiBufferSource buffers,
                                              int light, int overlay, CallbackInfo ci) {
        if (TankClient.draws(tank.getBlockPos())) {
            ci.cancel();
        }
    }

    /** One of several tanks looks as it does alone. */
    @ModifyVariable(method = "renderTank", at = @At("STORE"), ordinal = 1)
    private static BlockState immersiveBakery$showContent(BlockState powder, PowderTankBlockEntity tanks, int slot) {
        BlockState content = StackedTanks.content(tanks, slot);
        return content == null ? powder : content;
    }
}
