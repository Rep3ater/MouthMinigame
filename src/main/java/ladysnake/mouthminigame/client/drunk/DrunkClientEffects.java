package ladysnake.mouthminigame.client.drunk;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.effect.UnknownIdentityEffects;
import ladysnake.mouthminigame.common.network.DrunkLeanPayload;
import ladysnake.mouthminigame.common.network.DrunkRagdollPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;

/**
 * Client-side drunk balance minigame.
 *
 * <p>The player tips left or right (camera roll + leaning body model). Hold the
 * strafe-left key (A) to push back left and strafe-right (D) to push back right.
 * Low drunk levels self-correct and barely wobble; from about level 6 leaning starts
 * to feed on itself and you have to actively balance. Past {@link #FALL_ANGLE} the
 * player ragdolls onto the floor for a few seconds.
 */
public final class DrunkClientEffects {
    private static final float FALL_ANGLE = 50.0F;
    private static final float FALLEN_ROLL = 75.0F;
    private static final int FALLEN_TICKS = 60;
    private static final int GRACE_TICKS = 40;
    private static final float CONTROL = 0.45F;
    private static final float DAMPING = 0.88F;
    /** Balance bar only shows up once the wobble actually matters. */
    private static final int HUD_MIN_LEVEL = 4;

    private static float tilt;
    private static float prevTilt;
    private static float velocity;
    private static int fallenTicks;
    private static int graceTicks;
    private static float fallenSide;
    private static LocalPlayer trackedPlayer;

    private static float lastSentLean;
    private static int sendCooldown;

    /** Lean of other players: [prev, current, target]. */
    private static final Int2ObjectMap<float[]> REMOTE_LEANS = new Int2ObjectOpenHashMap<>();
    private static boolean pushedPose;

    private DrunkClientEffects() {}

    public static int drunkLevel(Player player) {
        MobEffectInstance effect = player.getEffect(UnknownIdentityEffects.DRUNK);
        return effect == null ? 0 : effect.getAmplifier() + 1;
    }

