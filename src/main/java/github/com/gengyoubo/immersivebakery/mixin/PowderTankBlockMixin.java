package github.com.gengyoubo.immersivebakery.mixin;

import com.renyigesai.bakeries.block.powder_tank.PowderTankBlock;
import com.renyigesai.bakeries.block.powder_tank.PowderTankBlockEntity;
import github.com.gengyoubo.immersivebakery.tank.StackedTanks;
import github.com.gengyoubo.immersivebakery.tank.TankContents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Several tanks in a block each hold, ferment and drop their own; one alone is as Bakeries has it. */
@Mixin(value = PowderTankBlock.class, remap = false)
abstract class PowderTankBlockMixin extends Block implements EntityBlock {
    private PowderTankBlockMixin(Properties properties) {
        super(properties);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !TankContents.isStacked(state) ? null : StackedTanks::tick;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (TankContents.isStacked(state) && level.getBlockEntity(pos) instanceof PowderTankBlockEntity tanks) {
            for (int slot = 0; slot < tanks.tanks.length; slot++) {
                BlockState content = StackedTanks.content(tanks, slot);
                if (content != null) {
                    content.getBlock().animateTick(content, level, pos, random);
                }
            }
        }
    }

    @Inject(method = {"use", "m_6227_"}, at = @At("HEAD"), cancellable = true)
    private void immersiveBakery$useOne(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit,
                                        CallbackInfoReturnable<InteractionResult> cir) {
        if (!level.isClientSide && TankContents.isStacked(state) && level.getBlockEntity(pos) instanceof PowderTankBlockEntity tanks) {
            InteractionResult result = StackedTanks.use(level, pos, state, tanks, player, player.getItemInHand(hand), hit);
            if (result != null) {
                cir.setReturnValue(result);
            }
        }
    }

    @Inject(method = {"onRemove", "m_6810_"}, at = @At("HEAD"))
    private void immersiveBakery$dropContents(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving, CallbackInfo ci) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof PowderTankBlockEntity tanks) {
            StackedTanks.dropContents(server, pos, tanks);
        }
    }
}
