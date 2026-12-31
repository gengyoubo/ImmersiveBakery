package github.com.gengyoubo.immersivebakery.mixin;

import com.renyigesai.bakeries.common.blocks.custom_cake.CustomCakeBlock;
import com.renyigesai.bakeries.common.blocks.custom_cake.CustomCakeBlockEntity;
import com.renyigesai.bakeries.common.init.BakeriesItems;
import com.renyigesai.bakeries.common.items.CustomCakeItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(CustomCakeBlock.class)
abstract class CustomCakeBlockMixin extends HorizontalDirectionalBlock {
    protected CustomCakeBlockMixin(BlockBehaviour.Properties properties) { super(properties); }
    // Preserve the cake's ingredients when picking the block: https://github.com/Renyigesai/bakery/issues/22
    @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        ItemStack stack = new ItemStack(BakeriesItems.CUSTOM_CAKE.get());
        if (level.getBlockEntity(pos) instanceof CustomCakeBlockEntity cake) CustomCakeItem.setCustomCakeNBT(cake, stack);
        return stack;
    }
}
