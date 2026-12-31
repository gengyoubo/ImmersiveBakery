package github.com.gengyoubo.immersivebakery.tank;

import com.renyigesai.bakeries.common.blocks.powder_tank.PowderTankBlock;
import com.renyigesai.bakeries.common.blocks.powder_tank.PowderTankBlockEntity;
import com.renyigesai.bakeries.common.init.BakeriesItems;
import com.renyigesai.bakeries.common.utils.PowderRegistry;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Several tanks in a block, none of which minds the others: Bakeries makes the whole block one tank of milk or yeast instead. */
public final class StackedTanks {
    /** A block in a chunk section is one of so many that random ticks go to. */
    private static final int BLOCKS_IN_SECTION = 4096;

    private StackedTanks() {
    }

    @Nullable
    public static BlockState content(PowderTankBlockEntity tanks, int slot) {
        return ((TankContent) tanks.tanks[slot]).immersiveBakery$content();
    }

    /** Each ferments for as long as one that stands alone, whatever the others do. */
    public static void tick(Level level, BlockPos pos, BlockState state, BlockEntity entity) {
        if (!(entity instanceof PowderTankBlockEntity tanks)) {
            return;
        }
        for (int slot = 0; slot < Tank.MOST; slot++) {
            if (content(tanks, slot) != null) {
                Tank tank = Tank.of(level, pos, slot);
                if (TankContents.isFermenting(tank) && level.random.nextInt(BLOCKS_IN_SECTION) < level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING)) {
                    new Tank(TankContents.fermented(tank)).put(level, pos, slot);
                }
            }
        }
    }

    /** Tanks with more than powder drop as they do when they stand alone; the others are left to Bakeries. */
    public static void dropContents(ServerLevel level, BlockPos pos, PowderTankBlockEntity tanks) {
        for (int slot = 0; slot < Tank.MOST; slot++) {
            BlockState content = content(tanks, slot);
            if (tanks.tanks[slot].present && content != null) {
                Block.getDrops(content, level, pos, null).forEach(stack -> Block.popResource(level, pos, stack));
                tanks.tanks[slot].present = false;
                ((TankContent) tanks.tanks[slot]).immersiveBakery$setContent(null);
            }
        }
    }

    /** Four tanks on a note block are an instrument. */
    static boolean playsNotes(ItemStack held, Level level, BlockPos pos) {
        return (held.is(Items.STICK) || held.is(Items.BLAZE_ROD)) && level.getBlockState(pos.below()).getBlock() instanceof NoteBlock
                && IntStream.range(0, Tank.MOST).allMatch(slot -> Tank.isThere(level, pos, slot));
    }

    /** What clicking them in the world does, on the server; null when it is what Bakeries does. */
    @Nullable
    public static ItemInteractionResult use(Level level, BlockPos pos, BlockState state, PowderTankBlockEntity tanks, Player player, ItemStack held,
                                        BlockHitResult hit) {
        if (held.is(BakeriesItems.FERMENTATION_TANK.get()) || playsNotes(held, level, pos)) {
            return null;
        }
        int slot = hit.getDirection() != Direction.UP ? -1
                : PowderTankBlock.slotFromLocation(pos, state.getValue(PowderTankBlock.FACING), hit.getLocation().x, hit.getLocation().z);
        int[] there = IntStream.range(0, Tank.MOST).filter(one -> tanks.tanks[one].present).toArray();
        boolean picksUp = held.isEmpty() && player.isShiftKeyDown();
        if (there.length == 1 || picksUp && there.length > 0 && (slot < 0 || !tanks.tanks[slot].present)) {
            slot = there[there.length - 1];
        }
        if (slot < 0 || !tanks.tanks[slot].present) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        boolean isPlain = content(tanks, slot) == null;
        if (isPlain && (picksUp || (held.isEmpty() || PowderRegistry.isPowder(held)) && (slot == 0 || tanks.firstEmptySlot() != 1))) {
            // Without the second tank Bakeries always means the first one.
            return null;
        }
        Tank tank = Tank.of(level, pos, slot);
        if (held.isEmpty()) {
            return !TankContents.isYeast(tank) && TankLogic.takeByHand(level, pos, player, slot) ? ItemInteractionResult.SUCCESS : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        var change = TankContents.use(tank, held);
        if (change == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        TankLogic.give(player, change.returned());
        TankLogic.make(level, pos, change, slot);
        return ItemInteractionResult.SUCCESS;
    }
}
