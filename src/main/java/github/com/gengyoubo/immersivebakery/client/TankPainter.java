package github.com.gengyoubo.immersivebakery.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pockyl.diegesis.api.client.StationView;
import com.renyigesai.bakeries.common.blocks.powder_tank.PowderTankBlock;
import com.renyigesai.bakeries.common.blocks.powder_tank.PowderTankBlockEntity;
import com.renyigesai.bakeries.common.utils.PowderRegistry;
import github.com.gengyoubo.immersivebakery.tank.Tank;
import github.com.gengyoubo.immersivebakery.tank.TankContents;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

/** A tank's own block model, lit as the block, with its lid drawn apart. */
final class TankPainter {
    /** All of the lid is higher than this; of the rest only the rim is, which faces up. */
    private static final float LID = 9.2F / 16;
    /** The lid's lower edge at the back of the neck, or at its side, scene pixels, and how far it opens. */
    private static final float HINGE_Y = 9.25F;
    private static final float HINGE_Z = 11;
    private static final float HINGE_SIDE = 3;
    private static final float OPEN_ANGLE = 100;
    private static final long SEED = 42;
    private static final Map<BakedModel, Parts> PARTS = new WeakHashMap<>();

    private TankPainter() {
    }

    private record Parts(BakedModel jar, BakedModel lid) {
    }

    /** In scene pixels, from the scene's origin; {@code open} from 0 to 1. */
    static void draw(StationView view, BlockState tank, PoseStack pose, MultiBufferSource buffers, float open) {
        Parts parts = parts(tank);
        // The colour of powder.
        ModelData data = view.level().getBlockEntity(view.pos()) instanceof PowderTankBlockEntity powder ? powder.getModelData() : ModelData.EMPTY;
        draw(view, tank, parts.jar, data, pose, buffers);
        pose.pushPose();
        pose.translate(0, HINGE_Y, HINGE_Z);
        pose.mulPose(Axis.XP.rotationDegrees(OPEN_ANGLE * open));
        pose.translate(0, -HINGE_Y, -HINGE_Z);
        draw(view, tank, parts.lid, data, pose, buffers);
        pose.popPose();
    }

    /** One of several tanks in a block with its middle at {@code x}, {@code z}; its lid opens to the side, so that it hides none behind it. */
    static void drawOneOf(StationView view, Tank tank, float x, float z, PoseStack pose, MultiBufferSource buffers, float open) {
        BlockState alone = !TankContents.isStacked(tank.state()) ? tank.state() : tank.state().setValue(PowderTankBlock.STACKED, false)
                .setValue(PowderTankBlock.LEVEL, PowderTankBlockEntity.stageOf(tank.powder().getCount()));
        ModelData data = ModelData.builder().with(PowderTankBlockEntity.POWDER_COLOR, PowderRegistry.getColor(tank.powder())).build();
        Parts parts = parts(alone);
        pose.pushPose();
        pose.translate(x - 8, 0, z - 8);
        draw(view, alone, parts.jar, data, pose, buffers);
        float side = x < 8 ? -1 : 1;
        pose.translate(8 + side * HINGE_SIDE, HINGE_Y, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(-side * OPEN_ANGLE * open));
        pose.translate(-8 - side * HINGE_SIDE, -HINGE_Y, 0);
        draw(view, alone, parts.lid, data, pose, buffers);
        pose.popPose();
    }

    private static Parts parts(BlockState tank) {
        return PARTS.computeIfAbsent(Minecraft.getInstance().getBlockRenderer().getBlockModel(tank),
                whole -> new Parts(new Part(whole, false), new Part(whole, true)));
    }

    /** What else is in the tank, as see-through as {@code alpha} says. */
    static void drawOver(StationView view, BlockState into, PoseStack pose, MultiBufferSource buffers, float alpha) {
        pose.pushPose();
        Ripening.bringCloser(pose);
        draw(view, into, parts(into).jar, pose,
                Faded.shaded(buffers, alpha, pose.last().normal().transform(new Vector3f(0, 1, 0))));
        pose.popPose();
    }

    /** Any block model, from the scene's origin. */
    static void draw(StationView view, BlockState tank, BakedModel model, PoseStack pose, MultiBufferSource buffers) {
        draw(view, tank, model, ModelData.EMPTY, pose, buffers);
    }

    private static void draw(StationView view, BlockState tank, BakedModel model, ModelData data, PoseStack pose, MultiBufferSource buffers) {
        pose.pushPose();
        pose.scale(16, 16, 16);
        // The scene is turned to the player, the block is not.
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(view.facing().toYRot() - 180));
        pose.translate(-0.5F, 0, -0.5F);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().tesselateBlock(view.level(), model, tank, view.pos(), pose,
                buffers.getBuffer(RenderType.cutout()), false, RandomSource.create(), SEED, OverlayTexture.NO_OVERLAY, data,
                RenderType.cutout());
        pose.popPose();
    }

    /** The lid of the model or all but it. */
    private static final class Part extends BakedModelWrapper<BakedModel> {
        private final boolean lid;

        private Part(BakedModel whole, boolean lid) {
            super(whole);
            this.lid = lid;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data,
                                        @Nullable RenderType type) {
            return super.getQuads(state, side, random, data, type).stream().filter(quad -> isLid(quad) == lid).toList();
        }

        private static boolean isLid(BakedQuad quad) {
            int[] vertices = quad.getVertices();
            for (int at = IQuadTransformer.POSITION; at < vertices.length; at += IQuadTransformer.STRIDE) {
                if (Float.intBitsToFloat(vertices[at + 1]) < LID) {
                    return false;
                }
            }
            return !quad.getDirection().equals(Direction.UP) || Float.intBitsToFloat(vertices[IQuadTransformer.POSITION + 1]) > LID + 1.0F / 16;
        }
    }
}
