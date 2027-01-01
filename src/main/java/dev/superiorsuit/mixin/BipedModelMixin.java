package dev.superiorsuit.mixin;

import dev.superiorsuit.SuitClient;
import dev.superiorsuit.SuitLogic;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BipedEntityModel.class)
public abstract class BipedModelMixin {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void suitPose(LivingEntity entity, float a, float b, float time, float d, float e, CallbackInfo ci) {
        if (!(entity instanceof PlayerEntity player) || !SuitLogic.wearing(player)) return;
        if (!player.isOnGround() && !player.hasVehicle() && !player.isTouchingWater()) {
            float sway = (float) Math.sin(time * 0.1f) * 0.05f;
            rightArm.pitch = 0.25f + sway;
            leftArm.pitch = 0.25f - sway;
            rightArm.roll = 0.3f;
            leftArm.roll = -0.3f;
            rightLeg.pitch = 0.1f + sway;
            leftLeg.pitch = 0.1f - sway;
        }
        if (SuitClient.SHOTS.getOrDefault(player.getId(), 0) > player.age) {
            rightArm.pitch = head.pitch - 1.5708f;
            rightArm.yaw = head.yaw;
            rightArm.roll = 0;
        }
    }
}
