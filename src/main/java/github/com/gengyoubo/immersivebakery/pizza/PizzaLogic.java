package github.com.gengyoubo.immersivebakery.pizza;

import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;
import com.renyigesai.bakeries.common.blocks.pizza.PizzaFlatbreadBlock;
import com.renyigesai.bakeries.common.blocks.pizza.PizzaFlatbreadBlockEntity;
import com.renyigesai.bakeries.common.init.BakeriesItems;
import com.renyigesai.bakeries.common.init.BakeriesParticleTypes;
import com.renyigesai.bakeries.common.items.StoneKilnShovelItem;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

final class PizzaLogic implements StationLogic {
    /** Nobody spreads a tomato or grates a cheese quicker, ticks. */
    private static final int WORK_LEAST = 15;

    @Nullable
    private final PizzaFlatbreadBlockEntity pizza;
    private long since;

    PizzaLogic(StationContext station) {
        pizza = station.blockEntity() instanceof PizzaFlatbreadBlockEntity blockEntity ? blockEntity : null;
    }

    @Override
    public void onCustomAction(StationContext station, Player player, String action, CompoundTag data) {
        if (pizza == null || pizza.isRemoved() || station.blockEntity() != pizza || !player.mayBuild()) {
            return;
        }
        var state = station.state();
        boolean sauced = PizzaStation.isSauced(station.blockState());
        boolean busy = PizzaStation.isOn(state, PizzaStation.TOMATO_ON) || PizzaStation.isOn(state, PizzaStation.CHEESE_ON);
        long now = station.level().getGameTime();
        switch (action) {
            case PizzaStation.ACTION_PUT -> {
                if (!busy) {
                    put(station, player, sauced);
                }
            }
            case PizzaStation.ACTION_TAKE -> {
                if (sauced && !busy && !pizza.isSynthesis()) {
                    take(station, player);
                }
            }
            case PizzaStation.ACTION_SAUCED -> {
                if (PizzaStation.isOn(state, PizzaStation.TOMATO_ON) && now - since >= WORK_LEAST) {
                    state.setControl(PizzaStation.TOMATO_ON, 0);
                    station.level().setBlock(station.pos(), station.blockState().setValue(PizzaFlatbreadBlock.SAUCE, true), 3);
                    sound(station, SoundEvents.COMPOSTER_READY);
                    particles(station, (SimpleParticleType) BakeriesParticleTypes.TOMATO_SAUCE.get(), 1, 0);
                }
            }
            case PizzaStation.ACTION_GRATED -> {
                if (PizzaStation.isOn(state, PizzaStation.CHEESE_ON) && now - since >= WORK_LEAST) {
                    state.setControl(PizzaStation.CHEESE_ON, 0);
                    finish(station);
                }
            }
            default -> { }
        }
    }

    private void put(StationContext station, Player player, boolean sauced) {
        ItemStack carried = player.inventoryMenu.getCarried();
        if (carried.isEmpty()) {
            return;
        }
        if (carried.getItem() instanceof StoneKilnShovelItem shovel) {
            // Bakeries' own way: what it is made of goes onto the peel.
            if (pizza.isSynthesis() && shovel.isEmpty(carried)) {
                shovel.addItem(carried, pizza.getSynthesisItem());
                pizza.removeItems();
                station.level().removeBlock(station.pos(), false);
                sound(station, SoundEvents.COMPOSTER_EMPTY);
                closeFor(station);
            }
            return;
        }
        if (!sauced) {
            if (carried.is(PizzaStation.TOMATO)) {
                use(player, carried);
                station.state().setControl(PizzaStation.TOMATO_ON, 1);
                since = station.level().getGameTime();
                sound(station, SoundEvents.SLIME_BLOCK_PLACE);
            }
            return;
        }
        if (!pizza.getCheeses().getStackInSlot(0).isEmpty()) {
            return;
        }
        if (carried.is(PizzaStation.CHEESE)) {
            use(player, carried);
            station.state().setControl(PizzaStation.CHEESE_ON, 1);
            since = station.level().getGameTime();
            sound(station, SoundEvents.WOOD_PLACE);
        } else if (PizzaStation.isTopping(carried) && pizza.addItem(carried.copy(), player)) {
            use(player, carried);
            sound(station, SoundEvents.COMPOSTER_FILL);
        }
    }

    private static void use(Player player, ItemStack carried) {
        if (!player.getAbilities().instabuild) {
            player.inventoryMenu.setCarried(carried.copyWithCount(carried.getCount() - 1));
        }
    }

    private void take(StationContext station, Player player) {
        var toppings = pizza.getInventory();
        for (int slot = toppings.getSlots() - 1; slot >= 0; slot--) {
            ItemStack topping = toppings.getStackInSlot(slot);
            if (!topping.isEmpty()) {
                toppings.setStackInSlot(slot, ItemStack.EMPTY);
                pizza.updateBlock();
                give(player, topping);
                sound(station, SoundEvents.ITEM_PICKUP);
                return;
            }
        }
    }

    /** Grated over it, it is a raw pizza, unless its toppings make one only the peel takes up. */
    private void finish(StationContext station) {
        List<ItemStack> cheese = List.of(new ItemStack(BakeriesItems.CHEESE_CUBE.get()));
        pizza.getCheeses().setStackInSlot(0, cheese.get(0));
        pizza.updateBlock();
        sound(station, SoundEvents.COMPOSTER_EMPTY);
        particles(station, ParticleTypes.WAX_ON, 32, 0.5);
        if (pizza.isEmpty() && pizza.startSynthesis()) {
            closeFor(station);
        }
    }

    /** What is lying ready goes back to whoever leaves. */
    @Override
    public void onClose(StationContext station, Player player) {
        var state = station.state();
        if (PizzaStation.isOn(state, PizzaStation.TOMATO_ON)) {
            state.setControl(PizzaStation.TOMATO_ON, 0);
            give(player, new ItemStack(BakeriesItems.TOMATO.get()));
        }
        if (PizzaStation.isOn(state, PizzaStation.CHEESE_ON)) {
            state.setControl(PizzaStation.CHEESE_ON, 0);
            give(player, new ItemStack(BakeriesItems.CHEESE_CUBE.get()));
        }
    }

    private static void closeFor(StationContext station) {
        for (Player user : List.copyOf(station.users())) {
            if (user instanceof ServerPlayer serverPlayer) {
                Diegesis.close(serverPlayer);
            }
        }
    }

    private static void sound(StationContext station, SoundEvent sound) {
        station.level().playSound(null, station.pos(), sound, SoundSource.BLOCKS, 0.8F, 0.8F);
    }

    private static void particles(StationContext station, net.minecraft.core.particles.ParticleOptions particle, int count, double spread) {
        if (station.level() instanceof ServerLevel level) {
            level.sendParticles(particle, station.pos().getX() + 0.5, station.pos().getY() + 0.063, station.pos().getZ() + 0.5, count, spread, spread,
                    spread, 0.0025);
        }
    }

    private static void give(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
