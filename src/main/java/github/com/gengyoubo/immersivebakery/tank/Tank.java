package github.com.gengyoubo.immersivebakery.tank;

import com.renyigesai.bakeries.common.blocks.powder_tank.PowderTankBlock;
import com.renyigesai.bakeries.common.blocks.powder_tank.PowderTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One of Bakeries' tanks as it is at a moment. Milk, yeast and cheese are blocks of their own that say all in their states; powder is kept
 * by the block entity of the plain tank, which has up to four of them in its block, each with what it holds.
 *
 * @param state  of the block; of the block it would be alone for milk, yeast and cheese in one of several
 * @param powder what a plain tank holds, not to be changed; empty for the others
 */
public record Tank(BlockState state, ItemStack powder) {
    /** How many Bakeries puts into one block. */
    public static final int MOST = 4;

    public Tank(BlockState state) {
        this(state, ItemStack.EMPTY);
    }

    /** The only tank in the block. */
    public static Tank of(Level level, BlockPos pos) {
        return of(level, pos, 0);
    }

    /** One of the tanks in the block, by its number there. */
    public static Tank of(Level level, BlockPos pos, int slot) {
        if (!(level.getBlockEntity(pos) instanceof PowderTankBlockEntity tanks)) {
            return new Tank(level.getBlockState(pos));
        }
        BlockState content = StackedTanks.content(tanks, slot);
        return content != null ? new Tank(content) : new Tank(level.getBlockState(pos), tanks.tanks[slot].powder.copy());
    }

    /** Whether a tank with this number is in the block. */
    public static boolean isThere(Level level, BlockPos pos, int slot) {
        if (!TankContents.isStacked(level.getBlockState(pos))) {
            return slot == 0;
        }
        return slot >= 0 && slot < MOST && level.getBlockEntity(pos) instanceof PowderTankBlockEntity tanks && tanks.tanks[slot].present;
    }

    public Tank withPowder(ItemStack powder) {
        // The state of several tanks says nothing of what is in them.
        return new Tank(TankContents.isStacked(state) ? state : state.setValue(PowderTankBlock.LEVEL, PowderTankBlockEntity.stageOf(powder.getCount())), powder);
    }

    public boolean isSameAs(Tank other) {
        return state == other.state && ItemStack.matches(powder, other.powder);
    }

    /** Makes the tank in the level this one. */
    void put(Level level, BlockPos pos, int slot) {
        BlockState block = level.getBlockState(pos);
        if (TankContents.isStacked(block)) {
            if (level.getBlockEntity(pos) instanceof PowderTankBlockEntity tanks) {
                putInto(tanks.tanks[slot]);
                tanks.setChanged();
                level.sendBlockUpdated(pos, block, block, Block.UPDATE_CLIENTS);
            }
            return;
        }
        if (level.getBlockEntity(pos) instanceof PowderTankBlockEntity before && !block.is(state.getBlock())) {
            // Bakeries drops all that is still in it when the block goes.
            for (PowderTankBlockEntity.Tank tank : before.tanks) {
                tank.present = false;
                tank.powder = ItemStack.EMPTY;
            }
        }
        level.setBlock(pos, state, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof PowderTankBlockEntity now) {
            putInto(now.tanks[slot]);
            now.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private void putInto(PowderTankBlockEntity.Tank tank) {
        if (powder.getCount() > tank.powder.getCount()) {
            // Others see it squeezed, as when it is filled by hand.
            tank.pressCount++;
        }
        tank.powder = powder.copy();
        ((TankContent) tank).immersiveBakery$setContent(TankContents.isPlain(this) ? null : state);
    }
}
