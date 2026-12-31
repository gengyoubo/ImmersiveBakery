package github.com.gengyoubo.immersivebakery.mixin;

import com.renyigesai.bakeries.common.blocks.powder_tank.PowderTankBlockEntity;
import github.com.gengyoubo.immersivebakery.tank.TankContent;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = PowderTankBlockEntity.Tank.class, remap = false)
abstract class PowderTankMixin implements TankContent {
    @Unique private BlockState immersiveBakery$content;

    @Override
    public BlockState immersiveBakery$content() {
        return immersiveBakery$content;
    }

    @Override
    public void immersiveBakery$setContent(BlockState content) {
        immersiveBakery$content = content;
    }
}
