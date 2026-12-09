package ladysnake.mouthminigame.client.model;

import ladysnake.mouthminigame.common.entity.pvp.AbstractPvpPlayerMob;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Player-like humanoid model with realistic pro-player procedural animations:
 * sprint lean, strafe tilt, jump/fall tuck, heavy overhead windup, shield blocking stance,
 * and consumable eating/drinking pose.
 */
public class PvpPlayerModel extends PlayerModel<AbstractPvpPlayerMob> {
    public PvpPlayerModel(ModelPart root) {
        super(root, false);
    }

    @Override
    public void setupAnim(
        AbstractPvpPlayerMob entity,
        float limbSwing,
        float limbSwingAmount,
        float ageInTicks,
        float netHeadYaw,
        float headPitch
    ) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);

        float strafe = entity.getStrafeDir();
        boolean sprinting = entity.isSprinting();
        boolean airborne = !entity.onGround();

        // Subtle torso tilt and forward lean during sprinting & strafing
        if (sprinting) {
            this.body.xRot = 0.16F;
            this.head.xRot -= 0.08F;
            this.rightLeg.xRot *= 1.15F;
            this.leftLeg.xRot *= 1.15F;
            this.rightArm.xRot *= 1.12F;
            this.leftArm.xRot *= 1.12F;
        } else {
            this.body.xRot = 0.04F;
        }

        if (strafe != 0) {
            this.body.zRot = strafe * 0.08F;
            this.body.yRot += strafe * 0.12F;
        } else {
            this.body.zRot = 0.0F;
        }

        // Mid-air jump-crit / mace-drop tuck
        if (airborne) {
            this.rightLeg.xRot = -0.35F;
            this.leftLeg.xRot = 0.25F;
            this.rightArm.xRot -= 0.22F;
            this.leftArm.xRot -= 0.18F;
        }

        // Heavy overhead windup (Bull Demon axe windup or Mace PvPer falling smash)
        int windup = entity.getHeavyWindup();
        if (windup > 0) {
            float raise = Mth.clamp(windup / 6.0F, 0.35F, 1.0F);
            this.rightArm.xRot = -2.15F * raise;
            this.rightArm.zRot = 0.18F;
            this.body.xRot -= 0.12F;
        }

        // Shield blocking stance
        if (entity.isBlocking()) {
            this.leftArm.xRot = -0.95F;
            this.leftArm.yRot = 0.55F;
            this.leftArm.zRot = -0.15F;
            this.body.yRot += 0.20F;
        }

        // Eating bread / drinking potion offhand pose
        if (entity.isUsingConsumable()) {
            float bob = Mth.sin(ageInTicks * 1.4F) * 0.16F;
            this.leftArm.xRot = -1.45F + bob;
            this.leftArm.yRot = 0.45F;
            this.head.xRot = 0.22F + bob * 0.5F;
        }

        // Keep outer skin layers locked to base limbs
        this.hat.copyFrom(this.head);
        this.jacket.copyFrom(this.body);
        this.leftSleeve.copyFrom(this.leftArm);
        this.rightSleeve.copyFrom(this.rightArm);
        this.leftPants.copyFrom(this.leftLeg);
        this.rightPants.copyFrom(this.rightLeg);
    }
}
