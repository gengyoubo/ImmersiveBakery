package github.com.gengyoubo.immersivebakery.toaster;

import net.minecraft.world.item.crafting.RecipeHolder;
import com.pockyl.diegesis.api.Diegesis;
import com.renyigesai.bakeries.common.blocks.toaster.ToasterBlock;
import com.renyigesai.bakeries.common.blocks.toaster.ToasterBlock.State;
import com.renyigesai.bakeries.common.blocks.toaster.ToasterBlockEntity;
import com.renyigesai.bakeries.common.init.BakeriesBlocks;
import github.com.gengyoubo.immersivebakery.ImmersiveBakery;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = ImmersiveBakery.MOD_ID)
public final class ToasterStation {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ImmersiveBakery.MOD_ID, "toaster");
    public static final String SLOT_0 = "slot_0";
    public static final String SLOT_1 = "slot_1";
    public static final String LEVER = "lever";
    public static final String TOTAL_TICKS = "total_ticks";
    public static final String REMAINING_TICKS = "remaining_ticks";

    private static final TagKey<Item> TOASTABLE_BREAD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ImmersiveBakery.MOD_ID, "toastable_bread"));

    private ToasterStation() {
    }

    public static void register() {
        Diegesis.station(ID)
                .block(BakeriesBlocks.TOASTER)
                .openWhen((player, pos, state) -> !player.isShiftKeyDown())
                .exclusive()
                .logic(station -> new ToasterLogic())
                .register();
    }

    public static Optional<CampfireCookingRecipe> findRecipe(ToasterBlockEntity toaster, ItemStack input) {
        return input.is(TOASTABLE_BREAD) ? toaster.getSmokerRecipe(input).map(RecipeHolder::value) : Optional.empty();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void restrictDirectUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof ToasterBlockEntity toaster)) {
            return;
        }
        ItemStack held = event.getItemStack();
        if (toaster.getBlockState().getValue(ToasterBlock.STATE) == State.LIT
                || (!held.isEmpty() && !held.is(TOASTABLE_BREAD) && toaster.getSmokerRecipe(held).isPresent())) {
            event.setUseBlock(TriState.FALSE);
        }
    }
}
