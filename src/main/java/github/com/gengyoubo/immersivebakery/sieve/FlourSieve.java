package github.com.gengyoubo.immersivebakery.sieve;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.crafting.RecipeHolder;
import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.state.SlotRef;
import com.pockyl.diegesis.api.state.StationSchema;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;
import com.renyigesai.bakeries.common.init.BakeriesItems;
import com.renyigesai.bakeries.common.recipe.FlourSieveRecipe;
import github.com.gengyoubo.immersivebakery.ImmersiveBakery;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A held station: what is put on the sieve is shaken through, one at a time. */
public final class FlourSieve {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ImmersiveBakery.MOD_ID, "flour_sieve");
    public static final SlotRef INPUT = SlotRef.of("mesh", 0);
    public static final int STROKES = 6;
    public static final String STROKE = "stroke";
    public static final String TAKE = "take";
    public static final String PUT = "put";
    public static final String PUT_CARRIED = "put_carried";
    public static final String SLOT = "slot";
    public static final String ONE = "one";
    public static final String DIRECTION = "direction";
    public static final String PROGRESS = "progress";
    public static final String BATCHES = "batches";
    public static final String MADE = "made";
    private static final int TICKS_PER_STROKE = 3;

    private FlourSieve() {
    }

    public static void register() {
        Diegesis.station(ID)
                .heldItem(BakeriesItems.FLOUR_SIEVE)
                .openWhenHeld((player, hand, stack) -> !player.isShiftKeyDown())
                .schema(StationSchema.builder().slots(INPUT.group(), 1).build())
                .logic(station -> new Sifting())
                .register();
    }

    public static Optional<RecipeHolder<FlourSieveRecipe>> recipe(ItemStack ingredient, Level level) {
        // Bakeries' matches() is for the server only.
        return ingredient.isEmpty() ? Optional.empty() : level.getRecipeManager().getAllRecipesFor(FlourSieveRecipe.Type.INSTANCE).stream()
                .filter(recipe -> !recipe.value().getIngredients().isEmpty() && recipe.value().getIngredients().get(0).test(ingredient))
                .findFirst();
    }

    public static ItemStack result(ItemStack ingredient, Level level) {
        return recipe(ingredient, level).map(recipe -> recipe.value().getResultItem(level.registryAccess()).copy()).orElse(ItemStack.EMPTY);
    }

    private static final class Sifting implements StationLogic {
        private long nextStroke;

        @Override
        public void onOpen(StationContext station, Player player) {
            nextStroke = 0;
            station.state().setData(new CompoundTag());
        }

        @Override
        public void onClose(StationContext station, Player player) {
            // Diegesis returns the unkept mesh slot. Progress and the last visual result belong only to this session.
            station.state().setData(new CompoundTag());
        }

        @Override
        public void onCustomAction(StationContext station, Player player, String action, CompoundTag data) {
            if (station.heldStack().isEmpty()) {
                return;
            }
            switch (action) {
                case STROKE -> stroke(station, player, data.getInt(DIRECTION));
                case TAKE -> giveBack(station, player);
                case PUT -> {
                    if (data.contains(SLOT, Tag.TAG_INT)) {
                        int slot = data.getInt(SLOT);
                        if (slot >= 0 && (slot < Inventory.INVENTORY_SIZE || slot == Inventory.SLOT_OFFHAND)) {
                            put(station, player, player.getInventory().getItem(slot), data.getBoolean(ONE));
                        }
                    }
                }
                case PUT_CARRIED -> {
                    ItemStack carried = player.inventoryMenu.getCarried();
                    put(station, player, carried, data.getBoolean(ONE));
                    if (carried.isEmpty()) {
                        player.inventoryMenu.setCarried(ItemStack.EMPTY);
                    }
                }
                default -> { }
            }
        }

        private void put(StationContext station, Player player, ItemStack stack, boolean one) {
            if (stack == station.heldStack() || result(stack, station.level()).isEmpty()) {
                return;
            }
            ItemStack input = station.state().getItem(INPUT);
            boolean replace = !input.isEmpty() && !ItemStack.isSameItemSameComponents(input, stack);
            int room = stack.getMaxStackSize() - (replace ? 0 : input.getCount());
            int moved = Math.min(one ? 1 : stack.getCount(), room);
            if (moved <= 0) {
                return;
            }
            ItemStack put = stack.split(moved);
            if (replace) {
                giveBack(station, player);
            } else if (!input.isEmpty()) {
                put.grow(input.getCount());
            }
            station.state().setItem(INPUT, put);
        }

        private void giveBack(StationContext station, Player player) {
            ItemStack input = station.state().getItem(INPUT);
            if (!input.isEmpty()) {
                station.state().setItem(INPUT, ItemStack.EMPTY);
                player.getInventory().placeItemBackInInventory(input);
                CompoundTag state = station.state().data();
                state.remove(PROGRESS);
                station.state().setData(state);
            }
        }

        private void stroke(StationContext station, Player player, int direction) {
            CompoundTag state = station.state().data();
            long now = station.level().getGameTime();
            if ((direction != -1 && direction != 1) || now < nextStroke || direction == state.getInt(DIRECTION)) {
                return;
            }
            state.putInt(DIRECTION, direction);
            nextStroke = now + TICKS_PER_STROKE;
            ItemStack input = station.state().getItem(INPUT);
            ItemStack made = result(input, station.level());
            if (!made.isEmpty()) {
                int progress = state.getInt(PROGRESS) + 1;
                if (progress == STROKES) {
                    state.putInt(BATCHES, state.getInt(BATCHES) + 1);
                    state.put(MADE, made.save(player.registryAccess()));
                    station.state().setItem(INPUT, input.copyWithCount(input.getCount() - 1));
                    station.heldHand().ifPresent(hand ->
                            station.heldStack().hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand)));
                    player.getInventory().placeItemBackInInventory(made);
                    progress = 0;
                }
                state.putInt(PROGRESS, progress);
            }
            station.state().setData(state);
        }
    }
}
