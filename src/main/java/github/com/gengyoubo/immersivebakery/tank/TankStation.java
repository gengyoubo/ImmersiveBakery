package github.com.gengyoubo.immersivebakery.tank;

import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.station.StationType.Orientation;
import com.renyigesai.bakeries.common.init.BakeriesBlocks;
import com.renyigesai.bakeries.common.init.BakeriesItems;
import github.com.gengyoubo.immersivebakery.ImmersiveBakery;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/** Bakeries' fermentation tank, whatever is in it: powder is in the plain one, any other content is a block of its own. */
public final class TankStation {
    public static final ResourceLocation ID = id("fermentation_tank");
    /** Several tanks in a block, each for itself. */
    public static final ResourceLocation STACKED_ID = id("fermentation_tanks");
    /** Something went in; data: {@link #ITEM}, {@link #SLOT}. */
    public static final ResourceLocation EFFECT_ADDED = id("tank_added");
    public static final String ITEM = "item";
    /** The number of the tank in its block, which all actions tell; 0 when left out. */
    public static final String SLOT = "slot";
    /** One of what is on the cursor goes in or is filled. */
    public static final String ACTION_USE = "use";
    /** With an empty hand: cheese or one powder comes out, or a bottle from the inventory is filled with yeast. */
    public static final String ACTION_TAKE = "take";
    /** A recipe picked in the book; data: {@link #RECIPE}, its id. */
    public static final String ACTION_FILL = "fill";
    public static final String RECIPE = "recipe";

    private TankStation() {
    }

    public static void register() {
        Diegesis.station(ID)
                .block(BakeriesBlocks.POWDER_TANK)
                .block(BakeriesBlocks.MILk_TANK)
                .block(BakeriesBlocks.YEAST_TANK)
                .block(BakeriesBlocks.CHEESE_TANK)
                .when(state -> !TankContents.isStacked(state))
                .orientation(Orientation.PLAYER)
                .openWhen((player, pos, state) -> !player.isShiftKeyDown() && !usesItem(player, new Tank(state)))
                .exclusive()
                .hidesBlock()
                .logic(TankLogic::new)
                .register();
        Diegesis.station(STACKED_ID)
                .block(BakeriesBlocks.POWDER_TANK)
                .when(TankContents::isStacked)
                .orientation(Orientation.PLAYER)
                .openWhen((player, pos, state) -> !player.isShiftKeyDown() && !usesItem(player, new Tank(state))
                        && !StackedTanks.playsNotes(player.getMainHandItem(), player.level(), pos))
                .exclusive()
                .hidesBlock()
                .logic(TankLogic::new)
                .register();
    }

    /** What is done is taken out directly and another tank is put next to a plain one, as in Bakeries. */
    private static boolean usesItem(Player player, Tank tank) {
        return TankContents.isCheese(tank) || TankContents.yeast(tank) > 0 && player.getMainHandItem().is(Items.GLASS_BOTTLE)
                || TankContents.isPlain(tank) && player.getMainHandItem().is(BakeriesItems.FERMENTATION_TANK.get());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ImmersiveBakery.MOD_ID, path);
    }
}
