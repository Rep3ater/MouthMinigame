package ladysnake.mouthminigame.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.cutscene.Cutscene;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Full-screen cutscene viewer. The older cutscenes use PNG frame sequences; WIGGLYPAINT
 * decodes and plays the supplied animated GIF as a full-screen texture.
 */
public class CutsceneScreen extends Screen {
    private static final Logger LOGGER = LoggerFactory.getLogger(CutsceneScreen.class);
    // The sheep and bull sequences support five authored frames. The repository currently
    // supplies frames 0-2, so missing 3-4 fall back to a ping-pong pass until the art is added.
    private static final int[] FIVE_FRAME_SOURCE = {0, 1, 2, 3, 4};
    private static final int[] THREE_FRAME_FALLBACK = {0, 1, 2, 1, 0};
    private static final int FRAME_TICKS = 2;

    private int frameCount() {
        return this.type == Cutscene.Type.SHEEP || this.type == Cutscene.Type.BULL
            ? FIVE_FRAME_SOURCE.length : 3;
    }

    private int currentSourceFrame() {
        if (this.type != Cutscene.Type.SHEEP && this.type != Cutscene.Type.BULL) return this.frame;
        int candidate = FIVE_FRAME_SOURCE[this.frame];
        if (candidate <= 2) return candidate;

        String folder = this.type.name().toLowerCase(java.util.Locale.ROOT);
        ResourceLocation requested = MouthMinigameMod.id(
            "textures/cutscene/" + folder + "/frame_" + candidate + ".png"
        );
        return this.minecraft.getResourceManager().getResource(requested).isPresent()
            ? candidate : THREE_FRAME_FALLBACK[this.frame];
    }
    private static final int DURATION_TICKS = Cutscene.DURATION_TICKS;
    private static final int IMAGE_WIDTH = 355;
    private static final int IMAGE_HEIGHT = 261;
    private ResourceLocation gifResource() {
        return switch (this.type) {
            case WIGGLYPAINT -> MouthMinigameMod.id("textures/cutscene/wigglypaint.gif");
            case SPARE -> MouthMinigameMod.id("textures/cutscene/spared.gif");
            case KILL -> MouthMinigameMod.id("textures/cutscene/morto.gif");
            default -> MouthMinigameMod.id("textures/cutscene/wigglypaint.gif");
        };
    }
    private static final ResourceLocation GIF_TEXTURE =
        MouthMinigameMod.id("cutscene/wigglypaint_dynamic");

    private final Cutscene.Type type;
    private int frame;
    private int frameTimer;
    private int elapsed;
    private List<GifFrame> gifFrames = List.of();
    private DynamicTexture gifTexture;

    public CutsceneScreen(Cutscene.Type type) {
        super(Component.literal(""));
        this.type = type;
    }

    @Override
    protected void init() {
        super.init();
        if (this.type.usesGif()) {
            loadGif();
        }
    }

    @Override
    public boolean isPauseScreen() {
        // Let the integrated server continue ticking while this cutscene is on screen.
        // Asmoday's scene waits for the same server-tick duration before returning to his throne.
        return !this.type.usesGif();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xFF000000);

        if (this.type == Cutscene.Type.WIGGLYPAINT) {
            renderGif(graphics);
            return;
        }

        String folder = this.type.name().toLowerCase(java.util.Locale.ROOT);
        ResourceLocation texture = MouthMinigameMod.id(
            "textures/cutscene/" + folder + "/frame_" + currentSourceFrame() + ".png");

        float scale = Math.min(this.width / (float) IMAGE_WIDTH, this.height / (float) IMAGE_HEIGHT);
        int width = Math.max(1, Math.round(IMAGE_WIDTH * scale));
        int height = Math.max(1, Math.round(IMAGE_HEIGHT * scale));
        int x = (this.width - width) / 2;
        int y = (this.height - height) / 2;

