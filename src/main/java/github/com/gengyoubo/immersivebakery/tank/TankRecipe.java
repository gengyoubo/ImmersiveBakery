package github.com.gengyoubo.immersivebakery.tank;

import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.minecraft.world.item.alchemy.PotionContents;
import com.renyigesai.bakeries.common.blocks.MilkTankBlock;
import com.renyigesai.bakeries.common.init.BakeriesItems;
import github.com.gengyoubo.immersivebakery.ImmersiveBakery;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

/** What Bakeries' tank makes, which is written in its blocks and not in recipe files. Ingredients go in in this order. */
public enum TankRecipe {
    YEAST(() -> new ItemStack(BakeriesItems.BOTTLE_YEAST.get(), 3), 3) {
        @Override
        public List<Ingredient> ingredients() {
            Ingredient flour = Ingredient.of(TankContents.FLOUR);
            return List.of(flour, flour, flour, DataComponentIngredient.of(true, water()));
        }

        @Override
        public boolean isMadeIn(Tank tank) {
            return TankContents.isYeast(tank) || TankContents.hasFlour(tank);
        }
    },
    CHEESE(() -> new ItemStack(BakeriesItems.CHEESE_CUBE.get(), 4), 0) {
        @Override
        public List<Ingredient> ingredients() {
            return List.of(Ingredient.of(Items.MILK_BUCKET), Ingredient.of(TankContents.SALT));
        }

        @Override
        public boolean isMadeIn(Tank tank) {
            return TankContents.isCheese(tank) || TankContents.isMilk(tank);
        }
    },
    /** A bucket of milk by the bottle. */
    MILK(() -> new ItemStack(BakeriesItems.BOTTLE_MILK.get(), 3), 3) {
        @Override
        public List<Ingredient> ingredients() {
            return List.of(Ingredient.of(Items.MILK_BUCKET));
        }

        @Override
        public boolean isMadeIn(Tank tank) {
            return TankContents.isMilk(tank) && !TankContents.isFermenting(tank);
        }
    };

    private final Supplier<ItemStack> product;
    private final int bottles;

    TankRecipe(Supplier<ItemStack> product, int bottles) {
        this.product = product;
        this.bottles = bottles;
    }

    @Nullable
    public static TankRecipe byId(@Nullable ResourceLocation id) {
        return Arrays.stream(values()).filter(recipe -> recipe.id().equals(id)).findFirst().orElse(null);
    }

    public ResourceLocation id() {
        return ResourceLocation.fromNamespaceAndPath(ImmersiveBakery.MOD_ID, "fermentation_tank/" + name().toLowerCase(Locale.ROOT));
    }

    public ItemStack product() {
        return product.get();
    }

    /** How many glass bottles it takes to get it out; without any it comes out by hand. */
    public int bottles() {
        return bottles;
    }

    public abstract List<Ingredient> ingredients();

    /** Whether the tank makes this, or has made it. */
    public abstract boolean isMadeIn(Tank tank);

    /** What went into the tank and still lies there as it was. */
    public static List<ItemStack> lyingIn(Tank tank) {
        List<ItemStack> in = new ArrayList<>();
        if (TankContents.isPlain(tank)) {
            if (!tank.powder().isEmpty()) {
                in.add(tank.powder().copy());
            }
        } else if (TankContents.isYeast(tank) && TankContents.isFermenting(tank)) {
            // Which flour it was is not kept.
            in.add(new ItemStack(BakeriesItems.WHOLE_WHEAT_FLOUR.get(), TankContents.FLOUR_FOR_YEAST));
            in.add(water());
        } else if (TankContents.isMilk(tank) && tank.state().getValue(MilkTankBlock.MILK) == TankContents.MOST_MILK) {
            in.add(new ItemStack(Items.MILK_BUCKET));
            if (TankContents.isFermenting(tank)) {
                in.add(new ItemStack(BakeriesItems.SALT.get()));
            }
        }
        return in;
    }

    /** Whether the tank at hand is already on the way to this, and what is in it may go on. */
    public boolean isBegunIn(Tank tank) {
        // Water would use up all of the flour, which is rather kept there when another tank will do.
        return isMadeIn(tank) && !TankContents.isFermenting(tank) && !TankContents.isYeast(tank) && !TankContents.isCheese(tank)
                && (!TankContents.isStacked(tank.state()) || tank.powder().getCount() <= TankContents.FLOUR_FOR_YEAST);
    }

    /** The number of the tank in a block that this is best made in with what the inventory has; -1 without any. */
    int tankFor(Level level, BlockPos pos, Container inventory) {
        int empty = -1;
        for (int slot = 0; slot < Tank.MOST; slot++) {
            if (Tank.isThere(level, pos, slot)) {
                Tank tank = Tank.of(level, pos, slot);
                boolean begun = isBegunIn(tank);
                if (begun || TankContents.isPlain(tank) && tank.powder().isEmpty()) {
                    List<Integer> missing = missingFrom(tank, inventory);
                    if (missing != null && !missing.isEmpty()) {
                        if (begun) {
                            return slot;
                        }
                        empty = empty < 0 ? slot : empty;
                    }
                }
            }
        }
        return empty;
    }

    /** The slots to take what is still missing from, one item each and in order; null when not all of it is there or fits in. */
    @Nullable
    public List<Integer> missingFrom(Tank tank, Container inventory) {
        List<ItemStack> in = lyingIn(tank);
        int[] left = new int[inventory.getContainerSize()];
        Arrays.setAll(left, slot -> inventory.getItem(slot).getCount());
        List<Integer> slots = new ArrayList<>();
        Tank filled = tank;
        for (Ingredient ingredient : ingredients()) {
            ItemStack there = in.stream().filter(stack -> !stack.isEmpty() && ingredient.test(stack)).findFirst().orElse(ItemStack.EMPTY);
            if (!there.isEmpty()) {
                there.shrink(1);
                continue;
            }
            int from = -1;
            for (int slot = 0; slot < left.length && from < 0; slot++) {
                // Not every flour goes to the one that is in there.
                from = left[slot] > 0 && ingredient.test(inventory.getItem(slot)) && TankContents.use(filled, inventory.getItem(slot)) != null
                        ? slot : -1;
            }
            var change = from < 0 ? null : TankContents.use(filled, inventory.getItem(from));
            if (change == null || !change.given()) {
                return null;
            }
            left[from]--;
            slots.add(from);
            filled = change.tank();
        }
        return slots;
    }

    private static ItemStack water() {
        return PotionContents.createItemStack(Items.POTION, Potions.WATER);
    }
}
