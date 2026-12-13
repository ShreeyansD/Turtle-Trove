import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * Barrier class
 * A single, tall wall placed at the very end of the level: the barrier_rock.png
 * artwork
 * stretched vertically to fill the whole play-area height (and kept only a few
 * dozen pixels wide) so the turtle cannot swim past it. The solid rectangle it
 * occupies is stamped into the {@link CollisionMap} by {@link GamePanel}, which
 * is what actually stops the player; this class is only responsible for drawing
 * the stretched art. When the player collects the golden key the barrier is
 * removed from the scenery and its rectangle is cleared from the map.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
class Barrier implements Sprite {

    /** How long (in milliseconds) the rise-into-ceiling animation lasts. */
    private static final long RISE_DURATION_MS = 3000;
    /** Horizontal shake amplitude, in screen pixels, at the start of the rise. */
    private static final double SHAKE_AMPLITUDE = 4.0;
    /** How many full shake cycles occur per second while rising. */
    private static final double SHAKE_FREQUENCY = 14.0;

    // --- Keyhole painted onto the barrier rock (adjust freely) ---
    // Filename for the keyhole artwork. It is drawn on top of the rock and rides
    // the rock's rise/shake, so it needs no separate sprite or collision box.
    private static final String KEYHOLE_FILE = "keyhole.png";
    // Draw scale of the keyhole (a double). keyholeWidth*scale screen pixels wide.
    // 1.0 -> native size, 2.0 -> double, 0.5 -> half.
    private static final double KEYHOLE_SCALE = 2.6;
    // Position of the keyhole's top-left, in screen pixels, measured from the
    // rock's own top-left corner. Increase X to push it right across the wall,
    // increase Y to slide it down the wall. Both move with the rock as it rises.
    private static final int KEYHOLE_OFFSET_X = 100;
    private static final int KEYHOLE_OFFSET_Y = 485;

    private final BufferedImage image;
    // The keyhole art painted on the rock; null (and skipped) if it cannot load.
    private final BufferedImage keyhole;
    // World x of the wall's left edge.
    private final int x;
    // Drawn width (deliberately narrow) and the full play-area height.
    private final int drawnWidth;
    private final int drawnHeight;

    // --- "rise into the ceiling" opening animation state ---
    // True once the turtle has pressed the key into the wall and the rock is
    // lifting away. While true the sprite slides up and shakes.
    private boolean opening = false;
    // Elapsed animation time in milliseconds, used to drive the shake.
    private double elapsedMs = 0.0;
    // Progress of the rise, 0 (closed) to 1 (fully off the top edge).
    private double riseProgress = 0.0;

    /**
     * @param filename     path to the barrier artwork (barrier_rock.png)
     * @param x            world x of the wall's left edge
     * @param drawnWidth   drawn width in screen pixels (kept small)
     * @param drawnHeight  drawn height, equal to the whole level height
     */
    public Barrier(String filename, int x, int drawnWidth, int drawnHeight) {
        BufferedImage loaded;
        try {
            loaded = ImageIO.read(new File(filename));
            if (loaded == null) {
                throw new IOException("unreadable image: " + filename);
            }
        } catch (IOException e) {
            System.err.println("Could not load barrier art from " + filename);
            loaded = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        }
        this.image = loaded;
        this.x = x;
        this.drawnWidth = Math.max(1, drawnWidth);
        this.drawnHeight = Math.max(1, drawnHeight);

        // Load the keyhole art separately; a missing file just means no keyhole
        // is drawn (the rock and its collision are unaffected).
        BufferedImage kh;
        try {
            kh = ImageIO.read(new File(KEYHOLE_FILE));
            if (kh == null) {
                throw new IOException("unreadable image: " + KEYHOLE_FILE);
            }
        } catch (IOException e) {
            System.err.println("Could not load keyhole art from " + KEYHOLE_FILE);
            kh = null;
        }
        this.keyhole = kh;
    }

    /**
     * Starts the rise-into-ceiling animation. Idempotent: only the first call
     * begins it, so a repeated touch does not restart or speed it up.
     */
    public void startOpening() {
        if (!opening) {
            opening = true;
            elapsedMs = 0.0;
            riseProgress = 0.0;
        }
    }

    /** True once {@link #startOpening()} has been called. */
    public boolean isOpening() {
        return opening;
    }

    /** True once the rise animation has completed (rock is fully gone). */
    public boolean isFinished() {
        return opening && riseProgress >= 1.0;
    }

    /**
     * Advances the animation by {@code deltaSeconds}. The rise is eased so the
     * rock lifts off with a short pause before accelerating away.
     */
    public void update(double deltaSeconds) {
        if (!opening) {
            return;
        }
        elapsedMs += deltaSeconds * 1000.0;
        double linear = Math.min(1.0, elapsedMs / RISE_DURATION_MS);
        // Ease-out cubic: quick initial lift, settling as it clears the top.
        riseProgress = 1.0 - Math.pow(1.0 - linear, 3.0);
    }

    /**
     * The world y of the wall's bottom edge right now, i.e. where the open gap
     * begins. Equals {@code drawnHeight * (1 - riseProgress)} while rising, so
     * the caller can clear the collision map only for the band the rock has
     * vacated (the floor opens first as the pillar lifts).
     */
    public int getOpenFloorY() {
        return (int) Math.round(drawnHeight * (1.0 - riseProgress));
    }

    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        // Vertical offset: slide the whole pillar up by the eased rise amount.
        int destY = (int) Math.round(-riseProgress * drawnHeight);
        // Horizontal shake: a small sinusoidal jitter that fades out toward the
        // end so the rock settles as it disappears into the ceiling.
        int shakeX = 0;
        if (opening && riseProgress < 1.0) {
            double t = elapsedMs / 1000.0;
            double damp = 1.0 - riseProgress; // amplitude shrinks as it lifts
            shakeX = (int) Math.round(
                    SHAKE_AMPLITUDE * damp * Math.sin(t * Math.PI * 2.0 * SHAKE_FREQUENCY));
        }
        int destX = (int) Math.round(x) + shakeX;
        Object previousHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        // Stretch the whole source image to the tall, narrow rectangle so it
        // reads as a single pillar running the full height of the level.
        g.drawImage(image, destX, destY, destX + drawnWidth, destY + drawnHeight,
                0, 0, image.getWidth(), image.getHeight(), null);
        // Paint the keyhole on top, offset within the rock by the tunable
        // constants. Because it uses the rock's destX/destY (already shifted by
        // the rise and shake), it lifts and rattles together with the wall.
        if (keyhole != null) {
            int khW = Math.max(1, (int) Math.round(keyhole.getWidth() * KEYHOLE_SCALE));
            int khH = Math.max(1, (int) Math.round(keyhole.getHeight() * KEYHOLE_SCALE));
            int khX = destX + KEYHOLE_OFFSET_X;
            int khY = destY + KEYHOLE_OFFSET_Y;
            g.drawImage(keyhole, khX, khY, khX + khW, khY + khH,
                    0, 0, keyhole.getWidth(), keyhole.getHeight(), null);
        }
        if (previousHint != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, previousHint);
        }
    }

    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return 0; // the wall spans from the ceiling to the floor
    }

    /** Drawn width of the wall, in screen pixels (used for viewport culling). */
    public int getDrawnWidth() {
        return drawnWidth;
    }
}