        graphics.blit(texture, x, y, 0.0F, 0.0F, width, height, IMAGE_WIDTH, IMAGE_HEIGHT);
    }

    private void renderGif(GuiGraphics graphics) {
        if (this.gifTexture == null || this.gifFrames.isEmpty()) {
            return;
        }

        BufferedImage current = this.gifFrames.get(this.frame).image();
        float scale = Math.min(this.width / (float) current.getWidth(),
            this.height / (float) current.getHeight());
        int width = Math.max(1, Math.round(current.getWidth() * scale));
        int height = Math.max(1, Math.round(current.getHeight() * scale));
        int x = (this.width - width) / 2;
        int y = (this.height - height) / 2;

        graphics.blit(GIF_TEXTURE, x, y, 0.0F, 0.0F, width, height,
            current.getWidth(), current.getHeight());
    }

    @Override
    public void tick() {
        this.elapsed++;

        if (this.type == Cutscene.Type.WIGGLYPAINT) {
            tickGif();
        } else {
            this.frameTimer++;
            if (this.frameTimer >= FRAME_TICKS) {
                this.frameTimer = 0;
                this.frame = (this.frame + 1) % frameCount();
            }
        }

        if (this.elapsed >= DURATION_TICKS) {
            this.minecraft.setScreen(null);
        }
    }

    private void tickGif() {
        if (this.gifFrames.isEmpty()) {
            return;
        }

        this.frameTimer++;
        while (this.frameTimer >= this.gifFrames.get(this.frame).durationTicks()) {
            this.frameTimer -= this.gifFrames.get(this.frame).durationTicks();
            this.frame = (this.frame + 1) % this.gifFrames.size();
            uploadGifFrame(this.gifFrames.get(this.frame).image());
        }
    }

    private void loadGif() {
        try {
            this.gifFrames = readGifFrames();
            if (this.gifFrames.isEmpty()) {
                LOGGER.warn("The Asmoday cutscene GIF contains no frames: {}", gifResource());
                return;
            }

            this.gifTexture = new DynamicTexture(toNativeImage(this.gifFrames.get(0).image()));
            this.minecraft.getTextureManager().register(GIF_TEXTURE, this.gifTexture);
        } catch (Exception exception) {
            this.gifFrames = List.of();
            this.gifTexture = null;
            LOGGER.error("Could not load Asmoday's cutscene GIF: {}", gifResource(), exception);
        }
    }

    private List<GifFrame> readGifFrames() throws IOException {
        List<GifFrame> frames = new ArrayList<>();

        try (InputStream stream = this.minecraft.getResourceManager().open(gifResource());
             ImageInputStream imageInput = ImageIO.createImageInputStream(stream)) {
            if (imageInput == null) {
                throw new IOException("ImageIO could not create an input stream for " + GIF_RESOURCE);
            }

            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw new IOException("No GIF image reader is available for " + GIF_RESOURCE);
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, false, false);
                int frameCount = Math.min(reader.getNumImages(true), 300);
                if (frameCount <= 0) {
                    return List.of();
                }

                int canvasWidth = reader.getWidth(0);
                int canvasHeight = reader.getHeight(0);
                IIOMetadata streamMetadata = reader.getStreamMetadata();
                if (streamMetadata != null) {
                    Node descriptor = findNode(
                        streamMetadata.getAsTree("javax_imageio_gif_stream_1.0"),
                        "LogicalScreenDescriptor");
                    canvasWidth = intAttribute(descriptor, "logicalScreenWidth", canvasWidth);
                    canvasHeight = intAttribute(descriptor, "logicalScreenHeight", canvasHeight);
                }

                BufferedImage canvas = new BufferedImage(
                    canvasWidth, canvasHeight, BufferedImage.TYPE_INT_ARGB);

                for (int index = 0; index < frameCount; index++) {
                    IIOMetadata metadata = reader.getImageMetadata(index);
                    Node root = metadata == null
                        ? null
                        : metadata.getAsTree("javax_imageio_gif_image_1.0");
                    Node descriptor = findNode(root, "ImageDescriptor");
                    Node control = findNode(root, "GraphicControlExtension");

                    BufferedImage frameImage = reader.read(index);
                    int left = intAttribute(descriptor, "imageLeftPosition", 0);
                    int top = intAttribute(descriptor, "imageTopPosition", 0);
                    if (frameImage.getWidth() == canvasWidth && frameImage.getHeight() == canvasHeight) {
                        left = 0;
                        top = 0;
                    }

                    BufferedImage beforeFrame = copyImage(canvas);
                    Graphics2D graphics = canvas.createGraphics();
                    graphics.setComposite(AlphaComposite.SrcOver);
                    graphics.drawImage(frameImage, left, top, null);
                    graphics.dispose();

                    int delayCentiseconds = intAttribute(control, "delayTime", 10);
                    if (delayCentiseconds <= 0) {
                        delayCentiseconds = 10;
                    }
                    int durationTicks = Math.max(1, (delayCentiseconds * 10 + 49) / 50);
                    frames.add(new GifFrame(copyImage(canvas), durationTicks));

                    String disposal = stringAttribute(control, "disposalMethod", "none");
                    if ("restoreToBackgroundColor".equals(disposal)) {
                        clearRect(canvas, left, top, frameImage.getWidth(), frameImage.getHeight());
                    } else if ("restoreToPrevious".equals(disposal)) {
                        canvas = beforeFrame;
                    }
                }
            } finally {
                reader.dispose();
            }
        }

        return List.copyOf(frames);
    }

    private void uploadGifFrame(BufferedImage frame) {
        if (this.gifTexture == null) {
            return;
        }

        NativeImage pixels = this.gifTexture.getPixels();
        if (pixels.getWidth() != frame.getWidth() || pixels.getHeight() != frame.getHeight()) {
            return;
        }

        for (int y = 0; y < frame.getHeight(); y++) {
            for (int x = 0; x < frame.getWidth(); x++) {
                int argb = frame.getRGB(x, y);
                int abgr = (argb & 0xFF00FF00)
                    | ((argb & 0x00FF0000) >>> 16)
                    | ((argb & 0x000000FF) << 16);
                pixels.setPixelRGBA(x, y, abgr);
            }
        }
        this.gifTexture.upload();
    }

    private static NativeImage toNativeImage(BufferedImage frame) {
        NativeImage image = new NativeImage(frame.getWidth(), frame.getHeight(), false);
        for (int y = 0; y < frame.getHeight(); y++) {
            for (int x = 0; x < frame.getWidth(); x++) {
                int argb = frame.getRGB(x, y);
                int abgr = (argb & 0xFF00FF00)
                    | ((argb & 0x00FF0000) >>> 16)
                    | ((argb & 0x000000FF) << 16);
                image.setPixelRGBA(x, y, abgr);
            }
        }
        return image;
    }

    private static BufferedImage copyImage(BufferedImage source) {
        BufferedImage copy = new BufferedImage(
            source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = copy.createGraphics();
        graphics.setComposite(AlphaComposite.Src);
        graphics.drawImage(source, 0, 0, null);
        graphics.dispose();
        return copy;
    }

    private static void clearRect(BufferedImage image, int x, int y, int width, int height) {
        Graphics2D graphics = image.createGraphics();
        graphics.setComposite(AlphaComposite.Clear);
        graphics.fillRect(x, y, width, height);
        graphics.dispose();
    }

    private static Node findNode(Node root, String name) {
        if (root == null) {
            return null;
        }
        if (name.equals(root.getNodeName())) {
            return root;
        }
        for (Node child = root.getFirstChild(); child != null; child = child.getNextSibling()) {
            Node found = findNode(child, name);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static int intAttribute(Node node, String name, int fallback) {
        String value = stringAttribute(node, name, null);
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static String stringAttribute(Node node, String name, String fallback) {
        if (node == null) {
            return fallback;
        }
        NamedNodeMap attributes = node.getAttributes();
        if (attributes == null) {
            return fallback;
        }
        Node attribute = attributes.getNamedItem(name);
        return attribute == null ? fallback : attribute.getNodeValue();
    }

    @Override
    public void removed() {
        if (this.gifTexture != null && this.minecraft != null) {
            this.minecraft.getTextureManager().release(GIF_TEXTURE);
            this.gifTexture = null;
        }
        super.removed();
    }

    @Override
    public boolean keyPressed(int keyCode, int x, int y) {
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        return true;
    }

    private record GifFrame(BufferedImage image, int durationTicks) {}
}