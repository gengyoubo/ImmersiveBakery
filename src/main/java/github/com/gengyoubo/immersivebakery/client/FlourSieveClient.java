package github.com.gengyoubo.immersivebakery.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.ScreenOverlay;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import com.pockyl.diegesis.api.state.StationState;
import github.com.gengyoubo.immersivebakery.ImmersiveBakery;
import github.com.gengyoubo.immersivebakery.sieve.FlourSieve;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** The sieve's gestures, powder and progress display. Diegesis owns the scene, cursor and inventory. */
@EventBusSubscriber(modid = ImmersiveBakery.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FlourSieveClient implements StationBehavior {
    private static final String LANG = "immersive_bakery.flour_sieve.";
    private static final String MESH = "mesh";
    private static final float MESH_HEIGHT = 9;
    private static final float STROKE_EDGE = 0.78F;
    private static final float SWAY = 0.17F;
    private static final float PIXELS_PER_BLOCK = 16;
    private static final float BACK_SECONDS = 0.09F;
    private static final int CLICK_MS = 250;
    private static final float CLICK_WAY = 0.15F;
    private static final int STROKE_GRAINS = 90;
    private static final float TRICKLE = 60;
    private static final float MADE_SECONDS = 0.7F;

    private final FlourSievePainter painter = new FlourSievePainter();
    private ItemStack input = ItemStack.EMPTY;
    private ItemStack output = ItemStack.EMPTY;
    private ItemStack made = ItemStack.EMPTY;
    private int progress;
    private int batches;
    private boolean held;
    private float grabX;
    private float grabOffset;
    private long grabTime;
    private boolean dragged;
    private float offset;
    private float lastOffset;
    private int side;
    private float shownProgress;
    private float arrived;
    private float trickle;
    private float madeAge = MADE_SECONDS;
    private float madeX;

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            DiegesisClient.registerBehavior(FlourSieve.ID, view -> new FlourSieveClient());
            DiegesisClient.addBook(FlourSieve.ID, view -> new FlourSieveBook());
        });
    }

    @Override
    public void onSceneReady(StationView view) {
        view.node(MESH).ifPresent(node -> node.setPainter(this::paintMesh));
        view.node("powder").ifPresent(node -> node.setPainter(this::paintPowder));
        readState(view, false);
    }

    @Override
    public void onOpen(StationView view) {
        held = false;
        offset = lastOffset = shownProgress = arrived = trickle = 0;
        madeAge = MADE_SECONDS;
        readState(view, false);
        view.setInventoryFilter(stack -> !FlourSieve.result(stack, view.level()).isEmpty());
        view.showOverlay(new ProgressDisplay(view));
    }

    @Override
    public void onClose(StationView view) {
        held = false;
    }

    @Override
    public void onStateChanged(StationView view, StationState.Changes changes) {
        if (changes.data() || changes.slots().contains(FlourSieve.INPUT)) {
            readState(view, true);
        }
    }

    private void readState(StationView view, boolean animate) {
        ItemStack oldInput = input;
        int oldProgress = progress;
        int oldBatches = batches;
        CompoundTag state = view.state().data();
        input = view.state().getItem(FlourSieve.INPUT).copy();
        output = FlourSieve.result(input, view.level());
        made = ItemStack.parseOptional(view.level().registryAccess(), state.getCompound(FlourSieve.MADE));
        progress = state.getInt(FlourSieve.PROGRESS);
        batches = state.getInt(FlourSieve.BATCHES);
        if (!animate) {
            return;
        }
        if (!view.isFocused() && state.getInt(FlourSieve.DIRECTION) != 0) {
            offset = state.getInt(FlourSieve.DIRECTION);
        }
        if (batches > oldBatches) {
            madeAge = 0;
            madeX = offset * SWAY;
            shownProgress = arrived = 0;
            if (view.isFocused()) {
                view.playSound(SoundEvents.ITEM_PICKUP, MESH, 0.4F, 1.4F);
            }
        }
        if (progress > oldProgress || batches > oldBatches) {
            painter.fall(STROKE_GRAINS, offset * SWAY, 0, 0, state.getInt(FlourSieve.DIRECTION) * SWAY * 4);
            if (view.isFocused()) {
                view.playSound(SoundEvents.SAND_BREAK, MESH, 0.45F, 0.85F + 0.05F * progress);
            }
        }
        if (!input.isEmpty() && (!ItemStack.isSameItemSameComponents(input, oldInput) || input.getCount() > oldInput.getCount())) {
            if (oldInput.isEmpty()) {
                arrived = 0;
            }
            if (view.isFocused()) {
                view.playSound(SoundEvents.SAND_PLACE, MESH, 0.4F, 1.3F);
            }
        }
    }

    static void put(StationView view, int slot, boolean one) {
        CompoundTag data = new CompoundTag();
        data.putInt(FlourSieve.SLOT, slot);
        data.putBoolean(FlourSieve.ONE, one);
        view.sendAction(FlourSieve.PUT, data);
    }

    @Override
    public boolean onInventoryShiftClick(StationView view, int slot, ItemStack stack) {
        if (FlourSieve.result(stack, view.level()).isEmpty()) {
            return false;
        }
        put(view, slot, false);
        return true;
    }

    @Override
    public boolean onItemClick(StationView view, String node, ItemStack stack, int button, boolean shift) {
        if (!isSievePart(node) || button > 1 || FlourSieve.result(stack, view.level()).isEmpty()) {
            return false;
        }
        CompoundTag data = new CompoundTag();
        data.putBoolean(FlourSieve.ONE, button == 1);
        view.sendAction(FlourSieve.PUT_CARRIED, data);
        return true;
    }

    @Override
    public void onEvent(StationView view, SceneEvent event) {
        if (!(event instanceof SceneEvent.Stroke stroke) || !isSievePart(stroke.node()) || stroke.button() != 0) {
            return;
        }
        switch (stroke.phase()) {
            case START -> view.cursorOn(MESH_HEIGHT).ifPresent(point -> {
                held = true;
                dragged = false;
                grabX = point.x;
                grabOffset = offset;
                grabTime = Util.getMillis();
                side = 0;
            });
            case MOVE -> {
                if (held) {
                    view.cursorOn(MESH_HEIGHT).ifPresent(point -> drag(view, point.x));
                }
            }
            case END -> {
                if (held && !dragged && Util.getMillis() - grabTime < CLICK_MS && !input.isEmpty() && view.isFocused()) {
                    view.sendAction(FlourSieve.TAKE, new CompoundTag());
                }
                held = false;
            }
            case HOVER -> { }
        }
    }

    private static boolean isSievePart(String node) {
        return MESH.equals(node) || "sieve".equals(node);
    }

    private void drag(StationView view, float x) {
        offset = Mth.clamp(grabOffset + (x - grabX) / (SWAY * PIXELS_PER_BLOCK), -1, 1);
        dragged |= Math.abs(offset - grabOffset) > CLICK_WAY;
        int end = offset > STROKE_EDGE ? 1 : offset < -STROKE_EDGE ? -1 : 0;
        if (end != 0 && end != side && (side != 0 || Math.abs(offset - grabOffset) > STROKE_EDGE * 0.7F)) {
            side = end;
            CompoundTag data = new CompoundTag();
            data.putInt(FlourSieve.DIRECTION, end);
            view.sendAction(FlourSieve.STROKE, data);
        }
    }

    @Override
    public void frame(StationView view, float seconds) {
        seconds = Math.min(seconds, 0.1F);
        if (!held) {
            offset *= (float) Math.exp(-seconds / BACK_SECONDS);
        }
        view.node(MESH).ifPresent(node -> {
            node.moveTo(offset * SWAY * PIXELS_PER_BLOCK, 0, 0, 0);
            node.rotateTo(0, -offset * 8, -offset * 6, 0);
        });
        float done = (float) progress / FlourSieve.STROKES;
        shownProgress = Math.min(done, shownProgress + 2 * seconds);
        arrived = input.isEmpty() ? 0 : Math.min(1, arrived + 5 * seconds);
        float moved = offset - lastOffset;
        lastOffset = offset;
        if (!output.isEmpty() && seconds > 0) {
            trickle += Math.abs(moved) * TRICKLE;
            painter.fall((int) trickle, offset * SWAY, 0, 0, Mth.clamp(moved * SWAY / seconds, -1, 1));
            trickle -= (int) trickle;
        }
        painter.advance(seconds);
        madeAge += seconds;
    }

    private void paintMesh(PoseStack pose, MultiBufferSource buffers, int light) {
        if (output.isEmpty()) {
            return;
        }
        int from = FoodColors.batter(input, ItemStack.EMPTY);
        int powder = FoodColors.batter(output, ItemStack.EMPTY);
        pose.pushPose();
        pose.scale(PIXELS_PER_BLOCK, PIXELS_PER_BLOCK, PIXELS_PER_BLOCK);
        FlourSievePainter.drawHeap(pose, buffers, light, FastColor.ARGB32.lerp(shownProgress, 0xFF000000 | from, 0xFF000000 | powder),
                Math.min(1, 3 * shownProgress) * (1 - 0.55F * shownProgress) * arrived, offset);
        FlourSievePainter.drawThing(pose, buffers, light, input, (1 - shownProgress) * arrived, input.getCount(), offset);
        pose.popPose();
    }

    private void paintPowder(PoseStack pose, MultiBufferSource buffers, int light) {
        int powder = FoodColors.batter(output.isEmpty() ? made : output, ItemStack.EMPTY);
        pose.pushPose();
        pose.scale(PIXELS_PER_BLOCK, PIXELS_PER_BLOCK, PIXELS_PER_BLOCK);
        painter.drawFalling(pose, buffers, light, powder);
        if (madeAge < MADE_SECONDS && !made.isEmpty()) {
            FlourSievePainter.drawMade(pose, buffers, light, made, madeX, madeAge / MADE_SECONDS);
        }
        pose.popPose();
    }

    /** The library's compact drawer covers the main inventory. The ingredient in the other hand gets its own slot. */
    private final class ProgressDisplay implements ScreenOverlay {
        private static final int OFFHAND_SIZE = 18;
        private final StationView view;

        private ProgressDisplay(StationView view) {
            this.view = view;
        }

        @Override
        public boolean beside() {
            return true;
        }

        @Override
        public boolean contains(double mouseX, double mouseY) {
            return !offhand(view).isEmpty() && overOffhand(mouseX, mouseY);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button <= 1) {
                put(view, Inventory.SLOT_OFFHAND, button == 1);
            }
            return true;
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            Minecraft minecraft = Minecraft.getInstance();
            int center = graphics.guiWidth() / 2;
            graphics.fillGradient(0, 0, graphics.guiWidth(), 64, 0xBD191613, 0);
            String hint = !input.isEmpty() ? "shake" : hasIngredients() ? "put" : "nothing";
            graphics.drawCenteredString(minecraft.font, Component.translatable(LANG + hint), center, 10, 0xFFF5E6);
            if (!output.isEmpty()) {
                graphics.renderItem(input, center - 31, 24);
                graphics.drawCenteredString(minecraft.font, "→", center, 28, 0xE4C8A1);
                graphics.renderItem(output, center + 15, 24);
                graphics.renderItemDecorations(minecraft.font, input, center - 31, 24);
                graphics.renderItemDecorations(minecraft.font, output, center + 15, 24);
                for (int i = 0; i < FlourSieve.STROKES; i++) {
                    int start = center - 45 + i * 15;
                    graphics.fill(start, 44, start + 12, 47, i < progress ? 0xFFE1B575 : 0x707A6F65);
                }
            }
            if (batches > 0) {
                graphics.drawCenteredString(minecraft.font, Component.translatable(LANG + "produced", batches * made.getCount(),
                        made.getHoverName()), center, 52, 0xFFE1B5);
            }
            ItemStack offhand = offhand(view);
            if (!offhand.isEmpty()) {
                int x = graphics.guiWidth() - 28;
                int y = graphics.guiHeight() - 28;
                graphics.fill(x, y, x + OFFHAND_SIZE, y + OFFHAND_SIZE, 0x8C1E140C);
                graphics.renderItem(offhand, x + 1, y + 1);
                graphics.renderItemDecorations(minecraft.font, offhand, x + 1, y + 1);
                if (overOffhand(mouseX, mouseY)) {
                    graphics.renderTooltip(minecraft.font, offhand, mouseX, mouseY);
                }
            }
        }

        private boolean hasIngredients() {
            var player = Minecraft.getInstance().player;
            return player != null && (!offhand(view).isEmpty() || player.getInventory().items.stream()
                    .anyMatch(stack -> !FlourSieve.result(stack, view.level()).isEmpty()));
        }

        private boolean overOffhand(double x, double y) {
            var window = Minecraft.getInstance().getWindow();
            int left = window.getGuiScaledWidth() - 28;
            int top = window.getGuiScaledHeight() - 28;
            return x >= left && x < left + OFFHAND_SIZE && y >= top && y < top + OFFHAND_SIZE;
        }
    }

    static ItemStack offhand(StationView view) {
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = player.getOffhandItem();
        return stack != view.heldStack() && !FlourSieve.result(stack, view.level()).isEmpty() ? stack : ItemStack.EMPTY;
    }
}
