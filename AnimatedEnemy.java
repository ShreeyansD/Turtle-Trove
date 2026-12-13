import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * AnimatedEnemy base class
 * Shared machinery for the clock-driven level-1 enemies (jellyfish, swordfish,
 * and later the eel, octopus, anglerfish and turtle). All of the AWT and image
 * decoding lives here so the concrete subclasses can stay small and focused on
 * just their own motion: a jellyfish supplies a vertical bob through
 * {@link #getY()}, a swordfish a horizontal patrol through {@link #getX()}.
 *
 * Responsibilities kept in the base:
 *  - decoding the walk sprite sheet (a single row of {@link #FRAME_SIZE} px
 *    frames; the frame count is derived from the sheet width) and the optional
 *    attack sprite sheet;
 *  - measuring the visible body's pixel bounds from the sheets so the hitbox
 *    hugs the drawn creature rather than the whole transparent frame;
 *  - the walk/attack animation clock and {@link #draw(Graphics2D, double,
 *    double, int, int)} which blits the correct frame at the subclass-supplied
 *    position, nearest-neighbour scaled, and optionally mirrored horizontally;
 *  - a short timed "attack" flash ({@link #triggerAttack(long)}).
 *
 * Both the animation and the (subclass) motion are driven from the system clock
 * rather than from how often {@code draw} is called, so an enemy travels a
 * constant number of pixels per second regardless of frame rate and needs no
 * per-tick update hook from the game loop.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
abstract class AnimatedEnemy implements Sprite {

    /** Size of one frame in the source sprite sheets, in pixels. */
    protected static final int FRAME_SIZE = 48;
    /** Draw scale factor (a 48x48 frame is rendered at 144x144). */
    protected static final int SCALE = 3;
    /** Playback speed of the walk cycle, in frames per second. */
    protected static final int FPS = 6;
    /** Milliseconds each walk frame is displayed. */
    protected static final long FRAME_DURATION_MS = 1000L / FPS;
    /** Playback speed of the attack cycle, in frames per second (snappier). */
    protected static final int ATTACK_FPS = 12;
    /** Milliseconds each attack frame is displayed. */
    protected static final long ATTACK_FRAME_DURATION_MS = 1000L / ATTACK_FPS;
    /** Alpha above this counts as part of the visible body. */
    private static final int ALPHA_THRESHOLD = 128;
    /** Source pixels to trim from the ink box so the hitbox hugs the body. */
    private static final int HITBOX_PADDING = 2;

    // Walk sheet and its frame count.
    private final BufferedImage sheet;
    private final int frameCount;

    // Optional attack sheet and its frame count; drawn in place of the walk
    // cycle for a short window after the enemy lands a hit. May be null.
    private final BufferedImage attackSheet;
    private final int attackFrameCount;

    // Optional idle sheet and its frame count; drawn instead of the walk cycle
    // while a subclass's {@link #showIdle()} reports true (e.g. the eel lurking
    // before it wakes to chase). May be null, in which case the walk cycle is
    // used at all times.
    private final BufferedImage idleSheet;
    private final int idleFrameCount;

    // Attack window, in wall-clock milliseconds. The attack frames show while
    // System.currentTimeMillis() < attackEndMs, cycled from attackStartMs so the
    // animation always begins on its first frame.
    private volatile long attackStartMs = 0;
    private volatile long attackEndMs = 0;

    // Frame-local ink bounds of the visible body (source px, padding applied and
    // clamped), merged across every frame of both sheets.
    private int inkMinX;
    private int inkMinY;
    private int inkMaxX;
    private int inkMaxY;

    // When true, the horizontal hitbox is made symmetric about the frame centre
    // so it stays correct when the sprite is mirrored while turning around.
    // Enemies that never mirror (the jellyfish) leave this false and keep the
    // tight, body-hugging box.
    private boolean mirrorSafeHorizontal = false;

    // Shared launch timestamp, so the walk animation can be expressed as time
    // since the enemy was created.
    private final long launchMs = System.currentTimeMillis();

    /**
     * @param walkFilename     path to the walk sprite sheet PNG
     * @param attackFilename   path to the attack sprite sheet PNG (may be null)
     */
    protected AnimatedEnemy(String walkFilename, String attackFilename) {
        this(walkFilename, attackFilename, null);
    }

    /**
     * @param walkFilename     path to the walk sprite sheet PNG
     * @param attackFilename   path to the attack sprite sheet PNG (may be null)
     * @param idleFilename     path to the idle sprite sheet PNG (may be null);
     *                         shown while {@link #showIdle()} reports true
     */
    protected AnimatedEnemy(String walkFilename, String attackFilename,
                            String idleFilename) {
        BufferedImage loaded;
        try {
            loaded = ImageIO.read(new File(walkFilename));
            if (loaded == null) {
                throw new IOException("unreadable image: " + walkFilename);
            }
        } catch (IOException e) {
            System.err.println("Could not load enemy walk sheet from " + walkFilename);
            e.printStackTrace();
            loaded = new BufferedImage(FRAME_SIZE, FRAME_SIZE, BufferedImage.TYPE_INT_ARGB);
        }
        this.sheet = loaded;
        this.frameCount = Math.max(1, sheet.getWidth() / FRAME_SIZE);

        // Optional attack sheet; left null on any failure so the enemy simply
        // never shows an attack and keeps using the walk cycle.
        BufferedImage attackLoaded = null;
        try {
            if (attackFilename != null) {
                attackLoaded = ImageIO.read(new File(attackFilename));
                if (attackLoaded == null) {
                    throw new IOException("unreadable image: " + attackFilename);
                }
            }
        } catch (IOException e) {
            System.err.println("Could not load enemy attack sheet from " + attackFilename);
            attackLoaded = null;
        }
        this.attackSheet = attackLoaded;
        this.attackFrameCount =
                (attackSheet == null) ? 0 : Math.max(1, attackSheet.getWidth() / FRAME_SIZE);

        // Optional idle sheet; left null on any failure (and for the two-argument
        // subclasses) so showIdle() simply keeps using the walk cycle.
        BufferedImage idleLoaded = null;
        try {
            if (idleFilename != null) {
                idleLoaded = ImageIO.read(new File(idleFilename));
                if (idleLoaded == null) {
                    throw new IOException("unreadable image: " + idleFilename);
                }
            }
        } catch (IOException e) {
            System.err.println("Could not load enemy idle sheet from " + idleFilename);
            idleLoaded = null;
        }
        this.idleSheet = idleLoaded;
        this.idleFrameCount =
                (idleSheet == null) ? 0 : Math.max(1, idleSheet.getWidth() / FRAME_SIZE);

        // Merge the visible-body ink bounds across the walk and attack sheets
        // (see inkBounds). The idle sheet is intentionally excluded so the hitbox
        // matches the body shown while the enemy is actually threatening the player.
        int[] walk = inkBounds(sheet);
        int[] attack = (attackSheet == null) ? null : inkBounds(attackSheet);
        int minX = walk[0];
        int minY = walk[1];
        int maxX = walk[2];
        int maxY = walk[3];
        if (attack != null) {
            minX = Math.min(minX, attack[0]);
            minY = Math.min(minY, attack[1]);
            maxX = Math.max(maxX, attack[2]);
            maxY = Math.max(maxY, attack[3]);
        }
        if (maxX < 0) { // fully transparent sheet: fall back to the whole frame
            minX = 0;
            minY = 0;
            maxX = FRAME_SIZE - 1;
            maxY = FRAME_SIZE - 1;
        }
        // Tighten a couple of source pixels off each edge so the box sits just
        // inside the drawn body (like the turtle's applyAlphaHitbox(-2)).
        this.inkMinX = minX + HITBOX_PADDING;
        this.inkMinY = minY + HITBOX_PADDING;
        this.inkMaxX = maxX - HITBOX_PADDING;
        this.inkMaxY = maxY - HITBOX_PADDING;
    }

    /**
     * True while the enemy should play its idle animation instead of its walk
     * cycle. The default is false (the jellyfish and swordfish always walk); a
     * subclass that has a dormant/idle state, like the eel before it wakes to
     * chase, overrides this. When it returns true and an idle sheet was loaded,
     * {@link #draw} plays that sheet instead of the walk cycle.
     */
    protected boolean showIdle() {
        return false;
    }

    /**
     * Frame-local ink bounds of the visible body (source px), merged across every
     * frame of a single-row sheet. Because the sheet is 48 px frames in one row,
     * each opaque pixel is folded back into its own frame before being merged, so
     * the result describes one frame rather than the whole strip.
     *
     * @return {minX, minY, maxX, maxY}, or {-1, -1, -1, -1} if fully transparent
     */
    private static int[] inkBounds(BufferedImage img) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE;
        int maxX = -1, maxY = -1;
        AlphaMask mask = new AlphaMask(img.getWidth(), img.getHeight(),
                img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0,
                        img.getWidth()),
                ALPHA_THRESHOLD);
        for (int my = 0; my < mask.getHeight(); my++) {
            for (int mx = 0; mx < mask.getWidth(); mx++) {
                if (mask.isOpaque(mx, my)) {
                    int localX = mx % FRAME_SIZE;
                    minX = Math.min(minX, localX);
                    maxX = Math.max(maxX, localX);
                    minY = Math.min(minY, my);
                    maxY = Math.max(maxY, my);
                }
            }
        }
        if (maxX < 0) {
            return new int[]{-1, -1, -1, -1};
        }
        return new int[]{minX, minY, maxX, maxY};
    }

    /**
     * The current animation clock for the walk cycle, in milliseconds since this
     * enemy began moving. The default runs continuously from construction; a
     * subclass that stays dormant until some event (e.g. the swordfish until the
     * first key press) overrides this to return 0 until then.
     */
    protected long animationElapsedMs() {
        return System.currentTimeMillis() - launchMs;
    }

    /**
     * True while the enemy should be drawn mirrored horizontally (facing left).
     * The default never mirrors; the swordfish overrides this to face its
     * direction of travel.
     */
    protected boolean facingLeft() {
        return false;
    }

    /**
     * Axis-aligned hitbox of the visible body in world pixels, as
     * {x, y, width, height}, positioned from the subclass's current
     * {@link #getX()} / {@link #getY()}.
     */
    public double[] getHitbox() {
        return hitboxAt((int) Math.round(getX()), (int) Math.round(getY()));
    }

    /**
     * Hitbox used to decide whether this enemy damages the player. Defaults to
     * the collision hitbox, but subclasses whose visible body is a thin shape
     * (e.g. an eel) may override this with a taller box so the player's centre
     * is reliably inside it and a near miss still registers.
     *
     * @return {x, y, width, height} in world pixels
     */
    public double[] getDamageHitbox() {
        return getHitbox();
    }

    /**
     * The visible-body hitbox as it would sit if the sprite's top-left corner
     * were at world pixel {@code (px, py)}. Subclasses that steer their motion
     * against the {@link SolidWorld} (e.g. the eel probing candidate positions
     * for rocks and coral) call this to test a hypothetical placement without
     * committing to it.
     */
    protected double[] hitboxAt(int px, int py) {
        int leftInset;
        int rightInset;
        if (mirrorSafeHorizontal) {
            // Symmetric so the box stays correct when the sprite is mirrored.
            int inset = Math.max(0, Math.max(inkMinX, (FRAME_SIZE - 1) - inkMaxX));
            leftInset = inset;
            rightInset = inset;
        } else {
            leftInset = inkMinX;
            rightInset = inkMaxX;
        }
        double left = px + (double) leftInset * SCALE;
        double top = py + (double) inkMinY * SCALE;
        double w = Math.max(1, (double) (rightInset - leftInset + 1) * SCALE);
        double h = Math.max(1, (double) (inkMaxY - inkMinY + 1) * SCALE);
        return new double[]{left, top, w, h};
    }

    /**
     * Makes the horizontal hitbox symmetric about the frame centre. Subclasses
     * that mirror themselves while turning around call this from their
     * constructor so the hitbox stays correct in both facings.
     */
    protected void setMirrorSafeHorizontal(boolean value) {
        this.mirrorSafeHorizontal = value;
    }

    /** Drawn side length of the sprite, in screen pixels (48 * 3 = 144). */
    public static int drawnSize() {
        return FRAME_SIZE * SCALE;
    }

    /** Drawn width of the visible sprite, in screen pixels. */
    public int getDrawnWidth() {
        return drawnSize();
    }

    /** Drawn height of the visible sprite, in screen pixels. */
    public int getDrawnHeight() {
        return drawnSize();
    }

    /**
     * Starts the attack animation for a short period. The next
     * {@code durationMs} of frames will be drawn from the attack sheet rather
     * than the walk sheet, then the enemy reverts to walking automatically.
     * Calling this while an attack is already running just restarts it from the
     * first attack frame.
     *
     * @param durationMs how long (in milliseconds) to keep showing the attack
     */
    public void triggerAttack(long durationMs) {
        if (attackSheet == null || attackFrameCount <= 0 || durationMs <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        this.attackStartMs = now;
        this.attackEndMs = now + durationMs;
    }

    /** True if the attack animation is currently active (used by draw). */
    private boolean isAttacking(long now) {
        return attackSheet != null && attackFrameCount > 0 && now < attackEndMs;
    }

    /**
     * Draws the current animation frame at the enemy's own position
     * ({@link #getX()} / {@link #getY()}, not the caller's arguments), nearest-
     * neighbour scaled, and mirrored when {@link #facingLeft()} reports so.
     */
    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        long now = System.currentTimeMillis();

        // While attacking we cycle the attack sheet fast (measured from the moment
        // the attack was triggered, so it always starts on frame 0). Otherwise a
        // dormant enemy plays its idle cycle (if it has one), and a moving enemy
        // plays the walk cycle; both off the subclass animation clock.
        if (isAttacking(now)) {
            drawSheet(g, attackSheet, attackFrameCount, now - attackStartMs,
                    ATTACK_FRAME_DURATION_MS);
        } else if (showIdle() && idleSheet != null && idleFrameCount > 0) {
            drawSheet(g, idleSheet, idleFrameCount, animationElapsedMs(),
                    FRAME_DURATION_MS);
        } else {
            drawSheet(g, sheet, frameCount, animationElapsedMs(), FRAME_DURATION_MS);
        }
    }

    /**
     * Blits the current frame of {@code active} (a single row of
     * {@link #FRAME_SIZE} px frames) at the enemy's own {@link #getX()} /
     * {@link #getY()}, nearest-neighbour scaled, and mirrored when
     * {@link #facingLeft()} reports so. The frame index is derived from
     * {@code clockMs} divided by {@code frameDurationMs}, so callers control both
     * which sheet plays and how fast. A null or empty sheet draws nothing.
     *
     * <p>This is factored out of {@link #draw} so a subclass that adds extra
     * animation states (e.g. the eel's idle cycle, shown while it is not yet
     * chasing) can reuse the exact same scaling/mirroring path.
     */
    protected final void drawSheet(Graphics2D g, BufferedImage active, int activeFrames,
                                   long clockMs, long frameDurationMs) {
        if (active == null || activeFrames <= 0) {
            return;
        }
        int currentFrame = (int) ((clockMs / frameDurationMs) % activeFrames);
        int srcX = currentFrame * FRAME_SIZE;

        int destSize = FRAME_SIZE * SCALE;
        int px = (int) Math.round(getX());
        int py = (int) Math.round(getY());

        Object previousHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        if (facingLeft()) {
            // The sheets are authored facing right; mirror around the vertical
            // centre line of the drawn sprite so the enemy faces its motion.
            AffineTransform previous = g.getTransform();
            g.translate(px + destSize, py);
            g.scale(-1, 1);
            g.drawImage(active, 0, 0, destSize, destSize,
                    srcX, 0, srcX + FRAME_SIZE, FRAME_SIZE, null);
            g.setTransform(previous);
        } else {
            g.drawImage(active, px, py, px + destSize, py + destSize,
                    srcX, 0, srcX + FRAME_SIZE, FRAME_SIZE, null);
        }

        if (previousHint != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, previousHint);
        }
    }

}



