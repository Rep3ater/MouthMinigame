import com.google.gson.*;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedAnimations;

import java.nio.file.*;
import java.util.List;

@SuppressWarnings({"unchecked", "rawtypes"})
public class AnimDump {
    public static void main(String[] args) throws Exception {
        String json = Files.readString(Path.of(args[0]));
        JsonElement root = JsonParser.parseString(json);
        BakedAnimations baked = KeyFramesAdapter.GEO_GSON.fromJson(root, BakedAnimations.class);
        for (Animation a : baked.animations().values()) {
            System.out.println("ANIMATION: " + a.name() + " length=" + a.length() + " loop=" + a.loopType().getId());
            for (BoneAnimation b : a.boneAnimations()) {
                System.out.println("  BONE: " + b.boneName());
                dump("rotation", b.rotationKeyFrames());
                dump("position", b.positionKeyFrames());
                dump("scale", b.scaleKeyFrames());
            }
        }
    }

    static void dump(String label, KeyframeStack stack) {
        if (stack == null) return;
        for (String axis : new String[]{"x", "y", "z"}) {
            List<Keyframe> keys = axis.equals("x") ? stack.xKeyframes() : axis.equals("y") ? stack.yKeyframes() : stack.zKeyframes();
            for (Keyframe k : keys) {
                System.out.println("    " + label + "." + axis + " t=" + k.length() + " start=" + k.startValue() + " end=" + k.endValue() + " easing=" + k.easingType());
            }
        }
    }
}