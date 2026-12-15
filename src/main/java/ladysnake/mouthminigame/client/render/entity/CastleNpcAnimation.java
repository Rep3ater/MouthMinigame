package ladysnake.mouthminigame.client.render.entity;

import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.util.RenderUtil;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.AnimationController;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import com.zigythebird.playeranimcore.math.Vec3f;
import com.zigythebird.playeranimcore.molang.MolangLoader;
import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.castle.DialogueNpc;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

final class CastleNpcAnimation extends AnimationController {
    private static final String[] BONES = {"head", "torso", "right_arm", "left_arm", "right_leg", "left_leg", "right_item", "left_item"};
    private final PlayerAnimBone[] poses = new PlayerAnimBone[BONES.length];
    private Animation clip;

    CastleNpcAnimation() {
        super((controller, state, setter) -> PlayState.CONTINUE, MolangLoader::createNewEngine);
        for (int i = 0; i < BONES.length; i++) poses[i] = new PlayerAnimBone(BONES[i]);
    }

    @Override
    public void registerBones() {
        for (String name : BONES) registerPlayerAnimBone(name);
    }

    @Override
    public Vec3f getBonePosition(String name) {
        return PlayerAnimationController.BONE_POSITIONS.getOrDefault(name, Vec3f.ZERO);
    }

    void apply(PlayerModel<DialogueNpc> model, DialogueNpc npc, String name, float age, float speed,
               boolean holdLast, boolean desync) {
        Animation animation = PlayerAnimResources.getAnimation(MouthMinigameMod.id(name));
        if (animation == null || animation.length() <= 0) return;
        if (clip != animation) {
            forceAnimationReset();
            triggerAnimation(animation);
            clip = animation;
        }
        float elapsed = Math.max(0.0F, npc.gestureAge() + (age - npc.tickCount));
        float offset = desync ? Math.floorMod(npc.getUUID().hashCode(), 97) * 0.73F : 0.0F;
        float phase = name.equals("knight_guard") ? Math.max(0, animation.length() - 0.001F)
            : (holdLast || name.equals("asmoday_sleep")) ? Math.min(animation.length() - 0.001F, elapsed)
            : (elapsed + offset) % animation.length();
        setupAnim(new AnimationData(speed, phase));
        model.head.resetPose();
        model.body.resetPose();
        model.rightArm.resetPose();
        model.leftArm.resetPose();
        model.rightLeg.resetPose();
        model.leftLeg.resetPose();
        applyPart(model.head, poses[0]);
        applyPart(model.body, poses[1]);
        applyPart(model.rightArm, poses[2]);
        applyPart(model.leftArm, poses[3]);
        applyPart(model.rightLeg, poses[4]);
        applyPart(model.leftLeg, poses[5]);
    }

    private void applyPart(ModelPart part, PlayerAnimBone pose) {
        RenderUtil.copyVanillaPart(part, pose);
        RenderUtil.translatePartToBone(part, get3DTransform(pose), part.getInitialPose());
    }
}