    /** 0..1 curve. Level 1 ~ 0.01, level 5 ~ 0.25, level 10 = 1. */
    private static float severity(int level) {
        float s = Math.min(level, 10) / 10.0F;
        return s * s;
    }

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player != trackedPlayer) {
            // New world / respawn: reset everything.
            trackedPlayer = player;
            tilt = prevTilt = velocity = 0;
            fallenTicks = graceTicks = 0;
            lastSentLean = 0;
            REMOTE_LEANS.clear();
        }
        if (player == null || mc.isPaused()) return;

        tickRemoteLeans();
        int level = drunkLevel(player);
        DrunkShaderRenderer.tick(level);

        prevTilt = tilt;

        if (fallenTicks > 0) {
            fallenTicks--;
            tilt += (fallenSide * FALLEN_ROLL - tilt) * 0.3F;
            if (fallenTicks == 0 || !player.isAlive()) {
                getUp(player);
            }
            syncLean(0);
            return;
        }

        if (level == 0 || player.isSpectator() || player.isPassenger()
                || player.getAbilities().flying || player.isInWater() || player.isFallFlying()) {
            tilt *= 0.85F;
            velocity = 0;
            if (Math.abs(tilt) < 0.01F) tilt = 0;
            syncLean(tilt);
            return;
        }

        float sev = severity(level);
        RandomSource random = player.getRandom();

        // Inverted pendulum (pushes you over) vs. natural self-centering (pulls you up).
        // They cancel out around level 6; below that you mostly balance yourself.
        float instability = 0.02F * sev;
        float centering = 0.012F * (1.0F - sev);
        float noise = 0.02F + 0.3F * sev;
        if (graceTicks > 0) {
            graceTicks--;
            instability = 0;
            noise *= 0.3F;
        }

        velocity += tilt * (instability - centering);
        velocity += (random.nextFloat() * 2 - 1) * noise;
        // Occasional stumble, rare and small when lightly drunk.
        if (graceTicks == 0 && random.nextFloat() < 0.02F * sev) {
            velocity += (random.nextBoolean() ? 1 : -1) * (0.8F + 2.5F * sev);
        }

        // Player correction: A pushes left (negative), D pushes right (positive).
        // Only meaningful once you're leaning, so normal strafing isn't disturbed when upright.
        if (Math.abs(tilt) > 2.0F || level >= HUD_MIN_LEVEL) {
            if (mc.options.keyLeft.isDown()) velocity -= CONTROL;
            if (mc.options.keyRight.isDown()) velocity += CONTROL;
        }

        velocity *= DAMPING;
        tilt += velocity;

        // Body slowly turns toward the side you're falling (only noticeable when very drunk).
        player.turn(tilt * 0.1F * sev, 0);

        if (Math.abs(tilt) >= FALL_ANGLE) {
            fall(player, Math.signum(tilt));
        }
        syncLean(tilt);
    }

    private static void fall(LocalPlayer player, float side) {
        fallenSide = side;
        fallenTicks = FALLEN_TICKS;
        velocity = 0;
        player.setForcedPose(Pose.SWIMMING);
        PacketDistributor.sendToServer(new DrunkRagdollPayload(true));
    }

    private static void getUp(LocalPlayer player) {
        fallenTicks = 0;
        player.setForcedPose(null);
        PacketDistributor.sendToServer(new DrunkRagdollPayload(false));
        tilt = fallenSide * 15.0F;
        velocity = -fallenSide * 1.5F;
        graceTicks = GRACE_TICKS;
    }

    /** Sends the body lean to the server at most every 2 ticks, and only when it changed. */
    private static void syncLean(float lean) {
        if (sendCooldown > 0) {
            sendCooldown--;
            return;
        }
        boolean changed = Math.abs(lean - lastSentLean) > 0.5F || (lean == 0 && lastSentLean != 0);
        if (changed) {
            lastSentLean = lean;
            sendCooldown = 1;
            PacketDistributor.sendToServer(new DrunkLeanPayload(0, lean));
        }
    }

    /** Called on the client when the server relays another player's lean. */
    public static void handleRemoteLean(DrunkLeanPayload payload) {
        float[] state = REMOTE_LEANS.computeIfAbsent(payload.entityId(), id -> new float[3]);
        state[2] = payload.lean();
        if (payload.lean() == 0 && state[1] == 0) {
            REMOTE_LEANS.remove(payload.entityId());
        }
    }

    private static void tickRemoteLeans() {
        var it = REMOTE_LEANS.int2ObjectEntrySet().iterator();
        while (it.hasNext()) {
            float[] s = it.next().getValue();
            s[0] = s[1];
            s[1] += (s[2] - s[1]) * 0.5F;
            if (s[2] == 0 && Math.abs(s[1]) < 0.05F) it.remove();
        }
    }

    public static boolean isFallen() {
        return fallenTicks > 0;
    }

    /** Lean as -1..1, for the shader. */
    public static float leanFraction(float partialTick) {
        return Mth.clamp(Mth.lerp(partialTick, prevTilt, tilt) / FALL_ANGLE, -1.0F, 1.0F);
    }

    private static float leanFor(Player player, float partialTick) {
        if (player == trackedPlayer) {
            return fallenTicks > 0 ? 0 : Mth.lerp(partialTick, prevTilt, tilt);
        }
        float[] s = REMOTE_LEANS.get(player.getId());
        return s == null ? 0 : Mth.lerp(partialTick, s[0], s[1]);
    }

    /** Camera roll. Positive roll leans the view to the right. */
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (tilt == 0 && prevTilt == 0) return;
        float roll = Mth.lerp((float) event.getPartialTick(), prevTilt, tilt);
        event.setRoll(event.getRoll() + roll);
    }

    /** Leans the whole player model sideways from the feet, around their facing direction. */
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        pushedPose = false;
        if (event.isCanceled()) return;
        Player player = event.getEntity();
        if (player.getPose() == Pose.SWIMMING || player.isPassenger() || player.isSleeping()) return;

        float lean = leanFor(player, event.getPartialTick());
        if (Math.abs(lean) < 0.05F) return;

        float bodyYaw = Mth.rotLerp(event.getPartialTick(), player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        // Minecraft's forward vector for a yaw. Positive rotation around it tips the head to the player's right.
        float fx = -Mth.sin(bodyYaw);
        float fz = Mth.cos(bodyYaw);

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.mulPose(new Quaternionf().rotateAxis(lean * Mth.DEG_TO_RAD, fx, 0, fz));
        pushedPose = true;
    }

    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        if (pushedPose) {
            event.getPoseStack().popPose();
            pushedPose = false;
        }
    }

    /** Locks movement while ragdolled and makes the player stumble toward the lean. */
    public static void onMovementInput(MovementInputUpdateEvent event) {
        Input input = event.getInput();
        if (fallenTicks > 0) {
            input.forwardImpulse = 0;
            input.leftImpulse = 0;
            input.up = input.down = input.left = input.right = false;
            input.jumping = false;
            input.shiftKeyDown = false;
            return;
        }
        if (tilt != 0 && event.getEntity() instanceof LocalPlayer player) {
            int level = drunkLevel(player);
            if (level == 0) return;
            // Leaning right (positive tilt) drifts you right (negative leftImpulse). Weak when lightly drunk.
            float drift = 0.6F * Math.min(1.0F, severity(level) * 3.0F);
            input.leftImpulse = Mth.clamp(input.leftImpulse - tilt / FALL_ANGLE * drift, -1.0F, 1.0F);
        }
    }

    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, MouthMinigameMod.id("drunk_balance"), DrunkClientEffects::renderHud);
    }

    private static void renderHud(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) return;

        Font font = mc.font;
        int cx = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() - 62;

        if (fallenTicks > 0) {
            Component text = Component.translatable("hud.kingsrequiem.drunk.fallen");
            graphics.drawCenteredString(font, text, cx, y - 2, 0xFF5555);
            return;
        }

        float t = Mth.lerp(delta.getGameTimeDeltaPartialTick(false), prevTilt, tilt);
        int level = drunkLevel(player);
        // Hidden at low levels unless you're actually tipping a lot.
        if (level == 0 || (level < HUD_MIN_LEVEL && Math.abs(t) < 15.0F)) return;

        int half = 50;
        float danger = Mth.clamp(Math.abs(t) / FALL_ANGLE, 0, 1);

        graphics.fill(cx - half - 1, y - 1, cx + half + 1, y + 4, 0xA0000000);
        graphics.fill(cx - half, y, cx + half, y + 3, 0x60FFFFFF);
        graphics.fill(cx - 1, y - 2, cx + 1, y + 5, 0xFFFFFFFF);

        int r = (int) (255 * danger);
        int g = (int) (255 * (1 - danger));
        int color = 0xFF000000 | (r << 16) | (g << 8) | 0x20;
        int mx = cx + Math.round(Mth.clamp(t / FALL_ANGLE, -1, 1) * half);
        graphics.fill(mx - 2, y - 3, mx + 2, y + 6, color);

        boolean needLeft = t > 3;
        boolean needRight = t < -3;
        Component leftKey = mc.options.keyLeft.getTranslatedKeyMessage();
        Component rightKey = mc.options.keyRight.getTranslatedKeyMessage();
        graphics.drawString(font, leftKey, cx - half - 6 - font.width(leftKey), y - 2, needLeft ? 0xFFFF55 : 0x808080);
        graphics.drawString(font, rightKey, cx + half + 6, y - 2, needRight ? 0xFFFF55 : 0x808080);
    }
}
