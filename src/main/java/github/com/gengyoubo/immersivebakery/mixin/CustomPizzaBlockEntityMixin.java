package github.com.gengyoubo.immersivebakery.mixin;

import net.minecraft.core.HolderLookup;
import com.renyigesai.bakeries.common.blocks.pizza.CustomPizzaBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** Clients are told what is on a pizza made by the player, so that they can draw it; Bakeries tells them nothing. */
@Mixin(value = CustomPizzaBlockEntity.class, remap = false)
abstract class CustomPizzaBlockEntityMixin extends BlockEntity {
    private CustomPizzaBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
