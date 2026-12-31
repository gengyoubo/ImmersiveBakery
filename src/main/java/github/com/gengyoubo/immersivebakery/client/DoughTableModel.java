package github.com.gengyoubo.immersivebakery.client;

import net.minecraft.resources.ResourceLocation;
import github.com.gengyoubo.immersivebakery.ImmersiveBakery;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** The placed table without the rolling pin on its board: the scene has one that can be taken in the hand. */
@EventBusSubscriber(modid = ImmersiveBakery.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
final class DoughTableModel extends BakedModelWrapper<BakedModel> {
    private static final ResourceLocation TABLE = ResourceLocation.fromNamespaceAndPath("bakeries", "dough_crafting_table");
    /** The board's upper face; only the pin is higher. */
    private static final float BOARD = 17.01F / 16;

    private DoughTableModel(BakedModel whole) {
        super(whole);
    }

    @SubscribeEvent
    public static void wrap(ModelEvent.ModifyBakingResult event) {
        event.getModels().replaceAll((location, model) -> location.id().equals(TABLE)
                && !location.getVariant().equals(ModelResourceLocation.INVENTORY_VARIANT) ? new DoughTableModel(model) : model);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        return withoutPin(super.getQuads(state, side, random));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data,
                                    @Nullable RenderType type) {
        return withoutPin(super.getQuads(state, side, random, data, type));
    }

    private static List<BakedQuad> withoutPin(List<BakedQuad> quads) {
        return quads.stream().filter(quad -> !isPin(quad)).toList();
    }

    private static boolean isPin(BakedQuad quad) {
        int[] vertices = quad.getVertices();
        for (int at = IQuadTransformer.POSITION; at < vertices.length; at += IQuadTransformer.STRIDE) {
            if (Float.intBitsToFloat(vertices[at + 1]) > BOARD) {
                return true;
            }
        }
        return false;
    }
}
