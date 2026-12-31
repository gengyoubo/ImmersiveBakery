package github.com.gengyoubo.immersivebakery.mixin;

import net.minecraft.core.HolderLookup;
import com.renyigesai.bakeries.common.blocks.powder_tank.PowderTankBlockEntity;
import github.com.gengyoubo.immersivebakery.tank.Tank;
import github.com.gengyoubo.immersivebakery.tank.TankContent;
import github.com.gengyoubo.immersivebakery.tank.TankContents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps what each of several tanks holds besides powder; clients are told the same. */
@Mixin(value = PowderTankBlockEntity.class, remap = false)
abstract class PowderTankBlockEntityMixin {
    @Unique private static final String immersiveBakery$CONTENTS = "immersive_bakery:contents";

    @Shadow @Final public PowderTankBlockEntity.Tank[] tanks;

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void immersiveBakery$saveContents(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        ListTag contents = new ListTag();
        for (PowderTankBlockEntity.Tank tank : tanks) {
            BlockState content = ((TankContent) tank).immersiveBakery$content();
            contents.add(content == null ? new CompoundTag() : NbtUtils.writeBlockState(content));
        }
        tag.put(immersiveBakery$CONTENTS, contents);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void immersiveBakery$loadContents(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        ListTag contents = tag.getList(immersiveBakery$CONTENTS, Tag.TAG_COMPOUND);
        for (int slot = 0; slot < tanks.length; slot++) {
            // Air when there is none.
            Tank tank = new Tank(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), contents.getCompound(slot)));
            boolean holds = TankContents.isMilk(tank) || TankContents.isYeast(tank) || TankContents.isCheese(tank);
            ((TankContent) tanks[slot]).immersiveBakery$setContent(holds ? tank.state() : null);
        }
    }
}
