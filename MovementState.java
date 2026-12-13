/**
 * MovementState class
 * Pure game-logic class (no Swing/AWT imports) that tracks which direction
 * keys are held down and advances the player's position over time.
 * update() takes a delta time in seconds, so the turtle moves at a constant
 * speed no matter how often (or irregularly) the caller ticks the game.
 *
 * Collision duties kept here:
 *  - a tight hitbox described as insets from the sprite's drawn frame, so the
 *    turtle collides with its visible body instead of the whole 144 px frame;
 *  - axis-separated collision against a SolidWorld (the pixel-accurate reef),
 *    which lets the turtle slide along obstacles rather than sticking;
 *  - window clamping so the player can never leave the play area.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
public class MovementState {

    /** Logical movement directions, kept Swing-free (no KeyEvent constants). */
    public enum Direction {
        UP, DOWN, LEFT, RIGHT
    }

    // Diagonal input is scaled by this so diagonal speed equals cardinal speed
    private static final double DIAGONAL_FACTOR = 1.0 / Math.sqrt(2.0);
    // How far to nudge the player when a resize leaves it inside an obstacle
    private static final int ESCAPE_STEP = 4;
    private static final int MAX_ESCAPE_STEPS = 500;

    // Current position of the sprite's drawn frame (top-left corner, pixels)
    private double x;
    private double y;
    // Size of the drawn frame, in pixels (e.g. 48 px frame at 3x = 144)
    private final int spriteWidth;
    private final int spriteHeight;
    // Movement speed in pixels per second. Mutable so a purchased upgrade can
    // raise it mid-run.
    private double speed;
    // Size of the play area (the window), refreshed by GamePanel each tick
    private int worldWidth;
    private int worldHeight;

    // Transparent padding of the frame, measured from each edge inward, that
    // the hitbox excludes. All zero means the hitbox is the whole frame.
    private int insetLeft;
    private int insetTop;
    private int insetRight;
    private int insetBottom;

    // Obstacle map (null = no obstacles, only the window bounds apply)
    private SolidWorld solids;

    // Held-key state: true while the player keeps the key pressed
    private boolean up;
    private boolean down;
    private boolean left;
    private boolean right;

    // 1 = facing right, -1 = facing left; remembers the last horizontal direction
    private int facing = 1;

    /**
     * Creates a movement state at the given starting position.
     *
     * @param x            starting x coordinate of the drawn frame
     * @param y            starting y coordinate of the drawn frame
     * @param speed        movement speed in pixels per second
     * @param spriteWidth  drawn width of the sprite frame
     * @param spriteHeight drawn height of the sprite frame
     * @param worldWidth   width of the play area
     * @param worldHeight  height of the play area
     */
    public MovementState(double x, double y, double speed,
                         int spriteWidth, int spriteHeight,
                         int worldWidth, int worldHeight) {
        this.x = x;
        this.y = y;
        this.speed = speed;
        this.spriteWidth = Math.max(1, spriteWidth);
        this.spriteHeight = Math.max(1, spriteHeight);
        this.worldWidth = worldWidth;
        this.worldHeight = worldHeight;
        clampToWindow();
    }

    /** Marks a direction key as pressed (held down). */
    public void press(Direction direction) {
        setHeld(direction, true);
    }

    /** Marks a direction key as released. */
    public void release(Direction direction) {
        setHeld(direction, false);
    }

    private void setHeld(Direction direction, boolean held) {
        switch (direction) {
            case UP:
                up = held;
                break;
            case DOWN:
                down = held;
                break;
            case LEFT:
                left = held;
                break;
            case RIGHT:
                right = held;
                break;
        }
    }

    /**
     * Shrinks the collision box by the given insets, measured inward from the
     * edges of the drawn frame. This is how the turtle gets a box around its
     * body instead of the empty transparent padding of the sprite frame.
     *
     * @param newLeft   inset from the frame's left edge
     * @param newTop    inset from the frame's top edge
     * @param newRight  inset from the frame's right edge
     * @param newBottom inset from the frame's bottom edge
     */
    public void setHitboxInsets(int newLeft, int newTop, int newRight, int newBottom) {
        int maxInsetX = Math.max(0, spriteWidth - 1);
        int maxInsetY = Math.max(0, spriteHeight - 1);
        this.insetLeft = clamp(newLeft, 0, maxInsetX);
        this.insetRight = clamp(newRight, 0, maxInsetX);
        this.insetTop = clamp(newTop, 0, maxInsetY);
        this.insetBottom = clamp(newBottom, 0, maxInsetY);
    }

    private static int clamp(int value, int min, int max) {
        return Math.min(Math.max(value, min), max);
    }

    /** Installs the obstacle map to collide against (null clears it). */
    public void setSolidWorld(SolidWorld world) {
        this.solids = world;
        if (world != null) {
            escapeSolids();
        }
    }

    /**
     * Advances the simulation by deltaSeconds. Any combination of held keys
     * is supported; two perpendicular keys produce diagonal movement. Each
     * axis is resolved on its own, so walking into a reef while also pressing
     * up still slides the turtle upward instead of freezing it.
     *
     * @param deltaSeconds seconds elapsed since the previous update call
     */
    public void update(double deltaSeconds) {
        // Screen coordinates: right is +x, down is +y
        double dx = (right ? 1 : 0) - (left ? 1 : 0);
        double dy = (down ? 1 : 0) - (up ? 1 : 0);

        // Normalize diagonals so moving diagonally is not faster than straight
        if (dx != 0 && dy != 0) {
            dx *= DIAGONAL_FACTOR;
            dy *= DIAGONAL_FACTOR;
        }

        // Facing follows the last horizontal direction while actually moving
        if (dx < 0) {
            facing = -1;
        } else if (dx > 0) {
            facing = 1;
        }

        // Slide-friendly collision: try each axis independently, then let the
        // window clamp finish the job so the player lands exactly on an edge.
        double stepX = dx * speed * deltaSeconds;
        double stepY = dy * speed * deltaSeconds;

        if (stepX != 0 && !overlapsSolidsAt(x + stepX, y)) {
            x += stepX;
        }
        if (stepY != 0 && !overlapsSolidsAt(x, y + stepY)) {
            y += stepY;
        }

        clampToWindow();
    }

    // True when the hitbox placed at this frame position covers solid artwork
    private boolean overlapsSolidsAt(double testX, double testY) {
        return solids != null
                && solids.isAreaSolid(testX + insetLeft, testY + insetTop,
                        getHitboxWidth(), getHitboxHeight());
    }

    // True when the hitbox is both inside the window and clear of artwork
    private boolean fits(double testX, double testY) {
        if (testX + insetLeft < 0 || testY + insetTop < 0) {
            return false;
        }
        if (testX + insetLeft + getHitboxWidth() > worldWidth) {
            return false;
        }
        if (testY + insetTop + getHitboxHeight() > worldHeight) {
            return false;
        }
        return !overlapsSolidsAt(testX, testY);
    }

    // The eight directions probed when looking for a way out of solid artwork
    private static final int[][] ESCAPE_DIRECTIONS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {1, 1}, {1, -1}, {-1, 1}, {-1, -1},
    };

    /**
     * Pushes the player back out of solid artwork. Used when the window is
     * resized or the reef is rebuilt and the turtle suddenly finds itself
     * inside a coral.
     */
    public void escapeSolids() {
        clampToWindow();
        if (solids == null || !overlapsSolids()) {
            return;
        }
        // Probe outward in growing rings until a free spot is found, so the
        // player ends up just outside the obstacle rather than teleporting.
        for (int step = 1; step <= MAX_ESCAPE_STEPS; step++) {
            int distance = step * ESCAPE_STEP;
            for (int[] direction : ESCAPE_DIRECTIONS) {
                double candidateX = x + direction[0] * (double) distance;
                double candidateY = y + direction[1] * (double) distance;
                if (fits(candidateX, candidateY)) {
                    x = candidateX;
                    y = candidateY;
                    return;
                }
            }
        }
        // Completely boxed in: keep the window clamp so nothing breaks
    }

    // True when the hitbox currently overlaps solid artwork
    public boolean overlapsSolids() {
        return solids != null
                && solids.isAreaSolid(x + insetLeft, y + insetTop,
                        getHitboxWidth(), getHitboxHeight());
    }

    // Keeps the hitbox (not the transparent padding) within the play area
    private void clampToWindow() {
        double minX = -insetLeft;
        double minY = -insetTop;
        double maxX = worldWidth - (spriteWidth - insetRight);
        double maxY = worldHeight - (spriteHeight - insetBottom);
        if (maxX < minX) {
            x = 0;
        } else {
            x = Math.min(Math.max(x, minX), maxX);
        }
        if (maxY < minY) {
            y = 0;
        } else {
            y = Math.min(Math.max(y, minY), maxY);
        }
    }

    /** Updates the play-area size (e.g. after a window resize) and re-clamps. */
    public void setWorldBounds(int width, int height) {
        this.worldWidth = width;
        this.worldHeight = height;
        clampToWindow();
    }

    /**
     * Teleports the player to a new drawn-frame top-left position and re-clamps
     * it inside the play area. Used to reset the turtle to its spawn point when
     * a run begins or restarts.
     *
     * @param newX new x coordinate of the drawn frame
     * @param newY new y coordinate of the drawn frame
     */
    public void setPosition(double newX, double newY) {
        this.x = newX;
        this.y = newY;
        clampToWindow();
    }

    /** Releases every held direction key. Used on a restart so a key still held
     *  from the previous run does not make the turtle drift the instant play begins. */
    public void clearInput() {
        up = down = left = right = false;
    }

    /** True while at least one direction key is held down. */
    public boolean isMoving() {
        return up || down || left || right;
    }

    // --- Getters used for drawing, animation and collision debugging ---

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getSpeed() {
        return speed;
    }

    /** Sets the movement speed in pixels per second (e.g. after an upgrade). */
    public void setSpeed(double newSpeed) {
        this.speed = Math.max(0, newSpeed);
    }

    /** 1 if the sprite should face right, -1 if it should face left. */
    public int getFacing() {
        return facing;
    }

    /**
     * Forces the facing direction, independent of recent movement. Used so a
     * sprite can be pointed a chosen way when its position is set without a
     * movement step (e.g. a teleport). Any non-negative value faces right.
     *
     * @param newFacing 1 to face right, -1 to face left
     */
    public void setFacing(int newFacing) {
        facing = newFacing < 0 ? -1 : 1;
    }

    public int getSpriteWidth() {
        return spriteWidth;
    }

    public int getSpriteHeight() {
        return spriteHeight;
    }

    /** World x of the hitbox's left edge. */
    public double getHitboxX() {
        return x + hitboxLeft();
    }

    /** World y of the hitbox's top edge. */
    public double getHitboxY() {
        return y + hitboxTop();
    }

    public double getHitboxWidth() {
        return Math.max(1, spriteWidth - insetLeft - insetRight);
    }

    public double getHitboxHeight() {
        return Math.max(1, spriteHeight - insetTop - insetBottom);
    }

    private int hitboxLeft() {
        return insetLeft;
    }

    private int hitboxTop() {
        return insetTop;
    }

    public boolean isUpHeld() {
        return up;
    }

    public boolean isDownHeld() {
        return down;
    }

    public boolean isLeftHeld() {
        return left;
    }

    public boolean isRightHeld() {
        return right;
    }
}


