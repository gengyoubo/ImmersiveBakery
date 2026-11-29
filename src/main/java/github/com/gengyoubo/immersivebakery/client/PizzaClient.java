package github.com.gengyoubo.immersivebakery.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.NodeView;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import com.renyigesai.bakeries.block.pizza.PizzaFlatbreadBlockEntity;
import com.renyigesai.bakeries.init.BakeriesItems;
import com.renyigesai.bakeries.item.StoneKilnShovelItem;
import github.com.gengyoubo.immersivebakery.ImmersiveBakery;
import github.com.gengyoubo.immersivebakery.pizza.PizzaStation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Vector3f;

/** The flatbread: a tomato spread into sauce where the hand goes, toppings, and a cheese grated over it by going to and fro. */
@Mod.EventBusSubscriber(modid = ImmersiveBakery.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PizzaClient implements StationBehavior {
    private static final String LANG = "immersive_bakery.pizza.";
    private static final ResourceLocation SAUCE = ResourceLocation.fromNamespaceAndPath("bakeries", "block/tomato_sauce");
    private static final float CAPTION_SECONDS = 4;
    /** The bed of the flatbread inside its rim, scene pixels from its middle, and its top. */
    private static final float BED = 5;
    private static final float BED_TOP = 1;
    private static final int CELLS = 10;
    private static final float BRUSH = 1.6F;
    /** So much of the bed covered, it is all sauce. */
    private static final float SPREAD = 0.85F;
    /** How far the cheese is rubbed to and fro in all, pixels, and how many shreds that makes. */
    private static final float GRATED = 70;
    private static final int SHREDS = 90;
    private static final float SHRED = 0.32F;
    private static final float SOUND_EVERY = 6;
    private static final float ANSWER_SECONDS = 1;

    private final boolean[] covered = new boolean[CELLS * CELLS];
    private int coveredCount;
    private final List<float[]> shreds = new ArrayList<>();
    private final RandomSource random = RandomSource.create();
    private float rubbed;
    private float sinceSound;
    private float waiting;
    private Vector3f lastCheese;
    private String hint = "";
    private boolean told;

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> DiegesisClient.registerBehavior(PizzaStation.ID, view -> new PizzaClient()));
    }

    @Override
    public void onOpen(StationView view) {
        hint = "";
        reset();
        view.setInventoryFilter(stack -> fits(view, stack));
    }

    private void reset() {
        java.util.Arrays.fill(covered, false);
        coveredCount = 0;
        shreds.clear();
        rubbed = 0;
        told = false;
        waiting = 0;
    }

    @Override
    public void onSceneReady(StationView view) {
        view.node("work").ifPresent(node -> node.setPainter((pose, buffers, light) -> draw(view, pose, buffers, light)));
        view.node("cheese").ifPresent(node -> node.setPainter((pose, buffers, light) -> {
            if (view.isInUse() && PizzaStation.isOn(view.state(), PizzaStation.CHEESE_ON)) {
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(20));
                pose.scale(4, 4, 4);
                // Worn down by the grating.
                pose.scale(1, 1 - 0.5F * grated(), 1);
                Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(BakeriesItems.CHEESE_CUBE.get()), ItemDisplayContext.FIXED, light,
                        OverlayTexture.NO_OVERLAY, pose, buffers, view.level(), 0);
                pose.popPose();
            }
        }));
    }

    /** What the next step takes. */
    private static boolean fits(StationView view, ItemStack stack) {
        if (!(view.level().getBlockEntity(view.pos()) instanceof PizzaFlatbreadBlockEntity pizza)) {
            return false;
        }
        if (!PizzaStation.isSauced(view.level().getBlockState(view.pos()))) {
            return stack.is(PizzaStation.TOMATO);
        }
        if (pizza.isSynthesis()) {
            return stack.getItem() instanceof StoneKilnShovelItem;
        }
        return stack.is(PizzaStation.CHEESE) || PizzaStation.isTopping(stack) && pizza.getInventory().getStackInSlot(PizzaStation.MOST_TOPPINGS - 1).isEmpty();
    }

    @Override
    public boolean onItemClick(StationView view, String node, ItemStack stack, int button, boolean shift) {
        if (!"pizza".equals(node) || !fits(view, stack)) {
            return false;
        }
        view.sendAction(PizzaStation.ACTION_PUT, new CompoundTag());
        if (stack.is(PizzaStation.TOMATO) || stack.is(PizzaStation.CHEESE)) {
            // The hand is wanted for the work: what is left of the stack goes back.
            view.putAwayCarried();
        }
        return true;
    }

    @Override
    public void onEvent(StationView view, SceneEvent event) {
        if (event instanceof SceneEvent.Click click && "pizza".equals(click.node()) && click.button() == 0) {
            view.sendAction(PizzaStation.ACTION_TAKE, new CompoundTag());
        }
    }

    @Override
    public void frame(StationView view, float deltaSeconds) {
        boolean inUse = view.isInUse();
        boolean tomato = inUse && PizzaStation.isOn(view.state(), PizzaStation.TOMATO_ON);
        boolean cheese = inUse && PizzaStation.isOn(view.state(), PizzaStation.CHEESE_ON);
        if (!tomato && !cheese && waiting <= 0 && (coveredCount > 0 || !shreds.isEmpty()) && !isGratedOn(view)) {
            // Done, or nothing came of it.
            reset();
        }
        waiting -= deltaSeconds;
        view.node("pizza").ifPresent(node -> node.setEnabled(!tomato && !cheese));
        view.node("hand").ifPresent(node -> node.setEnabled(tomato || node.isHeld()));
        view.node("cheese").ifPresent(node -> {
            node.setEnabled(cheese || node.isHeld());
            node.setVisible(cheese);
        });
        if (tomato) {
            spread(view, deltaSeconds);
        }
        if (cheese) {
            grate(view, deltaSeconds);
        } else {
            lastCheese = null;
        }
        tell(view, tomato, cheese);
    }

    private boolean isGratedOn(StationView view) {
        return view.level().getBlockEntity(view.pos()) instanceof PizzaFlatbreadBlockEntity pizza && !pizza.getCheeses().getStackInSlot(0).isEmpty();
    }

    private void spread(StationView view, float deltaSeconds) {
        NodeView hand = view.node("hand").orElse(null);
        Vector3f at = hand != null && hand.isHeld() ? view.pointerOn("work", 0).orElse(null) : null;
        if (at == null || told) {
            return;
        }
        int before = coveredCount;
        for (int x = 0; x < CELLS; x++) {
            for (int z = 0; z < CELLS; z++) {
                float cellX = (x + 0.5F) / CELLS * 2 * BED - BED;
                float cellZ = (z + 0.5F) / CELLS * 2 * BED - BED;
                if (!covered[x * CELLS + z] && Math.hypot(cellX - at.x, cellZ - at.z) < BRUSH) {
                    covered[x * CELLS + z] = true;
                    coveredCount++;
                }
            }
        }
        sinceSound += coveredCount - before;
        if (sinceSound > SOUND_EVERY) {
            sinceSound = 0;
            view.playSound(SoundEvents.SLIME_BLOCK_STEP, "work", 0.4F, 1.2F);
        }
        if (spread() >= SPREAD) {
            told = true;
            waiting = ANSWER_SECONDS;
            view.sendAction(PizzaStation.ACTION_SAUCED, new CompoundTag());
        }
    }

    private float spread() {
        return (float) coveredCount / covered.length;
    }

    private float grated() {
        return Math.min(1, rubbed / GRATED);
    }

    private void grate(StationView view, float deltaSeconds) {
        NodeView cheese = view.node("cheese").orElse(null);
        if (cheese == null || !cheese.isHeld() || told) {
            lastCheese = null;
            return;
        }
        Vector3f at = cheese.scenePosition();
        if (lastCheese != null) {
            float way = Math.min(2, at.distance(lastCheese));
            rubbed += way;
            float x = at.x - 8;
            float z = at.z - 8;
            while (shreds.size() < SHREDS * grated()) {
                // Under the cheese, where it is over the bed.
                shreds.add(new float[] {Mth.clamp(x + (random.nextFloat() - 0.5F) * 3, -BED, BED), Mth.clamp(z + (random.nextFloat() - 0.5F) * 3, -BED, BED),
                        random.nextFloat() * 360});
            }
            sinceSound += way;
            if (sinceSound > SOUND_EVERY) {
                sinceSound = 0;
                view.playSound(SoundEvents.SAND_STEP, "work", 0.4F, 1.6F);
            }
        }
        lastCheese = at;
        if (grated() >= 1) {
            told = true;
            waiting = ANSWER_SECONDS;
            view.sendAction(PizzaStation.ACTION_GRATED, new CompoundTag());
        }
    }

    /** From the middle of the bed's top. */
    private void draw(StationView view, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!view.isInUse()) {
            return;
        }
        boolean tomato = PizzaStation.isOn(view.state(), PizzaStation.TOMATO_ON);
        TextureAtlasSprite sauce = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(SAUCE);
        VertexConsumer vertices = buffers.getBuffer(Sheets.cutoutBlockSheet());
        float cell = 2 * BED / CELLS;
        for (int x = 0; x < CELLS; x++) {
            for (int z = 0; z < CELLS; z++) {
                if (covered[x * CELLS + z]) {
                    float fromX = x * cell - BED;
                    float fromZ = z * cell - BED;
                    // The sprite's middle ten pixels are the bed's.
                    quad(pose.last(), vertices, light, fromX, fromZ, fromX + cell, fromZ + cell, sauce.getU(3 + x), sauce.getV(3 + z), sauce.getU(4 + x),
                            sauce.getV(4 + z));
                }
            }
        }
        if (tomato) {
            // Pressed flat as it is spread.
            float left = 1 - Math.min(1, spread() / SPREAD);
            pose.pushPose();
            pose.translate(0, 1.6F * left + 0.2F, 0);
            pose.scale(4 + 2 * (1 - left), 4 * Math.max(0.15F, left), 4 + 2 * (1 - left));
            Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(BakeriesItems.TOMATO.get()), ItemDisplayContext.FIXED, light,
                    OverlayTexture.NO_OVERLAY, pose, buffers, view.level(), 0);
            pose.popPose();
        }
        var cheese = new ItemStack(BakeriesItems.CHEESE_CUBE.get());
        for (float[] shred : shreds) {
            pose.pushPose();
            pose.translate(shred[0], 0.05F, shred[1]);
            pose.mulPose(Axis.YP.rotationDegrees(shred[2]));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(SHRED * 2, SHRED * 0.5F, SHRED);
            Minecraft.getInstance().getItemRenderer().renderStatic(cheese, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
                    view.level(), 0);
            pose.popPose();
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vertices, int light, float fromX, float fromZ, float toX, float toZ, float u0,
                             float v0, float u1, float v1) {
        float y = 0.02F;
        vertex(pose, vertices, light, fromX, y, fromZ, u1, v0);
        vertex(pose, vertices, light, fromX, y, toZ, u1, v1);
        vertex(pose, vertices, light, toX, y, toZ, u0, v1);
        vertex(pose, vertices, light, toX, y, fromZ, u0, v0);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vertices, int light, float x, float y, float z, float u, float v) {
        vertices.vertex(pose.pose(), x, y, z).color(1F, 1F, 1F, 1F).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(), 0, 1, 0).endVertex();
    }

    private void tell(StationView view, boolean tomato, boolean cheese) {
        if (!(view.level().getBlockEntity(view.pos()) instanceof PizzaFlatbreadBlockEntity pizza)) {
            return;
        }
        boolean sauced = PizzaStation.isSauced(view.level().getBlockState(view.pos()));
        int toppings = 0;
        for (int slot = 0; slot < pizza.getInventory().getSlots(); slot++) {
            toppings += pizza.getInventory().getStackInSlot(slot).isEmpty() ? 0 : 1;
        }
        String next = tomato ? "spread" : cheese ? "grate" : !sauced ? "tomato" : pizza.isSynthesis() ? "peel"
                : toppings >= PizzaStation.MOST_TOPPINGS ? "cheese" : toppings > 0 ? "more" : "toppings";
        Component text = Component.translatable(LANG + next, toppings, PizzaStation.MOST_TOPPINGS);
        view.node("pizza").ifPresent(node -> node.setTooltip(text));
        view.node("hand").ifPresent(node -> node.setTooltip(text));
        view.node("cheese").ifPresent(node -> node.setTooltip(text));
        if (view.isFocused() && !text.getString().equals(hint)) {
            hint = text.getString();
            view.showCaption(text, CAPTION_SECONDS);
        }
    }
}
