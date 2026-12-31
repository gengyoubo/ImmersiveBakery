package github.com.gengyoubo.immersivebakery.tank;

import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.core.component.DataComponents;
import com.renyigesai.bakeries.common.blocks.MilkTankBlock;
import com.renyigesai.bakeries.common.blocks.YeastTankBlock;
import com.renyigesai.bakeries.common.blocks.powder_tank.PowderTankBlock;
import com.renyigesai.bakeries.common.init.BakeriesBlocks;
import com.renyigesai.bakeries.common.init.BakeriesItems;
import com.renyigesai.bakeries.common.utils.PowderRegistry;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.state.BlockState;

/** What Bakeries' tanks take and give. */
public final class TankContents {
    public static final TagKey<Item> SALT = tag("salt");
    /** What yeast is made of. */
    public static final TagKey<Item> FLOUR = tag("flours/wheat");
    public static final int FLOUR_FOR_YEAST = 3;
    public static final int MOST_POWDER = 64;
    public static final int MOST_MILK = 3;

    private TankContents() {
    }

    /**
     * What one item does to a tank.
     *
     * @param tank     the tank afterwards
     * @param returned what the player gets for the item
     * @param given    whether the item is used up on it, rather than filled
     */
    public record Change(Tank tank, ItemStack returned, boolean given, SoundEvent sound) {
    }

    /** What happens when one of these goes to the tank; null when the tank has no use for it. */
    @Nullable
    public static Change use(Tank tank, ItemStack stack) {
        if (isPlain(tank)) {
            return usePlain(tank, stack);
        }
        BlockState state = tank.state();
        if (isMilk(tank)) {
            int milk = state.getValue(MilkTankBlock.MILK);
            if (state.getValue(MilkTankBlock.SALT)) {
                // Bakeries has no tank of less milk with salt in it.
                return null;
            }
            if (stack.is(Items.GLASS_BOTTLE)) {
                return new Change(milk > 1 ? new Tank(state.setValue(MilkTankBlock.MILK, milk - 1)) : empty(),
                        new ItemStack(BakeriesItems.BOTTLE_MILK.get()), false, SoundEvents.BOTTLE_FILL);
            }
            if (milk < MOST_MILK && stack.is(BakeriesItems.BOTTLE_MILK.get())) {
                return new Change(new Tank(state.setValue(MilkTankBlock.MILK, milk + 1)), new ItemStack(Items.GLASS_BOTTLE), true,
                        SoundEvents.BOTTLE_EMPTY);
            }
            return milk == MOST_MILK && stack.is(SALT)
                    ? new Change(new Tank(state.setValue(MilkTankBlock.SALT, true)), ItemStack.EMPTY, true, SoundEvents.SAND_PLACE) : null;
        }
        if (yeast(tank) > 0 && stack.is(Items.GLASS_BOTTLE)) {
            int yeast = yeast(tank);
            return new Change(yeast > 1 ? new Tank(state.setValue(YeastTankBlock.YEAST, yeast - 1)) : empty(),
                    new ItemStack(BakeriesItems.BOTTLE_YEAST.get()), false, SoundEvents.BOTTLE_FILL);
        }
        return null;
    }

    @Nullable
    private static Change usePlain(Tank tank, ItemStack stack) {
        ItemStack powder = tank.powder();
        if (PowderRegistry.isPowder(stack)) {
            // Bakeries keeps the item only.
            return powder.isEmpty() || powder.is(stack.getItem()) && powder.getCount() < MOST_POWDER
                    ? new Change(tank.withPowder(new ItemStack(stack.getItem(), powder.getCount() + 1)), ItemStack.EMPTY, true, SoundEvents.SAND_PLACE)
                    : null;
        }
        if (stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) {
            // Whatever flour is in there goes into it, as in Bakeries.
            return isEnoughFlour(tank) ? new Change(new Tank(BakeriesBlocks.YEAST_TANK.get().defaultBlockState().setValue(YeastTankBlock.YEAST, 0)),
                    new ItemStack(Items.GLASS_BOTTLE), true, SoundEvents.BOTTLE_EMPTY) : null;
        }
        return powder.isEmpty() && stack.is(Items.MILK_BUCKET)
                ? new Change(new Tank(BakeriesBlocks.MILk_TANK.get().defaultBlockState()), new ItemStack(Items.BUCKET), true, SoundEvents.BUCKET_EMPTY)
                : null;
    }

    /** Cheese comes out by hand. */
    public static boolean isCheese(Tank tank) {
        return tank.state().is(BakeriesBlocks.CHEESE_TANK.get());
    }

    /** The tank with yeast, or with what is becoming it. */
    public static boolean isYeast(Tank tank) {
        return tank.state().is(BakeriesBlocks.YEAST_TANK.get());
    }

    /** A tank that is empty or holds powder, alone or one of several in its block. */
    public static boolean isPlain(Tank tank) {
        return tank.state().is(BakeriesBlocks.POWDER_TANK.get());
    }

    /** Whether it is a block of several tanks, or was. */
    public static boolean isStacked(BlockState state) {
        return state.hasProperty(PowderTankBlock.STACKED) && state.getValue(PowderTankBlock.STACKED);
    }

    public static boolean isMilk(Tank tank) {
        return tank.state().is(BakeriesBlocks.MILk_TANK.get());
    }

    /** All that it needs is in, and what it makes takes its time. */
    public static boolean isFermenting(Tank tank) {
        return isYeast(tank) ? yeast(tank) == 0 : isMilk(tank) && tank.state().getValue(MilkTankBlock.SALT);
    }

    /** What a fermenting tank becomes. */
    public static BlockState fermented(Tank tank) {
        return (isMilk(tank) ? BakeriesBlocks.CHEESE_TANK : BakeriesBlocks.YEAST_TANK).get().defaultBlockState();
    }

    /** How many bottles of yeast are in it. */
    public static int yeast(Tank tank) {
        return isYeast(tank) ? tank.state().getValue(YeastTankBlock.YEAST) : 0;
    }

    /** Whether it holds flour that yeast is made of, however much. */
    public static boolean hasFlour(Tank tank) {
        return isPlain(tank) && tank.powder().is(FLOUR);
    }

    public static boolean isEnoughFlour(Tank tank) {
        return hasFlour(tank) && tank.powder().getCount() >= FLOUR_FOR_YEAST;
    }

    public static Tank empty() {
        return new Tank(BakeriesBlocks.POWDER_TANK.get().defaultBlockState());
    }

    private static TagKey<Item> tag(String path) {
        return ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", path));
    }
}
