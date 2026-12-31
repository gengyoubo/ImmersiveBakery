package github.com.gengyoubo.immersivebakery.client;

import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import com.renyigesai.bakeries.common.blocks.powder_tank.PowderTankBlock;
import github.com.gengyoubo.immersivebakery.ImmersiveBakery;
import github.com.gengyoubo.immersivebakery.tank.Tank;
import github.com.gengyoubo.immersivebakery.tank.TankContents;
import github.com.gengyoubo.immersivebakery.tank.TankStation;
import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Two to four tanks in a block, each with what it holds. The scene has a place for each: 0 and 1 in front, 2 and 3 behind, from low x
 * to high. Bakeries numbers the tanks the same way, but as the block is turned and not as the player stands.
 */
@EventBusSubscriber(modid = ImmersiveBakery.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class StackedTanksClient implements StationBehavior {
    private static final String TANK = "tank_";
    private static final float CAPTION_SECONDS = 4;
    private static final float LID_PER_SECOND = 4;
    private static final float QUARTER_TURN = 90;

    /** By place, as all here; null where no tank is. */
    private final Tank[] shown = new Tank[Tank.MOST];
    private final AddedItems[] added = new AddedItems[Tank.MOST];
    private final float[] lids = new float[Tank.MOST];

    private StackedTanksClient() {
        Arrays.setAll(added, place -> TankClient.added("_" + place));
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            DiegesisClient.registerBehavior(TankStation.STACKED_ID, view -> new StackedTanksClient());
            DiegesisClient.addBook(TankStation.STACKED_ID, view -> new TankBook());
        });
    }

    @Override
    public void onOpen(StationView view) {
        refresh(view);
        view.showCaption(TankClient.text("stacked"), CAPTION_SECONDS);
    }

    @Override
    public void onSceneReady(StationView view) {
        for (AddedItems items : added) {
            items.setup(view);
        }
        view.node("jars").ifPresent(node -> node.setPainter((pose, buffers, light) -> {
            if (view.isBlockHidden()) {
                for (int place = 0; place < Tank.MOST; place++) {
                    Tank tank = tankAt(view, place);
                    if (tank != null) {
                        float x = (place & 1) == 0 ? 4 : 12;
                        float z = place < 2 ? 4 : 12;
                        float lid = lids[place];
                        TankPainter.drawOneOf(view, tank, x, z, pose, buffers, lid * lid * (3 - 2 * lid));
                        if (TankContents.isFermenting(tank) && added[place].isEmpty()) {
                            pose.pushPose();
                            pose.translate(x - 8, 0, z - 8);
                            TankPainter.drawOver(view, TankContents.fermented(tank), pose, buffers, TankClient.fermented(view, slot(view, place)));
                            pose.popPose();
                        }
                    }
                }
            }
        }));
        refresh(view);
    }

    @Override
    public void tick(StationView view) {
        for (int place = 0; place < Tank.MOST; place++) {
            Tank tank = tankAt(view, place);
            if (tank == null ? shown[place] != null : shown[place] == null || !tank.isSameAs(shown[place])) {
                refresh(view);
                return;
            }
        }
    }

    @Override
    public void frame(StationView view, float deltaSeconds) {
        for (int place = 0; place < Tank.MOST; place++) {
            boolean open = view.isInUse() && shown[place] != null && (!TankContents.isFermenting(shown[place]) || !added[place].isEmpty());
            lids[place] = Mth.clamp(lids[place] + (open ? deltaSeconds : -deltaSeconds) * LID_PER_SECOND, 0, 1);
            added[place].frame(view, deltaSeconds);
        }
    }

    @Override
    public boolean onItemClick(StationView view, String node, ItemStack stack, int button, boolean shift) {
        Tank tank = node.startsWith(TANK) ? tankAt(view, place(node)) : null;
        if (tank == null || TankContents.use(tank, stack) == null) {
            return false;
        }
        send(view, TankStation.ACTION_USE, place(node));
        return true;
    }

    @Override
    public void onEvent(StationView view, SceneEvent event) {
        if (event instanceof SceneEvent.Click click && click.node().startsWith(TANK)) {
            send(view, TankStation.ACTION_TAKE, place(click.node()));
        }
    }

    @Override
    public void onEffect(StationView view, ResourceLocation effect, String node, CompoundTag data) {
        if (TankStation.EFFECT_ADDED.equals(effect)) {
            int slot = data.getInt(TankStation.SLOT);
            for (int place = 0; place < Tank.MOST; place++) {
                if (slot(view, place) == slot) {
                    added[place].add(ItemStack.parseOptional(view.level().registryAccess(), data.getCompound(TankStation.ITEM)));
                }
            }
        }
    }

    private static void send(StationView view, String action, int place) {
        CompoundTag data = new CompoundTag();
        data.putInt(TankStation.SLOT, slot(view, place));
        view.sendAction(action, data);
    }

    private void refresh(StationView view) {
        for (int place = 0; place < Tank.MOST; place++) {
            Tank tank = tankAt(view, place);
            if (tank == null || !TankContents.isFermenting(tank)) {
                TankClient.forget(view, slot(view, place));
            }
            shown[place] = tank;
            view.node(TANK + place).ifPresent(node -> {
                node.setVisible(tank != null);
                node.setEnabled(tank != null);
                if (tank != null) {
                    node.setTooltip(TankClient.told(tank));
                }
            });
        }
        view.setInventoryFilter(stack -> Arrays.stream(shown).anyMatch(tank -> tank != null && TankContents.use(tank, stack) != null));
    }

    private static int place(String node) {
        return Integer.parseInt(node.substring(TANK.length()));
    }

    @Nullable
    private static Tank tankAt(StationView view, int place) {
        int slot = slot(view, place);
        return TankContents.isStacked(view.level().getBlockState(view.pos())) && Tank.isThere(view.level(), view.pos(), slot)
                ? Tank.of(view.level(), view.pos(), slot) : null;
    }

    /** The number Bakeries has for the tank at a place. */
    static int slot(StationView view, int place) {
        var state = view.level().getBlockState(view.pos());
        Direction block = state.hasProperty(PowderTankBlock.FACING) ? state.getValue(PowderTankBlock.FACING) : Direction.NORTH;
        int turns = Math.round((block.toYRot() - view.facing().toYRot()) / QUARTER_TURN);
        int x = (place & 1) == 0 ? -1 : 1;
        int z = place < 2 ? -1 : 1;
        for (int turn = Math.floorMod(turns, 4); turn > 0; turn--) {
            int before = x;
            x = z;
            z = -before;
        }
        return (z > 0 ? 2 : 0) + (x > 0 ? 1 : 0);
    }
}
