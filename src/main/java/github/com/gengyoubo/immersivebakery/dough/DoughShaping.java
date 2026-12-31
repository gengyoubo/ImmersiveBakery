package github.com.gengyoubo.immersivebakery.dough;

import com.renyigesai.bakeries.common.init.BakeriesRecipeTypes;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import com.renyigesai.bakeries.common.recipe.DoughCraftingRecipe;
import github.com.gengyoubo.immersivebakery.ImmersiveBakery;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** What a dough can be shaped into, by Bakeries' own recipes and in its order. */
public final class DoughShaping {
    /** Products that are rolled out before they are shaped; all others are shaped from the lump. */
    public static final TagKey<Item> ROLLED_FLAT = ItemTags.create(
            ResourceLocation.fromNamespaceAndPath(ImmersiveBakery.MOD_ID, "rolled_flat"));

    private DoughShaping() {
    }

    public static List<RecipeHolder<DoughCraftingRecipe>> recipes(Level level, ItemStack dough) {
        return dough.isEmpty() ? List.of()
                : level.getRecipeManager().getRecipesFor(BakeriesRecipeTypes.DOUGH_CRAFTING_TYPE.get(), new SingleRecipeInput(dough), level);
    }

    @Nullable
    public static RecipeHolder<DoughCraftingRecipe> recipe(Level level, ItemStack dough, @Nullable ResourceLocation id) {
        return recipes(level, dough).stream().filter(recipe -> recipe.id().equals(id)).findFirst().orElse(null);
    }

    /** What one piece of the dough gives; perfectly fermented dough gives more. */
    public static ItemStack product(Level level, ItemStack dough, RecipeHolder<DoughCraftingRecipe> recipe) {
        ItemStack product = recipe.value().assemble(new SingleRecipeInput(dough.copy()), level.registryAccess());
        return product.isItemEnabled(level.enabledFeatures()) ? product : ItemStack.EMPTY;
    }

    /** Makes of one piece of the dough what that gives, in stacks; nothing when it does not fit in that many slots. */
    public static List<ItemStack> shape(Level level, ItemStack dough, RecipeHolder<DoughCraftingRecipe> recipe, int slots) {
        ItemStack product = product(level, dough, recipe);
        if (product.isEmpty()) {
            return List.of();
        }
        List<ItemStack> products = new ArrayList<>();
        for (int left = product.getCount(); left > 0; left -= product.getMaxStackSize()) {
            products.add(product.copyWithCount(Math.min(left, product.getMaxStackSize())));
        }
        if (products.size() > slots) {
            return List.of();
        }
        dough.shrink(1);
        return products;
    }
}
