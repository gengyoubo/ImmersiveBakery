package github.com.gengyoubo.immersivebakery.client;

import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.client.book.BookPage;
import com.pockyl.diegesis.api.client.book.BookSource;
import com.renyigesai.bakeries.init.BakeriesItems;
import com.renyigesai.bakeries.recipe.flour_sieve.FlourSieveRecipe;
import github.com.gengyoubo.immersivebakery.sieve.FlourSieve;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** The sieve's book: what can be sifted and which ingredient to place on the mesh. */
final class FlourSieveBook implements BookSource {
    @Override
    public List<BookPage> pages(StationView view) {
        return view.level().getRecipeManager().getAllRecipesFor(FlourSieveRecipe.Type.INSTANCE).stream()
                .map(recipe -> new BookPage(recipe.getId(), recipe.getResultItem(view.level().registryAccess()).copy(),
                        recipe.getIngredients()))
                .toList();
    }

    @Override
    public List<ItemStack> inStation(StationView view) {
        return List.of(view.state().getItem(FlourSieve.INPUT), FlourSieveClient.offhand(view));
    }

    @Override
    public void picked(StationView view, BookPage page, boolean shift) {
        var player = Minecraft.getInstance().player;
        if (player == null || page.ingredients().isEmpty()) {
            return;
        }
        var ingredient = page.ingredients().get(0);
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack != view.heldStack() && ingredient.test(stack)) {
                FlourSieveClient.put(view, slot, false);
                return;
            }
        }
        if (ingredient.test(FlourSieveClient.offhand(view))) {
            FlourSieveClient.put(view, Inventory.SLOT_OFFHAND, false);
        }
    }

    @Override
    public Object current(StationView view) {
        return FlourSieve.recipe(view.state().getItem(FlourSieve.INPUT), view.level()).map(FlourSieveRecipe::getId).orElse(null);
    }

    @Override
    public boolean openByDefault() {
        return true;
    }

    @Override
    public boolean hasFilter() {
        return true;
    }

    @Override
    public ItemStack filterIcon() {
        return new ItemStack(BakeriesItems.FLOUR_SIEVE.get());
    }

    @Override
    public String memory() {
        return FlourSieve.ID.toString();
    }
}
