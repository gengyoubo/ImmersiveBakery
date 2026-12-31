package github.com.gengyoubo.immersivebakery.client;

import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.client.book.BookPage;
import com.pockyl.diegesis.api.client.book.BookSource;
import com.renyigesai.bakeries.common.init.BakeriesItems;
import github.com.gengyoubo.immersivebakery.tank.Tank;
import github.com.gengyoubo.immersivebakery.tank.TankContents;
import github.com.gengyoubo.immersivebakery.tank.TankRecipe;
import github.com.gengyoubo.immersivebakery.tank.TankStation;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The tank's book: what it makes, and the bottles that is taken out with. */
final class TankBook implements BookSource {
    @Override
    public List<BookPage> pages(StationView view) {
        return Arrays.stream(TankRecipe.values()).map(recipe -> {
            boolean byHand = recipe.bottles() == 0;
            List<ItemStack> foot = byHand ? List.of() : List.of(new ItemStack(Items.GLASS_BOTTLE));
            Component note = byHand ? Component.translatable("immersive_bakery.book.by_hand")
                    : Component.literal("× " + recipe.bottles());
            return new BookPage(recipe.id(), recipe.product(), recipe.ingredients(), foot, note, null, null);
        }).toList();
    }

    @Override
    public List<ItemStack> inStation(StationView view) {
        if (!isStacked(view)) {
            return TankRecipe.lyingIn(Tank.of(view.level(), view.pos()));
        }
        // What was begun in one tank or another, each only once.
        return Arrays.stream(TankRecipe.values()).flatMap(recipe -> tanks(view).filter(slot -> recipe.isBegunIn(Tank.of(view.level(), view.pos(), slot)))
                .limit(1).boxed()).distinct().flatMap(slot -> TankRecipe.lyingIn(Tank.of(view.level(), view.pos(), slot)).stream()).toList();
    }

    @Override
    public void picked(StationView view, BookPage page, boolean shift) {
        CompoundTag data = new CompoundTag();
        // The server looks for the tank it goes into.
        data.putInt(TankStation.SLOT, tanks(view).findFirst().orElse(0));
        data.putString(TankStation.RECIPE, page.key().toString());
        view.sendAction(TankStation.ACTION_FILL, data);
    }

    @Override
    public Object current(StationView view) {
        if (isStacked(view)) {
            // They make this and that.
            return null;
        }
        return Arrays.stream(TankRecipe.values()).filter(recipe -> recipe.isMadeIn(Tank.of(view.level(), view.pos()))).map(TankRecipe::id).findFirst().orElse(null);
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
        return new ItemStack(BakeriesItems.FERMENTATION_TANK.get());
    }

    @Override
    public String memory() {
        return TankStation.ID.toString();
    }

    private static boolean isStacked(StationView view) {
        return TankContents.isStacked(view.level().getBlockState(view.pos()));
    }

    private static IntStream tanks(StationView view) {
        return IntStream.range(0, Tank.MOST).filter(slot -> Tank.isThere(view.level(), view.pos(), slot));
    }
}
