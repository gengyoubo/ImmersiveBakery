package github.com.gengyoubo.immersivebakery.tank;

import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;
import com.renyigesai.bakeries.common.init.BakeriesItems;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

final class TankLogic implements StationLogic {
    private static final int CHEESE = 4;

    TankLogic(StationContext station) {
    }

    @Override
    public void onCustomAction(StationContext station, Player player, String action, CompoundTag data) {
        if (!player.mayBuild() || !player.level().mayInteract(player, station.pos())) {
            return;
        }
        int slot = data.getInt(TankStation.SLOT);
        if (!Tank.isThere(station.level(), station.pos(), slot)) {
            return;
        }
        switch (action) {
            case TankStation.ACTION_USE -> useCarried(station, player, slot);
            case TankStation.ACTION_TAKE -> take(station, player, slot);
            case TankStation.ACTION_FILL -> fill(station, player, TankRecipe.byId(ResourceLocation.tryParse(data.getString(TankStation.RECIPE))));
            default -> { }
        }
    }

    /** All that a recipe still lacks goes in from the inventory. */
    private static void fill(StationContext station, Player player, @Nullable TankRecipe recipe) {
        var inventory = player.getInventory();
        int into = recipe == null ? -1 : recipe.tankFor(station.level(), station.pos(), inventory);
        List<Integer> slots = into < 0 ? null : recipe.missingFrom(tank(station, into), inventory);
        if (slots == null) {
            return;
        }
        for (int slot : slots) {
            ItemStack one = inventory.getItem(slot).copyWithCount(1);
            var change = TankContents.use(tank(station, into), one);
            if (change == null) {
                return;
            }
            if (!player.getAbilities().instabuild) {
                inventory.removeItem(slot, 1);
            }
            give(player, change.returned());
            apply(station, change, one, into);
        }
        inventory.setChanged();
    }

    private static void useCarried(StationContext station, Player player, int slot) {
        ItemStack carried = player.inventoryMenu.getCarried();
        var change = carried.isEmpty() ? null : TankContents.use(tank(station, slot), carried);
        if (change == null) {
            return;
        }
        ItemStack one = carried.copyWithCount(1);
        ItemStack rest = player.getAbilities().instabuild ? carried : carried.copyWithCount(carried.getCount() - 1);
        boolean toCursor = rest.isEmpty() && !change.given();
        player.inventoryMenu.setCarried(toCursor ? change.returned() : rest);
        if (!toCursor) {
            give(player, change.returned());
        }
        apply(station, change, one, slot);
    }

    private static void take(StationContext station, Player player, int slot) {
        if (!player.inventoryMenu.getCarried().isEmpty()) {
            return;
        }
        Tank tank = tank(station, slot);
        if (!takeByHand(station.level(), station.pos(), player, slot) && TankContents.isYeast(tank)) {
            for (ItemStack stack : player.getInventory().items) {
                var change = stack.isEmpty() ? null : TankContents.use(tank, stack);
                if (change != null) {
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    player.getInventory().setChanged();
                    give(player, change.returned());
                    apply(station, change, ItemStack.EMPTY, slot);
                    return;
                }
            }
        }
    }

    /** Cheese comes out as a whole, powder one by one. */
    static boolean takeByHand(Level level, BlockPos pos, Player player, int slot) {
        Tank tank = Tank.of(level, pos, slot);
        if (TankContents.isCheese(tank)) {
            TankContents.empty().put(level, pos, slot);
            level.playSound(null, pos, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.BLOCKS, 0.8F, 1);
            give(player, new ItemStack(BakeriesItems.CHEESE_CUBE.get(), CHEESE));
            return true;
        }
        if (TankContents.isPlain(tank) && !tank.powder().isEmpty()) {
            ItemStack rest = tank.powder().copy();
            ItemStack taken = rest.split(1);
            tank.withPowder(rest).put(level, pos, slot);
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.8F, 1);
            give(player, taken);
            return true;
        }
        return false;
    }

    static void make(Level level, BlockPos pos, TankContents.Change change, int slot) {
        change.tank().put(level, pos, slot);
        level.playSound(null, pos, change.sound(), SoundSource.PLAYERS, 0.8F, 0.8F);
    }

    private static void apply(StationContext station, TankContents.Change change, ItemStack used, int slot) {
        make(station.level(), station.pos(), change, slot);
        if (change.given()) {
            CompoundTag data = new CompoundTag();
            data.put(TankStation.ITEM, used.save(station.level().registryAccess()));
            data.putInt(TankStation.SLOT, slot);
            station.effect(TankStation.EFFECT_ADDED, "tank", data);
        }
    }

    private static Tank tank(StationContext station, int slot) {
        return Tank.of(station.level(), station.pos(), slot);
    }

    static void give(Player player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
