package github.com.gengyoubo.immersivebakery.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.renyigesai.bakeries.item.CustomPizzaItem;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;

/**
 * What a pizza made by the player has on it. Bakeries keeps it on the raw pizza, through the kiln and on the baked one placed, but
 * draws it only on the flatbread, where it is put on: here it is drawn as there.
 */
public final class PizzaToppings {
    /** As the flatbread has them: where, turned how far, how large, how high over the block's bottom. */
    private static final float[][] PLACES = {{0.5F, 0.65F}, {0.5F, 0.35F}, {0.65F, 0.5F}, {0.35F, 0.5F}};
    private static final float[] TURNS = {15, -20, 10, -10};
    private static final float SIZE = 0.2F;
    private static final float HEIGHT = 0.0625F;

    private PizzaToppings() {
    }

    /** Of a raw or baked pizza made by the player; none for any other stack. */
    public static List<ItemStack> of(ItemStack pizza) {
        // Not getOrCreateTag, which Bakeries' own getter uses: drawing changes nothing.
        return pizza.getItem() instanceof CustomPizzaItem item && pizza.hasTag() ? item.getInventoryList(pizza) : List.of();
    }

    /** From the block's corner; {@code shown} says whether there is pizza at a place of the block, x and z from 0 to 1. */
    public static void draw(List<ItemStack> toppings, Direction facing, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                            BiPredicate<Float, Float> shown) {
        float turn = -facing.getOpposite().toYRot() - 180;
        var renderer = Minecraft.getInstance().getItemRenderer();
        for (int i = 0; i < Math.min(toppings.size(), PLACES.length); i++) {
            ItemStack topping = toppings.get(i);
            if (topping.isEmpty() || !shown.test(PLACES[i][0], PLACES[i][1])) {
                continue;
            }
            pose.pushPose();
            pose.translate(PLACES[i][0], HEIGHT, PLACES[i][1]);
            pose.mulPose(Axis.YP.rotationDegrees(turn + TURNS[i]));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(SIZE, SIZE, SIZE);
            renderer.renderStatic(topping, ItemDisplayContext.FIXED, light, overlay, pose, buffers, Minecraft.getInstance().level, i);
            pose.popPose();
        }
    }

    /** On a pizza's item drawn as its block model, as the item renderer places that. */
    public static void drawOnModel(ItemStack pizza, BakedModel model, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light,
                                   int overlay) {
        List<ItemStack> toppings = of(pizza);
        if (toppings.isEmpty()) {
            return;
        }
        pose.pushPose();
        ForgeHooksClient.handleCameraTransforms(pose, model, context, false);
        pose.translate(-0.5F, -0.5F, -0.5F);
        draw(toppings, Direction.NORTH, pose, buffers, light, overlay, (x, z) -> true);
        pose.popPose();
    }
}
