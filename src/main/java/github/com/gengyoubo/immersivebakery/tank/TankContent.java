package github.com.gengyoubo.immersivebakery.tank;

import javax.annotation.Nullable;
import net.minecraft.world.level.block.state.BlockState;

/** One of several tanks in a block, which can hold more than the powder Bakeries has for it: milk, yeast or cheese. */
public interface TankContent {
    /** The block that a tank with this in it would be if it stood alone; null when it is empty or holds powder. */
    @Nullable
    BlockState immersiveBakery$content();

    void immersiveBakery$setContent(@Nullable BlockState content);
}
