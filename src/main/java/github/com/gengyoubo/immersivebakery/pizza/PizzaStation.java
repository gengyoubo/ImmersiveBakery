package github.com.gengyoubo.immersivebakery.pizza;

import net.minecraft.core.component.DataComponents;
import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.state.ControlSpec;
import com.pockyl.diegesis.api.state.StationSchema;
import com.pockyl.diegesis.api.state.StationState;
import com.pockyl.diegesis.api.station.StationType.Orientation;
import com.renyigesai.bakeries.common.blocks.pizza.PizzaFlatbreadBlock;
import com.renyigesai.bakeries.common.init.BakeriesBlocks;
import com.renyigesai.bakeries.common.items.StoneKilnShovelItem;
import github.com.gengyoubo.immersivebakery.ImmersiveBakery;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A pizza flatbread made into a raw pizza: a tomato is put on and spread into sauce, toppings laid on, a cheese grated over it all; then
 * it is a raw pizza, or one taken up with the peel.
 */
public final class PizzaStation {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ImmersiveBakery.MOD_ID, "pizza");
    public static final TagKey<Item> TOMATO = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "crops/tomato"));
    public static final TagKey<Item> CHEESE = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "cheese"));
    public static final TagKey<Item> NOT_ON_PIZZA = ItemTags.create(ResourceLocation.fromNamespaceAndPath("bakeries", "not_pizza_ingredients"));
    /** What is on the cursor goes on: the tomato, a topping, the cheese to grate, or the peel takes the pizza. */
    public static final String ACTION_PUT = "put";
    /** The last topping comes off again. */
    public static final String ACTION_TAKE = "take";
    /** The tomato is spread all over: it is sauce now. */
    public static final String ACTION_SAUCED = "sauced";
    /** The cheese is grated over it. */
    public static final String ACTION_GRATED = "grated";
    /** A tomato, a cheese lies ready to be spread, grated. */
    public static final String TOMATO_ON = "tomato";
    public static final String CHEESE_ON = "cheese";
    public static final int MOST_TOPPINGS = 4;

    private PizzaStation() {
    }

    public static void register() {
        Diegesis.station(ID)
                .block(BakeriesBlocks.PIZZA_FLATBREAD)
                .orientation(Orientation.BLOCK_OPPOSITE)
                // The peel takes it up as in Bakeries.
                .openWhen((player, pos, state) -> !player.isShiftKeyDown() && !(player.getMainHandItem().getItem() instanceof StoneKilnShovelItem))
                .exclusive()
                .schema(StationSchema.builder()
                        .control(TOMATO_ON, ControlSpec.toggle(false).locked())
                        .control(CHEESE_ON, ControlSpec.toggle(false).locked())
                        .build())
                .logic(PizzaLogic::new)
                .register();
    }

    public static boolean isOn(StationState state, String control) {
        return state.getControl(control) > 0;
    }

    public static boolean isSauced(BlockState state) {
        return state.hasProperty(PizzaFlatbreadBlock.SAUCE) && state.getValue(PizzaFlatbreadBlock.SAUCE);
    }

    /** As Bakeries takes toppings. */
    public static boolean isTopping(ItemStack stack) {
        return stack.has(DataComponents.FOOD) && !stack.is(NOT_ON_PIZZA) && !stack.is(CHEESE);
    }
}
