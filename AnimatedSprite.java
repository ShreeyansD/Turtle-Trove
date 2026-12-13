import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * AnimatedSprite class
 * A sprite that can switch between several sprite-sheet animations
 * (for example "idle" and "walk") and mirror itself horizontally to face the
 * direction the player last moved. Each frame is FRAME_SIZE x FRAME_SIZE
 * pixels in the source sheet and is drawn at SCALE times that size.
 * Animation timing is driven by the system clock (not by how often draw() is
 * called) so playback speed stays constant regardless of frame rate.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
class AnimatedSprite implements Sprite {

    /** Size of one frame in the source sprite sheets, in pixels. */
    public static final int FRAME_SIZE = 48;
    /** Draw scale factor (a 48x48 frame is rendered at 144x144). */
    public static final int SCALE = 3;
    /** Default playback speed for animations, in frames per second. */
    public static final int DEFAULT_FPS = 8;
    /** Alpha above this counts as part of the visible body. */
    private static final int ALPHA_THRESHOLD = 128;

    // Name -> sprite sheet image
    private final Map<String, BufferedImage> sheets = new HashMap<>();
    // Name -> number of frames in that sheet
    private final Map<String, Integer> frameCounts = new HashMap<>();
    // Name -> playback speed of that sheet
    private final Map<String, Integer> frameRates = new HashMap<>();

    // Position, bounds, and facing all come from the Swing-free movement logic
    private final MovementState movement;

    // Name of the animation currently being played
    private String current;
    // Timestamp when the current animation started, so it plays from frame 0
    private long animStartMs = System.currentTimeMillis();

    /**
     * Creates a sprite whose position and facing come from the given state.
     *
     * @param movement       the movement state driving this sprite
     * @param startingAnim   the animation to play initially (e.g. "idle")
     */
    public AnimatedSprite(MovementState movement, String startingAnim) {
        this.movement = movement;
        this.current = startingAnim;
    }

    /**
     * Loads a single-row sprite sheet and registers it under a name.
     * The frame count is derived from the sheet width.
     *
     * @param name     animation name used with setAnimation
     * @param filename path to the PNG sprite sheet
     * @return this sprite, so addAnimation calls can be chained
     */
    public AnimatedSprite addAnimation(String name, String filename) {
        return addAnimation(name, filename, DEFAULT_FPS);
    }

    /**
     * Loads a single-row sprite sheet and registers it under a name.
     *
     * @param name     animation name used with setAnimation
     * @param filename path to the PNG sprite sheet
     * @param fps      playback speed in frames per second
     * @return this sprite, so addAnimation calls can be chained
     */
    public AnimatedSprite addAnimation(String name, String filename, int fps) {
        try {
            BufferedImage sheet = ImageIO.read(new File(filename));
            if (sheet == null) {
                throw new IOException("unreadable image: " + filename);
            }
            sheets.put(name, sheet);
            frameCounts.put(name, Math.max(1, sheet.getWidth() / FRAME_SIZE));
            frameRates.put(name, Math.max(1, fps));
        } catch (IOException e) {
            System.err.println("Could not load animation '" + name + "' from " + filename);
            e.printStackTrace();
        }
        return this;
    }

    /**
     * Switches to another registered animation. Re-selecting the current
     * animation does nothing, so a looping walk cycle is not restarted while
     * the player is moving.
     *
     * @param name animation name previously passed to addAnimation
     */
    public void setAnimation(String name) {
        if (name.equals(current) || !sheets.containsKey(name)) {
            return;
        }
        current = name;
        animStartMs = System.currentTimeMillis();
    }

    /** Name of the animation currently being played. */
    public String getAnimation() {
        return current;
    }

    /**
     * Draws the current animation frame, mirrored horizontally when the
     * movement state says the sprite is facing left.
     */
    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        BufferedImage sheet = sheets.get(current);
        if (sheet == null) {
            return;
        }

        int frames = frameCounts.get(current);
        long frameDurationMs = 1000L / frameRates.get(current);
        long elapsedMs = System.currentTimeMillis() - animStartMs;
        int currentFrame = (int) ((elapsedMs / frameDurationMs) % frames);

        int srcX = currentFrame * FRAME_SIZE;
        int destSize = FRAME_SIZE * SCALE;
        int px = (int) Math.round(xx);
        int py = (int) Math.round(yy);

        AffineTransform previous = g.getTransform();
        if (movement.getFacing() < 0) {
            // Mirror around the vertical center line of the drawn sprite
            g.translate(px + destSize, py);
            g.scale(-1, 1);
            g.drawImage(sheet, 0, 0, destSize, destSize,
                    srcX, 0, srcX + FRAME_SIZE, FRAME_SIZE, null);
            g.setTransform(previous);
        } else {
            g.drawImage(sheet, px, py, px + destSize, py + destSize,
                    srcX, 0, srcX + FRAME_SIZE, FRAME_SIZE, null);
        }
    }

    /**
     * Bounding box of the visible body across every frame of every registered
     * animation, expressed in frame-local source pixels: {minX, minY, maxX,
     * maxY}. Because sprite sheets are laid out as 48 px frames in a row, each
     * opaque pixel is folded back into its own frame before being merged, so
     * the result describes one frame rather than the whole strip.
     *
     * @return the frame-local ink bounds, or null when no animation loaded
     */
    public int[] getInkBounds() {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = -1;
        int maxY = -1;
        for (BufferedImage sheet : sheets.values()) {
            AlphaMask mask = new AlphaMask(sheet.getWidth(), sheet.getHeight(),
                    sheet.getRGB(0, 0, sheet.getWidth(), sheet.getHeight(), null, 0,
                            sheet.getWidth()),
                    ALPHA_THRESHOLD);
            for (int y = 0; y < mask.getHeight(); y++) {
                for (int x = 0; x < mask.getWidth(); x++) {
                    if (mask.isOpaque(x, y)) {
                        int localX = x % FRAME_SIZE;
                        minX = Math.min(minX, localX);
                        maxX = Math.max(maxX, localX);
                        minY = Math.min(minY, y);
                        maxY = Math.max(maxY, y);
                    }
                }
            }
        }
        if (maxX < 0) {
            return null;
        }
        return new int[]{minX, minY, maxX, maxY};
    }

    /**
     * Sets the movement state's hitbox to the visible body of this sprite, with
     * the insets scaled to screen pixels. The horizontal insets are made equal
     * because the sprite is mirrored when facing left, so a symmetric box stays
     * correct in both directions.
     *
     * @param paddingPx source pixels to add around the visible body; use a
     *                  negative value to tighten the box inside the artwork
     */
    public void applyAlphaHitbox(int paddingPx) {
        int[] bounds = getInkBounds();
        if (bounds == null) {
            return;
        }
        int left = bounds[0] - paddingPx;
        int top = bounds[1] - paddingPx;
        int right = (FRAME_SIZE - 1 - bounds[2]) - paddingPx;
        int bottom = (FRAME_SIZE - 1 - bounds[3]) - paddingPx;
        // Mirror-safe: use the larger of the two horizontal insets on both sides
        int horizontal = Math.max(0, Math.max(left, right));
        movement.setHitboxInsets(horizontal * SCALE,
                Math.max(0, top) * SCALE,
                horizontal * SCALE,
                Math.max(0, bottom) * SCALE);
    }

    // Method to get x value for draw
    @Override
    public double getX() {
        return movement.getX();
    }

    // Method to get y value for draw
    @Override
    public double getY() {
        return movement.getY();
    }
}
