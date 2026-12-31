package github.com.gengyoubo.immersivebakery.client;

import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationView;
import com.renyigesai.bakeries.common.init.BakeriesItems;
import github.com.gengyoubo.immersivebakery.sieve.FlourSieve;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.Util;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** The arm pose for players using a sieve, driven by Diegesis' synced held station. */
public final class FlourSievePose {
    private static final Map<AbstractClientPlayer, Arms> ACTIVE = new WeakHashMap<>();

    private FlourSievePose() {
    }

    public static void apply(HumanoidModel<?> model, LivingEntity entity) {
        if (!(entity instanceof AbstractClientPlayer player)) {
            return;
        }
        StationView view = station(player.getMainHandItem());
        if (view == null) {
            view = station(player.getOffhandItem());
        }
        Arms arms = ACTIVE.get(player);
        if (view == null && arms == null) {
            return;
        }
        if (arms == null) {
            arms = new Arms();
            ACTIVE.put(player, arms);
        }
        long now = Util.getMillis();
        float seconds = Math.min(0.1F, (now - arms.lastFrame) / 1000.0F);
        arms.lastFrame = now;
        arms.raised = Mth.clamp(arms.raised + (view == null ? -seconds : seconds) / 0.25F, 0, 1);
        float aim = view == null ? 0 : -view.state().data().getInt(FlourSieve.DIRECTION);
        arms.sway = Mth.clamp(aim, arms.sway - seconds / 0.18F, arms.sway + seconds / 0.18F);
        if (view == null && arms.raised == 0) {
            ACTIVE.remove(player);
            return;
        }
        float raised = arms.raised * arms.raised * (3 - 2 * arms.raised);
        model.rightArm.xRot = Mth.lerp(raised, model.rightArm.xRot, -1.1F);
        model.leftArm.xRot = Mth.lerp(raised, model.leftArm.xRot, -1.1F);
        model.rightArm.yRot = Mth.lerp(raised, model.rightArm.yRot, -0.4F + 0.3F * arms.sway);
        model.leftArm.yRot = Mth.lerp(raised, model.leftArm.yRot, 0.4F + 0.3F * arms.sway);
        model.rightArm.zRot = Mth.lerp(raised, model.rightArm.zRot, 0);
        model.leftArm.zRot = Mth.lerp(raised, model.leftArm.zRot, 0);
    }

    private static StationView station(ItemStack stack) {
        return stack.is(BakeriesItems.FLOUR_SIEVE.get())
                ? DiegesisClient.heldStation(stack).filter(view -> view.type().id().equals(FlourSieve.ID)).orElse(null)
                : null;
    }

    private static final class Arms {
        private float raised;
        private float sway;
        private long lastFrame = Util.getMillis();
    }
}
