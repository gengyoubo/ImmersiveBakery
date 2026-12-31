package github.com.gengyoubo.immersivebakery.client;

import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import com.renyigesai.bakeries.common.blocks.MilkTankBlock;
import com.renyigesai.bakeries.common.init.BakeriesItems;
import github.com.gengyoubo.immersivebakery.ImmersiveBakery;
import github.com.gengyoubo.immersivebakery.tank.Tank;
import github.com.gengyoubo.immersivebakery.tank.TankContents;
import github.com.gengyoubo.immersivebakery.tank.TankStation;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = ImmersiveBakery.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TankClient implements StationBehavior {
    private static final String LANG = "immersive_bakery.fermentation_tank.";
    private static final float CAPTION_SECONDS = 4;
    private static final float LID_PER_SECOND = 4;
    static final AddedItems.Place MOUTH = new AddedItems.Place(3.8F, 4, -4, 2.7F, 2.7F, 13.5F, 1);

    /** A tank ferments for some 70 seconds on average. */
    private static final float FERMENTING_TICKS = 900;
    private static final float FERMENTED_MOST = 0.92F;
    /** Since when tanks were seen fermenting. */
    private static final Map<Level, Map<Place, Long>> FERMENTING = new WeakHashMap<>();

    private record Place(BlockPos pos, int slot) {
    }

    private final AddedItems added = added("");
    private float lid;
    @Nullable
    private Tank shown;

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            DiegesisClient.registerBehavior(TankStation.ID, view -> new TankClient());
            DiegesisClient.addBook(TankStation.ID, view -> new TankBook());
        });
    }

    /** Whether the scene draws the tank, which then must not draw itself: only its block model is hidden for it. */
    public static boolean draws(BlockPos pos) {
        return DiegesisClient.station(pos).filter(view -> (view.type().id().equals(TankStation.ID)
                || view.type().id().equals(TankStation.STACKED_ID)) && view.isBlockHidden()).isPresent();
    }

    @Override
    public void onOpen(StationView view) {
        shown = null;
        tick(view);
    }

    @Override
    public void onSceneReady(StationView view) {
        added.setup(view);
        shown = null;
        view.node("jar").ifPresent(node -> node.setPainter((pose, buffers, light) -> {
            if (view.isBlockHidden()) {
                Tank tank = Tank.of(view.level(), view.pos());
                TankPainter.draw(view, tank.state(), pose, buffers, lid * lid * (3 - 2 * lid));
                if (TankContents.isFermenting(tank) && added.isEmpty()) {
                    TankPainter.drawOver(view, TankContents.fermented(tank), pose, buffers, fermented(view, 0));
                }
            }
        }));
    }

    @Override
    public void tick(StationView view) {
        Tank tank = Tank.of(view.level(), view.pos());
        if (shown == null || !tank.isSameAs(shown)) {
            if (shown != null || !TankContents.isFermenting(tank)) {
                forget(view, 0);
            }
            shown = tank;
            refresh(view, tank);
        }
    }

    @Override
    public void frame(StationView view, float deltaSeconds) {
        boolean open = view.isInUse() && shown != null && (!TankContents.isFermenting(shown) || !added.isEmpty());
        lid = Mth.clamp(lid + (open ? deltaSeconds : -deltaSeconds) * LID_PER_SECOND, 0, 1);
        added.frame(view, deltaSeconds);
    }

    @Override
    public boolean onItemClick(StationView view, String node, ItemStack stack, int button, boolean shift) {
        if (!"tank".equals(node) || TankContents.use(Tank.of(view.level(), view.pos()), stack) == null) {
            return false;
        }
        view.sendAction(TankStation.ACTION_USE, new CompoundTag());
        return true;
    }

    @Override
    public void onEvent(StationView view, SceneEvent event) {
        if (event instanceof SceneEvent.Click click && "tank".equals(click.node())) {
            view.sendAction(TankStation.ACTION_TAKE, new CompoundTag());
        }
    }

    @Override
    public void onEffect(StationView view, ResourceLocation effect, String node, CompoundTag data) {
        if (TankStation.EFFECT_ADDED.equals(effect)) {
            added.add(ItemStack.parseOptional(view.level().registryAccess(), data.getCompound(TankStation.ITEM)));
        }
    }

    /**
     * How far the tank looks fermented. Nothing knows how far it is, as it all happens at once at a random moment; so it looks the
     * further the longer it has been seen fermenting.
     */
    static float fermented(StationView view, int slot) {
        long since = FERMENTING.computeIfAbsent(view.level(), level -> new HashMap<>())
                .computeIfAbsent(new Place(view.pos(), slot), place -> view.level().getGameTime());
        return FERMENTED_MOST * (1 - (float) Math.exp(-(view.level().getGameTime() - since) / FERMENTING_TICKS));
    }

    /** It does not ferment, or anew. */
    static void forget(StationView view, int slot) {
        FERMENTING.getOrDefault(view.level(), new HashMap<>()).remove(new Place(view.pos(), slot));
    }

    static AddedItems added(String suffix) {
        return new AddedItems(suffix, MOUTH, TankClient::isVessel, vessel -> FoodColors.liquid(liquid(vessel)));
    }

    private static ItemStack liquid(ItemStack vessel) {
        return new ItemStack(vessel.is(Items.POTION) ? Items.WATER_BUCKET : Items.MILK_BUCKET);
    }

    private static boolean isVessel(ItemStack stack) {
        return stack.is(Items.POTION) || stack.is(Items.MILK_BUCKET) || stack.is(BakeriesItems.BOTTLE_MILK.get());
    }

    private void refresh(StationView view, Tank tank) {
        view.setInventoryFilter(stack -> TankContents.use(tank, stack) != null);
        Component told = told(tank);
        view.node("tank").ifPresent(node -> node.setTooltip(told));
        if (view.isFocused()) {
            view.showCaption(told, CAPTION_SECONDS);
        }
    }

    static Component told(Tank tank) {
        if (TankContents.isCheese(tank)) {
            return text("cheese");
        }
        if (TankContents.isFermenting(tank)) {
            return text("fermenting");
        }
        if (TankContents.isYeast(tank)) {
            return text("yeast", TankContents.yeast(tank));
        }
        if (TankContents.isMilk(tank)) {
            int milk = tank.state().getValue(MilkTankBlock.MILK);
            return text(milk < TankContents.MOST_MILK ? "milk" : "milk_full", milk, TankContents.MOST_MILK);
        }
        if (!TankContents.isPlain(tank)) {
            return Component.empty();
        }
        if (tank.powder().isEmpty()) {
            return text("empty");
        }
        if (!TankContents.hasFlour(tank)) {
            return text("powder", tank.powder().getHoverName(), tank.powder().getCount(), TankContents.MOST_POWDER);
        }
        Component name = tank.powder().getHoverName();
        int count = tank.powder().getCount();
        return count < TankContents.FLOUR_FOR_YEAST ? text("flour", name, count, TankContents.FLOUR_FOR_YEAST)
                : text(count == TankContents.FLOUR_FOR_YEAST ? "flour_enough" : "flour_plenty", name, count, TankContents.MOST_POWDER);
    }

    static MutableComponent text(String key, Object... with) {
        return Component.translatable(LANG + key, with);
    }
}
