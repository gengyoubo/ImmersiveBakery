package github.com.gengyoubo.immersivebakery.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.renyigesai.bakeries.common.blocks.pizza.CustomPizzaBlock;
import com.renyigesai.bakeries.common.blocks.pizza.CustomPizzaBlockEntity;
import com.renyigesai.bakeries.common.init.BakeriesBlocks;
import github.com.gengyoubo.immersivebakery.ImmersiveBakery;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Bakeries has no renderer for a baked pizza made by the player: its toppings on what is left of it. */
@EventBusSubscriber(modid = ImmersiveBakery.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CustomPizzaRenderer implements BlockEntityRenderer<CustomPizzaBlockEntity> {
    /** What is left after each slice eaten, in pixels of the model as it faces south: boxes of {from x, from z, to x, to z}. */
    private static final float[][][] LEFT = {
            {{3, 3, 13, 13}},
            {{3, 8, 8, 13}, {8, 3, 13, 13}},
            {{3, 4.5F, 13, 9.5F}},
            {{4.5F, 4.5F, 9.5F, 9.5F}}};

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BakeriesBlocks.Entities.CUSTOM_PIZZA_ENTITY.get(), context -> new CustomPizzaRenderer());
    }

    @Override
    public void render(CustomPizzaBlockEntity pizza, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        List<ItemStack> toppings = new ArrayList<>();
        for (int slot = 0; slot < pizza.getInventory().getSlots(); slot++) {
            toppings.add(pizza.getInventory().getStackInSlot(slot));
        }
        BlockState state = pizza.getBlockState();
        Direction facing = state.getValue(CustomPizzaBlock.FACING);
        int slice = state.getValue(CustomPizzaBlock.SLICE);
        PizzaToppings.draw(toppings, facing, pose, buffers, light, overlay, (x, z) -> isLeft(slice, facing, 16 * x, 16 * z));
    }

    /** Whether the slices eaten left the pizza at a place of the block. */
    private static boolean isLeft(int slice, Direction facing, float x, float z) {
        // The blockstates turn the model a quarter for each step from south, clockwise seen from above: turned back here.
        for (int quarter = 0; quarter < Math.floorMod(facing.get2DDataValue(), 4); quarter++) {
            float turned = z;
            z = 16 - x;
            x = turned;
        }
        for (float[] box : LEFT[Math.min(slice, LEFT.length - 1)]) {
            if (x >= box[0] && x <= box[2] && z >= box[1] && z <= box[3]) {
                return true;
            }
        }
        return false;
    }
}
