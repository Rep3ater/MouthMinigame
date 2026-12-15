package ladysnake.mouthminigame.client.castle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** A stylized, orthographic model of Asmoday's keep for the management screen. */
final class CastlePreview {
    private static final int STONE = 0x667483;
    private static final int TRIM = 0x8996A2;
    private static final int ROOF = 0x303A52;
    private static final int WINDOW = 0xE2B66C;
    private static final int HERALDRY = -1;
    private static final int[][] SIDES = {{0, 4, 7, 3}, {5, 1, 2, 6}, {1, 0, 3, 2}, {4, 5, 6, 7}, {3, 7, 6, 2}};
    private static final float[] LIGHT = {0.70f, 0.87f, 0.65f, 0.93f, 1.12f};

    private static final List<Face> MODEL = build();

    private CastlePreview() {}

    static void draw(GuiGraphics graphics, float x, float y, float scale, double angle, double tilt, int dye) {
        float sin = (float) Math.sin(angle);
        float cos = (float) Math.cos(angle);
        float rise = (float) Math.sin(tilt);
        float slope = (float) Math.cos(tilt);
        List<ProjectedFace> projected = new ArrayList<>(MODEL.size() / 2);
        for (Face face : MODEL) {
            Point[] points = new Point[4];
            float depth = 0;
            for (int i = 0; i < points.length; i++) {
                Point corner = face.corners[i];
                float away = corner.z * cos - corner.x * sin;
                float across = corner.x * cos + corner.z * sin;
                points[i] = new Point(x + across * scale, y - (corner.y * slope + away * rise) * scale, 0);
                depth += away * slope - corner.y * rise;
            }
            Point a = points[0];
            Point b = points[1];
            Point c = points[2];
            if ((b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x) <= 0) continue;
            projected.add(new ProjectedFace(points, depth, shade(face.color == HERALDRY ? dye : face.color, face.light)));
        }

        projected.sort(Comparator.comparingDouble(ProjectedFace::depth).reversed());
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = graphics.pose().last().pose();
        for (ProjectedFace face : projected) {
            // GUI projection flips Y, so submit the remaining faces in counterclockwise order.
            for (int i = face.corners.length - 1; i >= 0; i--) {
                Point point = face.corners[i];
                vertices.addVertex(matrix, point.x, point.y, 0).setColor(face.color);
            }
        }
        graphics.flush();
    }

    private static List<Face> build() {
        List<Face> faces = new ArrayList<>();
        box(faces, -15, -1.6f, -14, 15, 0, 14, 0x435253);
        box(faces, -13, 0, -12, 13, 0.4f, 12, 0x495952);
        box(faces, -2, 0.4f, 5, 2, 0.45f, 14, 0xADA08D);
        box(faces, -6, 0.4f, -10, 6, 8, 4, STONE);
        box(faces, -7, 0.4f, -8, -6, 4.8f, 3, TRIM);
        box(faces, 6, 0.4f, -8, 7, 4.8f, 3, TRIM);
        for (int step = 0; step < 5; step++) {
            box(faces, -6 + step, 8 + step * 0.7f, -10.4f, 6 - step, 8.7f + step * 0.7f, 4.4f, ROOF);
        }
        for (int sign : new int[] {-1, 1}) {
            float side = sign * 6.02f;
            for (int z = -8; z <= 2; z += 3) {
                box(faces, side - 0.04f, 5.4f, z, side + 0.04f, 7.25f, z + 0.7f, WINDOW);
            }
            tower(faces, sign * 10, 7, 10);
            tower(faces, sign * 10, -8, 9);
            box(faces, sign * 10 - 0.65f, 5.9f, 9.3f, sign * 10 + 0.65f, 8.4f, 9.42f, HERALDRY);
            box(faces, sign * 10 - 0.73f, 8.4f, 9.28f, sign * 10 + 0.73f, 8.56f, 9.5f, WINDOW);

            int x1 = sign < 0 ? -9 : 3;
            int x2 = sign < 0 ? -3 : 9;
            box(faces, x1, 0.4f, 7.8f, x2, 4.3f, 9, STONE);
            for (int x = x1; x < x2; x += 2) {
                box(faces, x, 4.3f, 7.8f, x + 0.8f, 5.15f, 9, TRIM);
            }
            box(faces, sign * 10 - 0.65f, 0.4f, -6, sign * 10 + 0.65f, 4, 5, STONE);
            for (int z = -5; z <= 5; z += 2) {
                box(faces, sign * 10 - 0.65f, 4, z, sign * 10 + 0.65f, 4.8f, z + 0.85f, TRIM);
            }
        }
        box(faces, -3, 4.3f, 7.8f, 3, 5.5f, 9, TRIM);
        box(faces, -3.4f, 0.4f, 7.65f, -2, 5.65f, 9.25f, TRIM);
        box(faces, 2, 0.4f, 7.65f, 3.4f, 5.65f, 9.25f, TRIM);
        box(faces, -2.25f, 0.45f, 8.15f, 2.25f, 4.6f, 8.28f, 0x242530);
        box(faces, -1.15f, 4.8f, 9.0f, 1.15f, 5.25f, 9.16f, HERALDRY);
        return List.copyOf(faces);
    }

    private static void tower(List<Face> faces, float x, float z, int height) {
        box(faces, x - 2.3f, 0.4f, z - 2.3f, x + 2.3f, 1.2f, z + 2.3f, TRIM);
        box(faces, x - 2.16f, 1.2f, z - 2.16f, x + 2.16f, height, z + 2.16f, STONE);
        box(faces, x - 2.4f, height, z - 2.4f, x + 2.4f, height + 0.45f, z + 2.4f, TRIM);
        for (int step = 0; step < 5; step++) {
            float radius = 2.35f - step * 0.42f;
            box(faces, x - radius, height + 0.45f + step * 0.85f, z - radius,
                x + radius, height + 1.3f + step * 0.85f, z + radius, ROOF);
        }
        box(faces, x - 0.12f, height + 4.7f, z - 0.12f, x + 0.12f, height + 5.9f, z + 0.12f, TRIM);
        box(faces, x + 0.12f, height + 5.25f, z - 0.06f, x + 1.85f, height + 5.85f, z + 0.06f, HERALDRY);
    }

    private static void box(List<Face> faces, float x1, float y1, float z1, float x2, float y2, float z2, int color) {
        Point[] corners = {new Point(x1, y1, z1), new Point(x2, y1, z1), new Point(x2, y2, z1),
            new Point(x1, y2, z1), new Point(x1, y1, z2), new Point(x2, y1, z2),
            new Point(x2, y2, z2), new Point(x1, y2, z2)};
        for (int side = 0; side < SIDES.length; side++) {
            int[] indices = SIDES[side];
            faces.add(new Face(new Point[] {corners[indices[0]], corners[indices[1]], corners[indices[2]],
                corners[indices[3]]}, color, LIGHT[side]));
        }
    }

    private static int shade(int color, float light) {
        int red = Math.clamp(Math.round((color >> 16 & 255) * light), 0, 255);
        int green = Math.clamp(Math.round((color >> 8 & 255) * light), 0, 255);
        int blue = Math.clamp(Math.round((color & 255) * light), 0, 255);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    private record Point(float x, float y, float z) {}
    private record Face(Point[] corners, int color, float light) {}
    private record ProjectedFace(Point[] corners, float depth, int color) {}
}
