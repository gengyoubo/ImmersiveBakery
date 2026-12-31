package github.com.gengyoubo.immersivebakery.client;

import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.client.book.BookPage;
import com.pockyl.diegesis.api.client.book.BookSource;
import com.renyigesai.bakeries.common.blocks.glass_drink_cup.GlassDrinkCupBlockEntity;
import com.renyigesai.bakeries.common.init.BakeriesBlocks;
import github.com.gengyoubo.immersivebakery.cup.CupContents;
import github.com.gengyoubo.immersivebakery.cup.CupStation;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** The cup's book: the drinks mixed in it. */
final class CupBook implements BookSource {
    @Override
    public List<BookPage> pages(StationView view) {
        return CupContents.recipes(view.level()).stream().map(recipe -> new BookPage(recipe.id(),
                recipe.value().getResultItem(view.level().registryAccess()), recipe.value().getInputItems())).toList();
    }

    @Override
    public List<ItemStack> inStation(StationView view) {
        return in(view);
    }

    @Override
    public void picked(StationView view, BookPage page, boolean shift) {
        CompoundTag data = new CompoundTag();
        data.putString(CupStation.RECIPE, page.key().toString());
        view.sendAction(CupStation.ACTION_FILL, data);
    }

    @Override
    public Object current(StationView view) {
        var made = CupContents.made(view.level(), in(view));
        return made == null ? null : made.id();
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
        return new ItemStack(BakeriesBlocks.DRINK_CUP.get());
    }

    @Override
    public String memory() {
        return CupStation.ID.toString();
    }

    private static List<ItemStack> in(StationView view) {
        return view.level().getBlockEntity(view.pos()) instanceof GlassDrinkCupBlockEntity cup ? CupContents.in(cup) : List.of();
    }
}
