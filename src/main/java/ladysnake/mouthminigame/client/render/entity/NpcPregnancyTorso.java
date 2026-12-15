package ladysnake.mouthminigame.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Deforms the lower front of the normal player skin, jacket and armor torso. */
final class NpcPregnancyTorso {
    private static final List<String> HUMANOID_PARTS = List.of(
        "head", "hat", "right_arm", "left_arm", "right_leg", "left_leg");
    private static final List<String> PLAYER_PARTS = List.of(
        "ear", "cloak", "left_sleeve", "right_sleeve", "left_pants", "right_pants");

    private float depth;

    float depth() {
        return depth;
    }

    void setDepth(float depth) {
        this.depth = depth;
    }

    void setProgress(float progress) {
        float growth = Mth.clamp((progress - 0.1F) / 0.9F, 0.0F, 1.0F);
        depth = 4.5F * growth * growth * (3.0F - 2.0F * growth);
    }

    ModelPart playerModel(ModelPart root) {
        Map<String, ModelPart> parts = humanoidParts(root, 0.0F, 64);
        for (String name : PLAYER_PARTS) {
            parts.put(name, root.getChild(name));
        }
        parts.put("jacket", replaceTorso(root.getChild("jacket"), 32, 0.25F, 64));
        return withParts(root, parts);
    }

    ModelPart armorModel(ModelPart root, float inflation) {
        return withParts(root, humanoidParts(root, inflation, 32));
    }

    private Map<String, ModelPart> humanoidParts(ModelPart root, float inflation, int textureHeight) {
        Map<String, ModelPart> parts = new HashMap<>();
        for (String name : HUMANOID_PARTS) {
            parts.put(name, root.getChild(name));
        }
        parts.put("body", replaceTorso(root.getChild("body"), 16, inflation, textureHeight));
        return parts;
    }

    private ModelPart replaceTorso(ModelPart original, int textureV, float inflation, int textureHeight) {
        ModelPart part = new ModelPart(List.of(new TorsoCube(textureV, inflation, textureHeight)), Map.of());
        part.setInitialPose(original.getInitialPose());
        part.copyFrom(original);
        return part;
    }

    private static ModelPart withParts(ModelPart original, Map<String, ModelPart> parts) {
        ModelPart root = new ModelPart(List.of(), parts);
        root.setInitialPose(original.getInitialPose());
        root.copyFrom(original);
        return root;
    }

    private final class TorsoCube extends ModelPart.Cube {
        private static final int COLUMNS = 6;
        private static final int ROWS = 9;
        private static final float BULGE_START = 1.0F / 3.0F;

        private final ModelPart.Cube flatFront;
        private final FrontPoint[][] points = new FrontPoint[ROWS + 1][COLUMNS + 1];
        private final float frontZ;

        private TorsoCube(int textureV, float inflation, int textureHeight) {
            super(16, textureV, -4, 0, -2, 8, 12, 4, inflation, inflation, inflation,
                false, 64, textureHeight, EnumSet.complementOf(EnumSet.of(Direction.NORTH)));
            flatFront = new ModelPart.Cube(16, textureV, -4, 0, -2, 8, 12, 4, inflation, inflation, inflation,
                false, 64, textureHeight, EnumSet.of(Direction.NORTH));
            frontZ = -2.0F - inflation;
            float width = 8.0F + 2.0F * inflation;
            float height = 12.0F + 2.0F * inflation;
            for (int row = 0; row <= ROWS; row++) {
                float y = (float) row / ROWS;
                float vertical = Mth.clamp((y - BULGE_START) / (1.0F - BULGE_START), 0.0F, 1.0F);
                float verticalCurve = sineBetweenEdges(vertical);
                for (int column = 0; column <= COLUMNS; column++) {
                    float x = (float) column / COLUMNS;
                    float horizontalCurve = sineBetweenEdges(x);
                    float bulge = horizontalCurve * verticalCurve;
                    points[row][column] = new FrontPoint(
                        x * width - width / 2.0F, y * height - inflation,
                        (20.0F + 8.0F * x) / 64.0F, (textureV + 4.0F + 12.0F * y) / textureHeight,
                        bulge * bulge,
                        2.0F * Mth.PI * bulge * Mth.cos(Mth.PI * x) * verticalCurve / width,
                        2.0F * Mth.PI * bulge * horizontalCurve * Mth.cos(Mth.PI * vertical)
                            / (height * (1.0F - BULGE_START))
                    );
                }
            }
        }

        @Override
        public void compile(PoseStack.Pose pose, VertexConsumer vertices, int light, int overlay, int color) {
            super.compile(pose, vertices, light, overlay, color);
            if (depth <= 0.0F) {
                flatFront.compile(pose, vertices, light, overlay, color);
                return;
            }

            Vector3f position = new Vector3f();
            Vector3f normal = new Vector3f();
            for (int row = 0; row < ROWS; row++) {
                for (int column = 0; column < COLUMNS; column++) {
                    emit(points[row][column + 1], pose, vertices, light, overlay, color, position, normal);
                    emit(points[row][column], pose, vertices, light, overlay, color, position, normal);
                    emit(points[row + 1][column], pose, vertices, light, overlay, color, position, normal);
                    emit(points[row + 1][column + 1], pose, vertices, light, overlay, color, position, normal);
                }
            }
        }

        private void emit(FrontPoint point, PoseStack.Pose pose, VertexConsumer vertices, int light, int overlay,
                          int color, Vector3f position, Vector3f normal) {
            pose.pose().transformPosition(point.x / 16.0F, point.y / 16.0F,
                (frontZ - depth * point.bulge) / 16.0F, position);
            normal.set(-depth * point.slopeX, -depth * point.slopeY, -1.0F).normalize();
            pose.transformNormal(normal, normal);
            vertices.addVertex(position.x(), position.y(), position.z(), color, point.u, point.v, overlay, light,
                normal.x(), normal.y(), normal.z());
        }

        private static float sineBetweenEdges(float coordinate) {
            return coordinate > 0.0F && coordinate < 1.0F ? Mth.sin(Mth.PI * coordinate) : 0.0F;
        }
    }

    private record FrontPoint(float x, float y, float u, float v, float bulge, float slopeX, float slopeY) {}
}
