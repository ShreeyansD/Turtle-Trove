import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Iterator;

/**
 * GamePanel class
 * A class that extends JPanel
 * Constructor sets background color, initializes the sprite array, wires up a
 * KeyListener for the arrow keys, and runs the game loop on a Swing Timer.
 *
 * The game loop measures how much real time passed between ticks and hands
 * that delta to {@link MovementState}, so the turtle travels the same number
 * of pixels per second no matter how fast (or slow) the frames are drawn.
 *
 * The reef is built from coral_1.png to coral_15.png: one row rests on the
 * bottom edge of the window and one hangs upside down from the top edge. Each
 * coral's opaque pixels are stamped into a CollisionMap that the movement code
 * treats as solid, so the turtle is stopped by the artwork itself.
 *
 * The world is authored in fixed design pixels (LEVEL_WIDTH x DESIGN_HEIGHT), so
 * it is built ONCE. A window resize only changes the render scale, the visible
 * span and the background gradient.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */

class GamePanel extends JPanel {
    // Sprites drawn behind the player (the reef)
    private final ArrayList<Sprite> scenery;
    // A list that contains the sprites to be animated
    private final ArrayList<Sprite> sprites;
    // Level-1 enemies that drift up and down in the open water at fixed world x
    private final ArrayList<Jellyfish> jellyfish;
    // Filename for the shared jellyfish sprite sheet (4 frames, 192 x 48)
    private static final String JELLYFISH_SHEET = "jellyfish_walk.png";
    // Filename for the jellyfish attack sheet (4 frames, 192 x 48), shown briefly
    // when a jellyfish deals damage to the turtle
    private static final String JELLYFISH_ATTACK_SHEET = "jellyfish_attack.png";
    // How long (in milliseconds) a jellyfish shows its attack after landing a hit
    private static final long JELLYFISH_ATTACK_DURATION_MS = 500;
    // Constant vertical drift speed of a jellyfish, in pixels per second
    private static final double JELLYFISH_SPEED = 150;

    // Collectible seashells spread across the level. Touching one raises the
    // score. They are never placed inside a reef or rock (see buildSeashells).
    private final ArrayList<Seashell> seashells;
    // How many of the current level's shells have been collected so far. When the
    // turtle dies and the level is rebuilt, this many shells are skipped (staying
    // collected / removed) so a retry does not let the player re-farm them.
    private int shellsCollectedThisLevel = 0;
    // Filename for the shared seashell sprite sheet (40 shells, 10 per row,
    // 4 rows, 160 x 64; each frame is 16 x 16 source pixels).
    private static final String SEASHELL_SHEET = "seashellV0.png";
    // Draw scale of every seashell (integer). The art is 16x16, so 2 -> 32x32
    // on screen, 3 -> 48x48, etc.
    private static final int SHELL_SCALE = 3;
    // Number of points added to the score for each shell collected.
    private static final int SHELL_POINTS = 1;
    // Step size (design px) of the outward search buildSeashells uses to nudge a
    // hand-placed shell that would otherwise sit in a rock/coral/barrier to the
    // nearest open water. Smaller = finer placement, larger = faster search.
    private static final int SHELL_NUDGE_STEP = 16;
    // Level 1 shell placements. Each entry is {worldX, worldY, col, row} where
    // col is 0..9 (shells per row) and row is 0..3 (rows). worldX/worldY are the
    // top-left corner of the drawn 16x16 frame in world pixels. Any shell that
    // would overlap the reef or a rock is skipped, and the same (col,row) frame
    // may be reused at most 3 times. Level 1 lays out ten shells.
    private static final int[][] SHELL_PLACEMENTS_L1 = {
            {990, 740, 1, 0},
            {1420, 220, 4, 0},
            {1760, 320, 6, 0},
            {2120, 430, 8, 0},
            {2591, 269, 2, 1},
            {3305, 517, 9, 1},
            {3660, 300, 5, 1},
            {3880, 220, 3, 2},
            {4080, 440, 7, 1},
            {4843, 672, 0, 0},
    };
    // Level 2 shell placements: fifteen shells spread across the (1.5× longer)
    // level, with different frames and vertical positions than level 1.
    private static final int[][] SHELL_PLACEMENTS_L2 = {
            {600, 300, 2, 0},
            {1166, 645, 5, 1},
            {1700, 220, 7, 0},
            {2128, 356, 1, 2},
            {2480, 642, 8, 1},
            {3143, 430, 4, 0},
            {3900, 220, 3, 2},
            {4400, 460, 6, 0},
            {4900, 300, 9, 1},
            {5400, 600, 0, 2},
            {5900, 250, 5, 0},
            {6500, 520, 2, 1},
            {7000, 330, 7, 2},
            {7500, 600, 4, 1},
            {8000, 260, 9, 0},
    };
    // Level 3 shell placements: twenty-five shells spread across the (2.5x longer)
    // level, with different frames and vertical positions than levels 1 and 2.
    // Each entry is {worldX, worldY, col, row}; worldX/worldY are the top-left
    // corner of the drawn 16x16 frame in world pixels and are the values you edit
    // by hand to reposition a shell. The y value zig-zags (vertical "detours") so
    // collecting shells pulls the turtle off a straight line. If an edited
    // coordinate would land inside a rock, coral or the barrier, buildSeashells
    // nudges that shell to the nearest open water, so the count stays exact and no
    // shell ever appears inside solid artwork.
    private static final int[][] SHELL_PLACEMENTS_L3 = {
            {900, 540, 3, 1},
            {1400, 420, 4, 0},
            {1900, 240, 0, 0},
            {2400, 300, 7, 1},
            {2900, 620, 6, 2},
            {3400, 240, 1, 2},
            {3526, 700, 7, 2},
            {3900, 320, 8, 0},
            {4332, 683, 9, 0},
            {4900, 470, 2, 1},
            {5404, 237, 2, 2},
            {5800, 220, 5, 2},
            {6188, 680, 4, 1},
            {6700, 600, 1, 0},
            {7600, 350, 9, 1},
            {8050, 420, 1, 1},
            {8500, 250, 4, 2},
            {8950, 300, 8, 1},
            {9400, 560, 7, 0},
            {9950, 460, 5, 1},
            {10300, 300, 3, 1},
            {11200, 640, 8, 2},
            {12100, 220, 0, 0},
            {12900, 450, 6, 1},
            {13700, 300, 5, 0},
    };

    // The shells the turtle is currently carrying, increased each time a
    // seashell is collected. Shown as the shell counter on the HUD.
    private int shells = 0;
    // Current level index (1-based); advanced when the end portal is reached.
    private int currentLevel = 1;
    // Number of shells actually placed in the current level (the "/N" total shown
    // on the level-complete screen). Recomputed each time the level is built.
    private int shellsTotal = 0;
    // Cumulative shells collected across every completed level of the current
    // run. Updated by continueToNextLevel() before each rebuild and reset to 0
    // when a new run starts. Shown on the win screen.
    private int totalShellsCollected = 0;
    // Why the shop was opened: from the lose screen (restart the same level when
    // continuing) or from the level-complete screen (advance to the next level).
    private boolean shopEnteredFromLose = false;
    // The shop the player visits between levels. Owns the shell currency and the
    // purchase rules; it persists across levels (and is only reset on a new run).
    private Shop shop = new Shop();
    // The turtle's current maximum health. Starts at MAX_HEALTH and grows when
    // the +1 max health upgrade is bought.
    private int maxHealth = MAX_HEALTH;
    // The post-hit invincibility window in seconds. Starts at
    // INVINCIBLE_DURATION_SEC and grows when the longer-invincibility upgrade
    // is bought.
    private double invincibleDurationSec = INVINCIBLE_DURATION_SEC;
    // Short feedback line on the shop screen ("Purchased!" / "Not enough
    // shells!" / "Already owned"), shown for a moment after each buy attempt.
    private String shopMessage = null;
    // Remaining time (seconds) the shop feedback line stays visible.
    // The current list of overlay action buttons. Each entry is an inner class
    // holding the button's design-pixel rect, label, and a lambda that runs
    // when clicked. Overwritten every frame by the active overlay's draw method
    // (shop / level-complete / lose); the mouse listener resolves clicks
    // against the most recent set.
    private final ArrayList<OverlayButton> overlayButtons = new ArrayList<>();
    // The currently hovered overlay button index (into overlayButtons), or -1
    // when no button is under the cursor. Updated by mouseMoved; consumed by
    // drawOverlayButton to apply a glow effect.
    private int hoveredButtonIndex = -1;
    // The index of the overlay button being pressed (mouse down), or -1.
    // Updated by mousePressed/mouseReleased; consumed by drawOverlayButton to
    // apply a "sunk" effect while held.
    private int pressedButtonIndex = -1;
    // The currently hovered shop upgrade card index (0-2), or -1. Updated by
    // mouseMoved; consumed by drawShopCard to apply a glow effect.
    private int hoveredShopCardIndex = -1;
    // The index of the shop upgrade card being pressed (0-2), or -1.
    private int pressedShopCardIndex = -1;
    // A small record for one clickable overlay button.
    private static class OverlayButton {
        final java.awt.Rectangle rect;
        final String label;
        final Runnable action;
        OverlayButton(java.awt.Rectangle rect, String label, Runnable action) {
            this.rect = rect;
            this.label = label;
            this.action = action;
        }
    }
    private double shopMessageTimer = 0.0;
    // Cumulative shells placed across every completed level of the current run
    // (the denominator on the win screen's total-shells line).
    private int totalShellsPlaced = 0;

    // Level-1 enemies that patrol left/right across the open middle band. They
    // stay parked on the right until the first arrow key press starts them.
    private final ArrayList<Swordfish> swordfish;
    // Filename for the swordfish walk sheet (4 frames, 192 x 48)
    private static final String SWORDFISH_SHEET = "swordfish_walk.png";
    // Filename for the swordfish attack sheet (6 frames, 288 x 48), shown briefly
    // when a swordfish deals damage to the turtle
    private static final String SWORDFISH_ATTACK_SHEET = "swordfish_attack.png";
    // How long (in milliseconds) a swordfish shows its attack after landing a hit
    private static final long SWORDFISH_ATTACK_DURATION_MS = 500;
    // Constant horizontal patrol speed of a swordfish, in pixels per second
    private static final double SWORDFISH_SPEED = 200;
    // Set once the player has pressed any arrow key; gates the swordfish start so
    // a swordfish built after that key press still begins immediately.
    private boolean playerHasPressedKey = false;

    // Level-2/3 enemies that lurk near the reef and chase the turtle when it gets
    // close. Unlike the clock-driven enemies they are stepped each tick (see
    // updateEels) because their motion depends on the player's live position.
    private final ArrayList<Eel> eels;
    // Filename for the eel walk sheet (6 frames, 288 x 48), shown while chasing
    private static final String EEL_WALK_SHEET = "eel_walk.png";
    // Filename for the eel idle sheet (4 frames, 192 x 48), shown while lurking
    private static final String EEL_IDLE_SHEET = "eel_idle.png";
    // Filename for the eel attack sheet, shown briefly after it lands a hit
    private static final String EEL_ATTACK_SHEET = "eel_attack.png";
    // How long (in milliseconds) an eel shows its attack after landing a hit
    private static final long EEL_ATTACK_DURATION_MS = 500;
    // Eel chase speed, in pixels per second. Deliberately below PLAYER_SPEED (220)
    // so a moving turtle can always outswim a chasing eel.
    private static final double EEL_SPEED = 150;
    // Centre-to-centre distance (px) at which an eel wakes and starts chasing. Once
    // awake it never reverts to idle: it follows the turtle for the rest of the
    // level (bounded on the east by the barrier line, see buildEels).
    private static final double EEL_AGGRO_RADIUS = 320;

    // Tick rate of the game loop, in milliseconds (~60 frames per second)
    private static final int TICK_MS = 16;
    // Movement speed of the player, in pixels per second
    private static final double PLAYER_SPEED = 220;
    // Size of the drawn player sprite (48 px frame * 3 scale)
    private static final int SPRITE_DRAW_SIZE = 144;
    // The level is this wide in design pixels, the same on every screen, so the
    // barrier, key, shells and enemies land at the same world positions no matter
    // the window size. Only the visible span (viewWidth) changes with the window.
    private static final int LEVEL_WIDTH = 5700;
    // Reference (design) play-area height, in pixels. The world is authored in
    // DESIGN_HEIGHT pixels and rendered through one uniform factor
    // (scale = window height / DESIGN_HEIGHT). The scene always fills the window;
    // this constant only sets the sprite size relative to the swim-through
    // channel - a smaller value makes everything draw larger. Picked to match the
    // measured maximized client height on the Remote-App display, so
    // that platform renders ~1:1; a taller window scales up proportionally and still
    // fills, just slightly larger.
    private static final int DESIGN_HEIGHT = 1050;
    // Fallback horizontal design span before the first sized rebuild.
    private static final int DESIGN_WIDTH = 800;
    // Where the turtle spawns near the left edge, clear of both reef rows
    private static final int START_X = 120;
    private static final int START_Y = 280;
    // Fixed layout seed, so the reef looks the same on every run
    private static final long REEF_SEED = 20251206L;
    // Background gradient endpoints, decoded once here instead of every frame
    private static final Color GRADIENT_TOP = Color.decode("#3facd0");    // light blue
    private static final Color GRADIENT_BOTTOM = Color.decode("#000080"); // dark navy

    // --- Custom Arimo fonts loaded once for consistent text across platforms ---
    // PLAIN styles use Arimo-Regular.ttf; BOLD styles use Arimo-Bold.ttf.
    private static final String ARIMO_REGULAR_FAMILY = loadArimoFont("Arimo-Regular.ttf");
    private static final String ARIMO_BOLD_FAMILY = loadArimoFont("Arimo-Bold.ttf");
    private static String loadArimoFont(String filename) {
        try {
            java.awt.Font f = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT,
                    new java.io.File(filename));
            java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .registerFont(f);
            return f.getFamily();
        } catch (Exception e) {
            System.err.println("Could not load " + filename + ", falling back to SansSerif");
            return "SansSerif";
        }
    }
    // --- Cached drawing resources (created once, reused every frame) ---
    private static final Font TITLE_FONT = new Font(ARIMO_BOLD_FAMILY, Font.BOLD, 56);
    private static final Font BODY_FONT = new Font(ARIMO_REGULAR_FAMILY, Font.PLAIN, 20);
    private static final Font PROMPT_FONT = new Font(ARIMO_BOLD_FAMILY, Font.BOLD, 24);
    private static final Font LOSE_FONT = new Font(ARIMO_BOLD_FAMILY, Font.BOLD, 48);
    // Smaller headline font for the lose screen, whose copy ("You lose! Want to try
    // again?") is too wide for LOSE_FONT inside the 600px card.
    private static final Font LOSE_HEADLINE_FONT = new Font(ARIMO_BOLD_FAMILY, Font.BOLD, 30);
    private static final Font LOSE_SCORE_FONT = new Font(ARIMO_REGULAR_FAMILY, Font.PLAIN, 22);
    private static final Font SCORE_FONT = new Font(ARIMO_BOLD_FAMILY, Font.BOLD, 20);
    private static final Font LEVEL_FONT = new Font(ARIMO_BOLD_FAMILY, Font.BOLD, 22);
    private static final Color DIM_COLOR = new Color(0, 0, 20, 170);
    private static final Color PROMPT_COLOR = new Color(255, 221, 0);
    private static final Color LOSE_COLOR = new Color(220, 53, 69);
    // Translucent backing panel for the top-left HUD (hearts, level counter and
    // shell counter) so the text and icons read against the bright upper water.
    private static final Color HUD_BACK_COLOR = new Color(0, 0, 0, 90);
    private static final Color HEART_FULL_COLOR = new Color(220, 53, 69);
    private static final Color HEART_EMPTY_COLOR = new Color(255, 255, 255, 70);
    private static final int HEART_SIZE = 22;
    private static final BasicStroke HEART_STROKE = new BasicStroke(1.5f);
    // Small shell icon for the HUD, loaded once from the seashell sprite sheet.
    // A 16x16 frame drawn at 24x24 so it matches the heart size on the HUD.
    private static final int HUD_ICON_SIZE = 24;
    private static final java.awt.image.BufferedImage shellIcon = loadShellIcon();

    /**
     * Loads a small shell icon from the seashell sprite sheet for use in the HUD.
     * Change HUD_SHELL_COL (0-9) and HUD_SHELL_ROW (0-3) to pick a different shell.
     * Returns a transparent image if loading fails.
     */
    private static java.awt.image.BufferedImage loadShellIcon() {
        // --- Pick your shell here: col 0..9, row 0..3 ---
        final int col = 3;
        final int row = 2;
        final int srcX = col * 16;
        final int srcY = row * 16;
        try {
            java.awt.image.BufferedImage sheet = javax.imageio.ImageIO.read(
                    new java.io.File(SEASHELL_SHEET));
            if (sheet == null) {
                return new java.awt.image.BufferedImage(HUD_ICON_SIZE, HUD_ICON_SIZE,
                        java.awt.image.BufferedImage.TYPE_INT_ARGB);
            }
            // Extract one 16x16 frame from the sheet.
            java.awt.image.BufferedImage frame = sheet.getSubimage(srcX, srcY, 16, 16);
            // Scale up to HUD_ICON_SIZE with nearest-neighbour for crisp pixels.
            java.awt.image.BufferedImage icon = new java.awt.image.BufferedImage(
                    HUD_ICON_SIZE, HUD_ICON_SIZE, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D ig = icon.createGraphics();
            ig.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                    java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            ig.drawImage(frame, 0, 0, HUD_ICON_SIZE, HUD_ICON_SIZE, null);
            ig.dispose();
            return icon;
        } catch (Exception e) {
            return new java.awt.image.BufferedImage(HUD_ICON_SIZE, HUD_ICON_SIZE,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB);
        }
    }
    // The heart silhouette is built once at the origin and translated per use.
    private static final Shape HEART_SHAPE = createHeart(HEART_SIZE);

    // Swing-free movement rules for the player
    private final MovementState playerMovement;
    // The player sprite, needed to swap between idle and walk animations
    private AnimatedSprite player;

    // --- Contact damage (jellyfish) state ---
    // Starting health; drops by one each time the turtle touches a jellyfish
    private int health = MAX_HEALTH;
    // Remaining hurt-animation time in seconds; >0 means play "hurt"
    private double hurtTimer = 0.0;
    // Remaining invincibility time in seconds; >0 ignores further contacts
    private double invincibleTimer = 0.0;
    // Hurt animation duration and the post-hit invincibility window, in seconds
    private static final double HURT_DURATION_SEC = 0.5;
    private static final double INVINCIBLE_DURATION_SEC = 1.0;
    // Player start health
    private static final int MAX_HEALTH = 3;

    // --- Game-state machine -------------------------------------------------
    // The screens the panel can show. The game boots into TITLE and stays frozen
    // there until the player starts a run; LOST freezes the world again when
    // health is exhausted and offers a restart that skips straight back to
    // PLAYING. LEVEL_COMPLETE freezes the world when the turtle reaches the end
    // portal and offers to continue to the next level. WON is the final screen
    // after the last level is completed.
    enum GameState { TITLE, PLAYING, LOST, LEVEL_COMPLETE, SHOP, WON }
    // The screen currently shown, driven by the KeyListener and tick().
    private GameState gameState = GameState.TITLE;

    // --- Editable title / lose-screen copy ---------------------------------
    // Replace any of these strings with your own text; the rendering code reads
    // them verbatim. TITLE_PLACEHOLDER_LINES is just filler for you to edit.
    private static final String TITLE_NAME = "TURTLE TROVE";
    private static final String[] TITLE_PLACEHOLDER_LINES = {
            "An underwater adventure.",
            "Swim through the reef, collect the golden key, and reach the exit.",
            "Collect seashells for power-ups bought in the shop between levels!",
            "Beware, enemies lurk within these depths.",
            "",
            "Use the arrow keys to move.",
            "Press N to skip to the next level!",
    };
    private static final String LOSE_HEADLINE = "You lose! Want to try again?";
    // --- Level-complete screen copy -----------------------------------------
    // The headline and prompt shown when the turtle reaches the end portal. The
    // shell count line and the "level N" number are generated from game state.
    // The shop appears only BETWEEN levels; on the final level the level-complete
    // screen goes straight to the win screen, so its prompt must say "finish",
    // not "continue to the shop".
    private static final String LEVEL_COMPLETE_PROMPT = "Press ENTER to continue";
    // Prompt shown on the level-complete screen of the FINAL level, where
    // pressing ENTER ends the run on the win screen rather than loading a new
    // level.
    private static final String LEVEL_COMPLETE_FINAL_PROMPT = "Press ENTER to finish";
    // Accent color for the level-complete headline (a bright reef teal).
    private static final Color LEVEL_COMPLETE_COLOR = Color.decode("#5ff0ff");

    // --- Shop screen copy ----------------------------------------------------
    // The between-levels shop: the player spends carried-over shells on upgrades.
    private static final String SHOP_HEADLINE = "Reef Shop";
    private static final String SHOP_PROMPT = "Click a card to buy, ENTER to continue";
    private static final String SHOP_FINAL_PROMPT = "Press ENTER to finish";
    // The shell-balance caption shown at the top of the shop card.
    private static final String SHOP_BALANCE_CAPTION = "Your shells";
    // The "click to buy" hint line on each shop card.
    private static final String SHOP_CARD_CLICK_HINT = "Click to buy";
    // Layout of the shop card: one big ocean-themed card centered on screen,
    // with three upgrade cards side by side inside it. All in design pixels.
    private static final int SHOP_PANEL_W = 820;
    private static final int SHOP_PANEL_H = 680;
    private static final int SHOP_CARD_W = 240;
    private static final int SHOP_CARD_H = 300;
    private static final int SHOP_CARD_GAP = 20;
    // Ocean palette for the shop card.
    private static final Color SHOP_PANEL_BG_TOP = Color.decode("#4999D8");
    private static final Color SHOP_PANEL_BG_BOTTOM = new Color(0x04, 0x28, 0x3e);
    private static final Color SHOP_PANEL_BORDER = new Color(0x5f, 0xf0, 0xff, 180);
    private static final Color SHOP_CARD_BG_TOP = new Color(0x14, 0x7a, 0x9e);
    private static final Color SHOP_CARD_BG_BOTTOM = new Color(0x0b, 0x4a, 0x68);
    private static final Color SHOP_CARD_BORDER = new Color(0x9f, 0xf7, 0xff, 200);
    private static final Color SHOP_CARD_BORDER_AFFORD = new Color(0xff, 0xd9, 0x5f, 230);
    private static final Color SHOP_CARD_TEXT = new Color(0xe8, 0xfb, 0xff);
    private static final Color SHOP_CARD_DIM = new Color(0x9a, 0xc2, 0xd4);
    // --- Overlay button styling (shared by shop / level-complete / lose screens)
    // A rounded, ocean-colored action button drawn on top of an overlay card.
    // Each overlay screen records its own buttons' hit-rects (design pixels) into
    // {@code overlayButtons} every frame; the mouse listener resolves clicks
    // against the most recently recorded set.
    private static final int OVERLAY_BUTTON_W = 220;
    private static final int OVERLAY_BUTTON_H = 56;
    private static final int OVERLAY_BUTTON_GAP = 30;
    private static final Color OVERLAY_BUTTON_BG_TOP = new Color(0x1a, 0x8f, 0xb5);
    private static final Color OVERLAY_BUTTON_BG_BOTTOM = new Color(0x0e, 0x5a, 0x7a);
    private static final Color OVERLAY_BUTTON_BORDER = new Color(0x9f, 0xf7, 0xff, 200);
    private static final Color OVERLAY_BUTTON_TEXT = new Color(0xe8, 0xfb, 0xff);
    // Button labels used on the overlay screens.
    private static final String BTN_SHOP = "Shop";
    private static final String BTN_NEXT_LEVEL = "Next Level";
    private static final String BTN_CONTINUE = "Continue";
    private static final String BTN_FINISH = "Finish";
    private static final String BTN_TRY_AGAIN = "Try Again";
    private static final String BTN_START = "Start";
    private static final String BTN_PLAY_AGAIN = "Play Again";
    // Upgrade labels shown on the shop screen (index matches Upgrade ordinal).
    private static final String[] SHOP_UPGRADE_LABELS = {
            "Faster swim speed",
            "+1 max health",
            "Longer invincibility after a hit",
    };
    // How long (seconds) the shop feedback line stays visible.
    private static final double SHOP_MESSAGE_SECONDS = 2.0;
    // Bonus added to the player's swim speed by the SWIM_SPEED upgrade, in
    // pixels per second.
    private static final double SPEED_UPGRADE_BONUS = 40;
    // Bonus added to the post-hit invincibility window by the INVINCIBILITY
    // upgrade, in seconds.
    private static final double INVINCIBILITY_UPGRADE_BONUS = 0.75;

    // --- Win screen copy -----------------------------------------------------
    // Shown after the turtle reaches the portal on the last level. Reports the
    // final score and the total shells collected across the whole run.
    private static final String WIN_HEADLINE = "You win!";
    private static final String WIN_SUBLINE = "You made it through Turtle Trove!";
    // Accent color for the win headline (warm gold).
    private static final Color WIN_COLOR = Color.decode("#ffd24a");

    // The coral reef and its pixel-accurate collision map. Rebuilt (new Reef)
    // whenever a level uses a different layout seed, so rocks and corals change.
    private Reef reef;
    // Seed the currently built reef was created with, to detect a level change.
    private long appliedReefSeed = REEF_SEED;
    // The active level's tunables (width, seed, shells, enemies, key). Set at the
    // top of buildWorld from LEVELS[currentLevel - 1].
    private LevelConfig cfg;

    // --- End-of-level goal: a tall barrier plus a collectible golden key ---
    // Minimum width (screen px) of the barrier wall. The real width is taken to
    // match the existing rocks near the end so the wall reads as one more,
    // simply full-height, pillar.
    private static final int BARRIER_WIDTH = 60;
    // How far the world extends past LEVEL_WIDTH so that, once the barrier opens,
    // there is a short stretch of open water ending in a glowing portal. The reef
    // and rocks still occupy only the first LEVEL_WIDTH pixels; this extension is
    // empty water the turtle can swim into, so the portal only becomes visible
    // after the turtle passes the barrier. (Future: touching it teleports the
    // turtle to level 2.)
    private static final int PORTAL_EXTENSION = 800;
    // Thickness (design px) of the soft outer glow band drawn in front of the
    // portal's bright edge.
    private static final int PORTAL_GLOW_BAND = 160;
    // Width (design px) of the solid bright core line at the very end of the
    // level.
    private static final int PORTAL_CORE_WIDTH = 8;
    // --- Golden key TUNING knobs (edit these freely) ---
    // Draw scale of the golden key sprite (a double). The art is 48x48, so
    //   1.0 -> exact 48x48, 2.0 -> 96x96, 0.5 -> 24x24, 0.75 -> 36x36, etc.
    // Values below 1 shrink the key. Minimum allowed is 0.05.
    private static final double KEY_SCALE = 2.0;
    // When true, the key is placed at the fixed world coordinates below instead
    // of being auto-dropped between two rocks. Set false to use auto-placement.
    private static final boolean KEY_USE_MANUAL_POSITION = true;
    // World x / y (top-left corner of the drawn sprite) used when the flag above
    // is true. Coordinates are in world pixels across the whole level width.
    private static final int KEY_MANUAL_X = 4250;
    private static final int KEY_MANUAL_Y = 700;
    // Filename for the collectible golden key sprite (single 48x48 frame).
    private static final String GOLDEN_KEY_SHEET = "golden_key.png";
    // Current goal sprites; the key is null once collected.
    private Barrier barrier;
    private GoldenKey goldenKey;
    // World x / width of the barrier's solid band, remembered so collecting the
    // key can clear exactly those columns out of the CollisionMap.
    private int barrierX;
    private int barrierW;
    // Set true when the turtle touches the key; keeps the barrier removed even
    // across later rebuilds.
    private boolean keyCollected = false;

    // Total horizontal extent the turtle can swim across: the reef/barrier area
    // (LEVEL_WIDTH) plus the glowing end portal extension beyond it. Recomputed
    // per level (a level's width can differ from LEVEL_WIDTH).
    private int traversableWidth = LEVEL_WIDTH + PORTAL_EXTENSION;
    // Set true once the turtle touches the end portal. Not yet acted upon; this is
    // the hook for the future "teleport to level 2" transition.
    private boolean portalTouched = false;
    // Running time (seconds) that drives the portal's pulsing glow.
    private double portalPulse = 0.0;
    // Cached colors for the portal glow so they are not rebuilt every frame.
    private static final Color PORTAL_TINT = Color.decode("#5ff0ff"); // cyan
    private static final Color PORTAL_CORE_COLOR = Color.decode("#ffffff");

    // Width of the whole level in design pixels: the range the turtle can swim
    // across and the reef is laid out over. Set per level from LevelConfig.width
    // (level 1 uses LEVEL_WIDTH; later levels may be longer).
    private int levelWidth = LEVEL_WIDTH;
    // Uniform render factor mapping design pixels to screen pixels. Computed on
    // every resize as (window height / DESIGN_HEIGHT); it scales BOTH axes so
    // aspect ratio and pixel-art proportions are preserved. 1.0 before the first
    // sized rebuild.
    private double scale = 1.0;
    // Visible horizontal span in design pixels (window width / scale). The scene
    // fills the window exactly because DESIGN_HEIGHT * scale == window height and
    // viewWidth * scale == window width by construction (no letterbox bars).
    private int viewWidth = DESIGN_WIDTH;
    // Horizontal camera offset, in world pixels: the world is drawn shifted
    // left by this much so the (near-center) turtle scrolls the reef past.
    private double cameraX;

    // Window size last seen, to detect a resize
    private int reefWidth = -1;
    private int reefHeight = -1;
    // True once the (size-independent) world has been built
    private boolean worldBuilt = false;

    // Background gradient, rebuilt only on resize so it is not recreated per
    // frame. The endpoints themselves are the cached GRADIENT_* constants.
    private GradientPaint backgroundPaint;

    // Timestamp of the previous tick, used to compute delta seconds
    private long lastTickNanos;

    /**
     * Per-level tunables. Every constant that shapes a level (its width, reef
     * seed, shell layout, enemy positions/speeds and golden-key location) lives
     * here so {@code LEVELS} can describe many levels and {@link #buildWorld()}
     * reads whichever one the player is on.
     */
    private static final class LevelConfig {
        // Total reef/barrier width in design pixels (the portal water is added on
        // top of this).
        final int width;
        // Reef + rock layout seed; a different value yields different corals/rocks.
        final long seed;
        // Shell placements, {worldX, worldY, col, row}.
        final int[][] shells;
        // Jellyfish horizontal positions as fractions of the level width.
        final double[] jellyXs;
        // Jellyfish drift speed, px/second.
        final double jellySpeed;
        // Number of patrolling swordfish.
        final int swordfishCount;
        // Each swordfish's vertical position as a fraction of the play height.
        final double[] swordfishYFracs;
        // Swordfish patrol speed, px/second.
        final double swordfishSpeed;
        // Eel chase speed, px/second (below the turtle's so it is outrunnable).
        final double eelSpeed;
        // Multiplier (0..1) applied to the eel's vertical (up/down) motion so it
        // closes on the turtle slower vertically than horizontally, per level.
        final double eelVerticalFactor;
        // Explicit spawn positions of the lurking eels as {worldX, worldY} in real
        // design pixels (top-left of the drawn frame). worldY is used as the reef
        // anchor; buildEels still nudges it clear of solid artwork as a safety net.
        final double[][] eels;
        // Golden key top-left corner (manual placement) in world pixels.
        final int keyX;
        final int keyY;

        LevelConfig(int width, long seed, int[][] shells, double[] jellyXs,
                    double jellySpeed, int swordfishCount, double[] swordfishYFracs,
                    double swordfishSpeed, double eelSpeed, double eelVerticalFactor,
                    double[][] eels, int keyX, int keyY) {
            this.width = width;
            this.seed = seed;
            this.shells = shells;
            this.jellyXs = jellyXs;
            this.jellySpeed = jellySpeed;
            this.swordfishCount = swordfishCount;
            this.swordfishYFracs = swordfishYFracs;
            this.swordfishSpeed = swordfishSpeed;
            this.eelSpeed = eelSpeed;
            this.eelVerticalFactor = eelVerticalFactor;
            this.eels = eels;
            this.keyX = keyX;
            this.keyY = keyY;
        }
    }

    // The level table. Index 0 is level 1. Levels are advanced through via the end
    // portal; currentLevel is 1-based, so buildWorld() reads LEVELS[currentLevel-1].
    //
    // Level 1 keeps the original layout. Level 2 is five times as long, uses a
    // different reef seed (so its rocks and corals are rearranged), spreads fifteen
    // differently-placed shells, positions more jellyfish and two swordfish in new
    // spots, and runs every enemy slightly faster than level 1.
    private static final LevelConfig[] LEVELS = {
            // Level 1 — no eels.
            new LevelConfig(
                    LEVEL_WIDTH,
                    REEF_SEED,
                    SHELL_PLACEMENTS_L1,
                    new double[]{0.28, 0.52, 0.79},
                    JELLYFISH_SPEED,
                    1,
                    new double[]{0.5},
                    SWORDFISH_SPEED,
                    EEL_SPEED,
                    1.0,
                    new double[][]{},
                    KEY_MANUAL_X, KEY_MANUAL_Y),
            // Level 2: 1.5x longer, new seed, 15 shells, more enemies, all a
            // touch faster (jellyfish 150 -> 175, swordfish 200 -> 240). Two eels
            // lurk near the reef at explicit pixel spots (x=2822 top, x=6156 floor).
            new LevelConfig(
                    LEVEL_WIDTH * 3 / 2,
                    REEF_SEED * 31L + 17L,
                    SHELL_PLACEMENTS_L2,
                    new double[]{0.12, 0.30, 0.45, 0.62, 0.85},
                    175,
                    2,
                    new double[]{0.35, 0.66},
                    240,
                    145,
                    0.6,
                    new double[][]{{2960, 733}, {6341, 220}},
                    6464, 255),
            // Level 3: 2.5x longer, a third reef seed (different rocks/corals),
            // 15 repositioned shells, more jellyfish and 3 swordfish in new lanes,
            // all enemies a touch faster again (jellyfish 200, swordfish 275).
            // Three eels at explicit pixel spots (top, floor, top across the level);
            // their chase speed (175) is faster than level 2's eels (145) but below
            // the turtle's 220 so they remain outrunnable.
            new LevelConfig(
                    LEVEL_WIDTH * 5 / 2,
                    REEF_SEED * 131L + 71L,
                    SHELL_PLACEMENTS_L3,
                    new double[]{0.08, 0.22, 0.37, 0.50, 0.66, 0.82, 0.94},
                    200,
                    3,
                    new double[]{0.28, 0.5, 0.72},
                    275,
                    175,
                    0.5,
                    new double[][]{{2688, 616}, {6189, 231}, {10830, 0}},
                    7170, 240),
    };

    public GamePanel(Color color) {
        sprites = new ArrayList<>();
        scenery = new ArrayList<>();
        jellyfish = new ArrayList<>();
        swordfish = new ArrayList<>();
        eels = new ArrayList<>();
        seashells = new ArrayList<>();
        setFocusable(true);
        // Non-opaque so super.paintComponent does not do a separate full-panel
        // background clear; the gradient fill in paintComponent is then the only
        // background fill each frame. The gradient covers the whole panel, so the
        // drawn result is identical to before.
        setOpaque(false);
        setBackground(color);

        reef = new Reef(REEF_SEED);

        playerMovement = new MovementState(START_X, START_Y, PLAYER_SPEED,
                SPRITE_DRAW_SIZE, SPRITE_DRAW_SIZE, LEVEL_WIDTH,
                DESIGN_HEIGHT);

        // Arrow keys press/release the matching movement direction. Using
        // press-and-hold state (instead of one step per key event) is what
        // makes motion smooth while a key is held and diagonal when two are.
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int code = e.getKeyCode();
                // On overlay screens, ENTER/SPACE triggers the primary action:
                // title -> start run, level-complete -> next level, shop -> continue,
                // lose -> retry. The secondary button is reached by click or by
                // pressing the matching key (S for shop, N for next, R for retry).
                if (gameState != GameState.PLAYING) {
                    if (isStartKey(code)) {
                        switch (gameState) {
                            case TITLE -> startOrRestart();
                            case LEVEL_COMPLETE -> continueToNextLevel();
                            case SHOP -> {
                                if (shopEnteredFromLose) {
                                    restartAfterDeath();
                                } else {
                                    continueToNextLevel();
                                }
                            }
                            case LOST -> restartAfterDeath();
                            case WON -> returnToTitle();
                            default -> {}
                        }
                        e.consume();
                        return;
                    }
                    // Secondary / specific actions per overlay screen.
                    if (gameState == GameState.LEVEL_COMPLETE) {
                        if (code == KeyEvent.VK_S) {
                            enterShop(false);
                            e.consume();
                        }
                    } else if (gameState == GameState.LOST) {
                        if (code == KeyEvent.VK_S) {
                            enterShop(true);
                            e.consume();
                        }
                    } else if (gameState == GameState.SHOP) {
                        // 1/2/3 buy the matching upgrade; all shop rules live in Shop.
                        Shop.Upgrade up = null;
                        if (code == KeyEvent.VK_1) {
                            up = Shop.Upgrade.SWIM_SPEED;
                        } else if (code == KeyEvent.VK_2) {
                            up = Shop.Upgrade.MAX_HEALTH;
                        } else if (code == KeyEvent.VK_3) {
                            up = Shop.Upgrade.INVINCIBILITY;
                        }
                        if (up != null) {
                            handleShopBuy(up);
                            e.consume();
                        }
                    }
                    return;
                }
                // During play, pressing N teleports the turtle right up to the
                // end portal and jumps to the end-of-level screen for the
                // current level (so the player can then continue to the next
                // level, or finish if this was the last one).
                if (code == KeyEvent.VK_N) {
                    teleportToPortal();
                    portalTouched = true;
                    gameState = GameState.LEVEL_COMPLETE;
                    e.consume();
                    return;
                }
                MovementState.Direction direction = toDirection(code);
                if (direction != null) {
                    playerMovement.press(direction);
                    // The first arrow-key press arms every waiting swordfish so
                    // they begin their patrol. start() is idempotent, so the
                    // (cheap) check runs harmlessly on every later press too.
                    if (!playerHasPressedKey) {
                        playerHasPressedKey = true;
                        for (Swordfish s : swordfish) {
                            s.start();
                        }
                    }
                    e.consume();
                }
            }

            @Override
            public void keyReleased(KeyEvent e) {
                MovementState.Direction direction = toDirection(e.getKeyCode());
                if (direction != null) {
                    playerMovement.release(direction);
                    e.consume();
                }
            }
        });

        // Clicking on overlay screens: on the shop, clicking an upgrade card
        // buys it; on any overlay (shop, level-complete, lose), clicking an
        // action button fires its associated action. Hit-rects are recorded in
        // design pixels each frame; the click is mapped back through the scale.
        // Hover and press effects are tracked in parallel via the motion
        // listener below, so the draw methods can apply glow/sink styling.
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (gameState == GameState.PLAYING) return;
                // Check shop upgrade cards first (top-most layer on the shop).
                if (gameState == GameState.SHOP) {
                    int idx = shopCardIndexAt(e.getX(), e.getY());
                    if (idx >= 0) {
                        pressedShopCardIndex = idx;
                        e.consume();
                        return;
                    }
                }
                // Then overlay action buttons.
                int bIdx = overlayButtonIndexAt(e.getX(), e.getY());
                if (bIdx >= 0) {
                    pressedButtonIndex = bIdx;
                    e.consume();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (gameState == GameState.PLAYING) return;
                int sIdx = pressedShopCardIndex;
                int bIdx = pressedButtonIndex;
                pressedShopCardIndex = -1;
                pressedButtonIndex = -1;
                if (sIdx >= 0) {
                    Shop.Upgrade up = Shop.Upgrade.values()[sIdx];
                    if (shopCardIndexAt(e.getX(), e.getY()) == sIdx) {
                        handleShopBuy(up);
                    }
                    e.consume();
                    return;
                }
                if (bIdx >= 0) {
                    if (overlayButtonIndexAt(e.getX(), e.getY()) == bIdx
                            && bIdx < overlayButtons.size()) {
                        overlayButtons.get(bIdx).action.run();
                    }
                    e.consume();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                // No-op: mouseReleased handles all click actions so the press
                // sink effect can play before the action fires.
            }
        });

        // Tracks the mouse position over overlay screens so drawOverlayButton
        // and drawShopCard can apply a hover glow. Also sets the cursor to a
        // hand when over a clickable element.
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                if (gameState == GameState.PLAYING) {
                    setCursor(Cursor.getDefaultCursor());
                    return;
                }
                int sIdx = (gameState == GameState.SHOP)
                        ? shopCardIndexAt(e.getX(), e.getY()) : -1;
                int bIdx = overlayButtonIndexAt(e.getX(), e.getY());
                hoveredShopCardIndex = sIdx;
                hoveredButtonIndex = bIdx;
                boolean overClickable = sIdx >= 0 || bIdx >= 0;
                setCursor(overClickable
                        ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                        : Cursor.getDefaultCursor());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                // No special handling needed while dragging.
            }
        });

        lastTickNanos = System.nanoTime();

        // Game loop: update the simulation, then repaint on a set interval
        new Timer(TICK_MS, e -> tick()).start();
    }

    // Converts an arrow key code into a Swing-free movement direction
    private static MovementState.Direction toDirection(int keyCode) {
        return switch (keyCode) {
            case KeyEvent.VK_UP -> MovementState.Direction.UP;
            case KeyEvent.VK_DOWN -> MovementState.Direction.DOWN;
            case KeyEvent.VK_LEFT -> MovementState.Direction.LEFT;
            case KeyEvent.VK_RIGHT -> MovementState.Direction.RIGHT;
            default -> null;
        };
    }

    // One step of the game loop
    private void tick() {
        long nowNanos = System.nanoTime();
        double deltaSeconds = (nowNanos - lastTickNanos) / 1_000_000_000.0;
        lastTickNanos = nowNanos;

        // Guard against a huge first/hitching delta (e.g. window dragged)
        deltaSeconds = Math.min(deltaSeconds, 0.1);

        // Keep the scale / visible span / gradient matched to the window, and
        // build the world the first time the window has a size.
        updateForWindowSize();

        // Fade the shop feedback line out after a short while, on any screen.
        if (shopMessageTimer > 0.0) {
            shopMessageTimer = Math.max(0.0, shopMessageTimer - deltaSeconds);
            if (shopMessageTimer <= 0.0) {
                shopMessage = null;
            }
        }

        // The simulation (movement, damage, pickups, animation) only runs while
        // a game is in progress; the title and lose screens freeze the world.
        if (gameState == GameState.PLAYING) {
            playerMovement.update(deltaSeconds);

            // Scroll the reef so the turtle stays near the screen center
            updateCamera();

            // Step the chasing eels toward the turtle (stateful motion). Done
            // before damage so a newly-arrived eel can register its hit this tick.
            updateEels(deltaSeconds);

            // Advance the contact-damage timers and test for jellyfish hits
            updateDamage(deltaSeconds);

            // Out of health: freeze on the lose screen offering a restart.
            if (health <= 0) {
                gameState = GameState.LOST;
            } else {
                // Test for collecting the end-of-level golden key (and drive the
                // barrier's opening animation)
                checkKeyPickup(deltaSeconds);

                // Test for collecting any seashells (raises the score)
                checkShellPickup();

                // Advance the portal pulse and test whether the turtle has swum
                // into the glowing end portal (sets portalTouched for the future
                // level-2 teleport; currently it only lights up brighter).
                portalPulse += deltaSeconds;
                checkPortalTouch();

                // Animation: "hurt" overrides the normal choice while the hurt
                // animation is playing; otherwise walk while moving, idle stopped.
                if (player != null) {
                    if (hurtTimer > 0.0) {
                        player.setAnimation("hurt");
                    } else {
                        player.setAnimation(playerMovement.isMoving() ? "walk" : "idle");
                    }
                }
            }
        }

        repaint();
    }

    // True for the key the player uses to start a run or restart after losing.
    private static boolean isStartKey(int keyCode) {
        return keyCode == KeyEvent.VK_ENTER || keyCode == KeyEvent.VK_SPACE;
    }

    /**
     * Leaves the title screen to start a run, or restarts from the lose screen
     * without returning to the title. Resets every per-run value (health, score,
     * timers, key/shell pickups) and rebuilds the level so collected shells,
     * the golden key and the barrier all reappear.
     */
    private void startOrRestart() {
        // Fresh run: reset all purchased upgrades and the shop's shell currency.
        maxHealth = MAX_HEALTH;
        invincibleDurationSec = INVINCIBLE_DURATION_SEC;
        shop = new Shop();
        shopMessage = null;
        shopMessageTimer = 0.0;
        shopEnteredFromLose = false;
        playerMovement.setSpeed(PLAYER_SPEED);
        health = maxHealth;
        shells = 0;
        totalShellsCollected = 0;
        totalShellsPlaced = 0;
        shellsCollectedThisLevel = 0; // fresh run: no shells pre-collected
        hurtTimer = 0.0;
        invincibleTimer = 0.0;
        keyCollected = false;
        portalTouched = false;
        portalPulse = 0.0;
        currentLevel = 1;
        // Re-arm the swordfish wait so they begin on the first arrow press again.
        playerHasPressedKey = false;
        playerMovement.clearInput();
        playerMovement.setPosition(START_X, START_Y);
        playerMovement.setFacing(1); // start every level facing right
        // Rebuild the world so the restored level is not left in its end-of-run
        // state (shells, key, barrier and enemies all reappear).
        if (worldBuilt) {
            buildWorld();
        } else {
            updateForWindowSize();
        }
        gameState = GameState.PLAYING;
    }

    /**
     * Resets every per-run value and returns to the title screen. Used by the
     * "Play Again" button on the win screen.
     */
    private void returnToTitle() {
        maxHealth = MAX_HEALTH;
        invincibleDurationSec = INVINCIBLE_DURATION_SEC;
        shop = new Shop();
        shopMessage = null;
        shopMessageTimer = 0.0;
        playerMovement.setSpeed(PLAYER_SPEED);
        health = maxHealth;
        shells = 0;
        totalShellsCollected = 0;
        totalShellsPlaced = 0;
        shellsCollectedThisLevel = 0;
        shopEnteredFromLose = false;
        hurtTimer = 0.0;
        invincibleTimer = 0.0;
        keyCollected = false;
        portalTouched = false;
        portalPulse = 0.0;
        currentLevel = 1;
        playerHasPressedKey = false;
        playerMovement.clearInput();
        playerMovement.setPosition(START_X, START_Y);
        playerMovement.setFacing(1);
        if (worldBuilt) {
            buildWorld();
        } else {
            updateForWindowSize();
        }
        gameState = GameState.TITLE;
    }

    /**
     * Restarts after the turtle's health is exhausted, WITHOUT wiping the run.
     * Unlike {@link #startOrRestart()} (used from the title screen, which begins a
     * brand-new run), this stays on the same {@code currentLevel}. Shells collected
     * during the failed attempt are un-earned (the level's seashells respawn), but
     * the shop balance and any shells earned on previously completed levels are kept.
     * The world is rebuilt, so that level's seashells, the golden key and the barrier
     * all reappear for another attempt.
     */
    private void restartAfterDeath() {
        // Full lives and a clean slate for the level's damage/portal state. The
        // currentLevel is left untouched, and the score reverts to the level's
        // entry value so in-attempt shell pickups do not count. Purchased upgrades
        // (and their boosted max health) survive a death and restart.
        health = maxHealth;
        hurtTimer = 0.0;
        invincibleTimer = 0.0;
        keyCollected = false;
        portalTouched = false;
        portalPulse = 0.0;
        // Re-arm the swordfish wait so they begin on the first arrow press again.
        playerHasPressedKey = false;
        playerMovement.clearInput();
        playerMovement.setPosition(START_X, START_Y);
        playerMovement.setFacing(1); // start facing right
        // Rebuild the SAME level so its shells, the golden key and the barrier
        // reappear for another attempt. The cumulative shell totals are not
        // folded in here (that only happens when a level is completed).
        if (worldBuilt) {
            buildWorld();
        } else {
            updateForWindowSize();
        }
        gameState = GameState.PLAYING;
    }

    // Ticks the hurt and invincibility timers, and applies contact damage when
    // the (non-invincible) turtle's hitbox overlaps a jellyfish's hitbox. On a
    // hit: lose one health, start the hurt animation, and begin i-frames so a
    // single touch cannot drain more than one health.
    private void updateDamage(double deltaSeconds) {
        if (hurtTimer > 0.0) {
            hurtTimer = Math.max(0.0, hurtTimer - deltaSeconds);
        }
        if (invincibleTimer > 0.0) {
            invincibleTimer = Math.max(0.0, invincibleTimer - deltaSeconds);
        }
        if (invincibleTimer > 0.0 || health <= 0) {
            return; // still protected, or already down
        }
        double px = playerMovement.getHitboxX();
        double py = playerMovement.getHitboxY();
        double pw = playerMovement.getHitboxWidth();
        double ph = playerMovement.getHitboxHeight();
        for (Jellyfish j : jellyfish) {
            double[] hb = j.getHitbox(); // {x, y, width, height} in world px
            boolean overlap = px < hb[0] + hb[2] && px + pw > hb[0]
                    && py < hb[1] + hb[3] && py + ph > hb[1];
            if (overlap) {
                j.triggerAttack(JELLYFISH_ATTACK_DURATION_MS); // flash its attack
                takeHit();
                return; // one hit per contact is enough; i-frames cover the rest
            }
        }
        // A patrolling swordfish damages the turtle the same way: lose health,
        // flash its attack, and begin i-frames so one touch costs one health.
        for (Swordfish s : swordfish) {
            double[] hb = s.getHitbox(); // {x, y, width, height} in world px
            boolean overlap = px < hb[0] + hb[2] && px + pw > hb[0]
                    && py < hb[1] + hb[3] && py + ph > hb[1];
            if (overlap) {
                s.triggerAttack(SWORDFISH_ATTACK_DURATION_MS); // flash its attack
                takeHit();
                return;
            }
        }
        // A chasing eel damages the turtle the same way. The eel's damage box
        // uses its full body width but the full frame height, so a thin ribbon
        // that passes just above or below the turtle's centre still registers.
        for (Eel e : eels) {
            double[] hb = e.getDamageHitbox(); // {x, y, width, height} in world px
            boolean overlap = px < hb[0] + hb[2] && px + pw > hb[0]
                    && py < hb[1] + hb[3] && py + ph > hb[1];
            if (overlap) {
                e.triggerAttack(EEL_ATTACK_DURATION_MS); // flash its attack
                takeHit();
                return;
            }
        }
    }

    // Register that the turtle has been hit: lose one health, play the hurt
    // animation for a short time, and grant a brief window of invincibility.
    private void takeHit() {
        health = Math.max(0, health - 1);
        hurtTimer = HURT_DURATION_SEC;
        invincibleTimer = invincibleDurationSec;
    }

    // Centers the camera on the turtle, but clamps it to the level's ends so
    // it never scrolls past the start or the finish into empty space. Works in
    // design pixels: the visible horizontal span is viewWidth (not the raw
    // window width), since the whole scene is uniformly scaled at draw time.
    // The clamp uses traversableWidth so the camera can pan past the barrier
    // into the portal extension and reveal the glowing edge.
    private void updateCamera() {
        int width = viewWidth;
        if (traversableWidth <= width) {
            cameraX = 0;
            return;
        }
        double target = playerMovement.getX() + SPRITE_DRAW_SIZE / 2.0 - width / 2.0;
        double maxCamera = traversableWidth - width;
        cameraX = Math.max(0.0, Math.min(target, maxCamera));
    }

    // Runs every tick. Only the things that depend on the window size are
    // recomputed on a resize (scale, visible span, background gradient). The
    // world itself is in fixed design pixels, so it is built once, the first
    // time the window has a real size.
    private void updateForWindowSize() {
        int width = getWidth();
        int height = getHeight();

        if (width <= 0 || height <= 0 || (width == reefWidth && height == reefHeight)) {
            return;
        }
        reefWidth = width;
        reefHeight = height;

        // Uniform linear factor mapping design pixels to screen pixels. Height
        // drives it; the width is mapped by the same factor so the scene fills
        // the window with no distortion.
        scale = height / (double) DESIGN_HEIGHT;
        viewWidth = Math.max(1, (int) Math.round(width / scale));

        // The background gradient is painted in real window pixels *before* the
        // scale transform, so it covers the whole panel (no unscaled gaps).
        backgroundPaint = new GradientPaint(
                0f, 0f, GRADIENT_TOP,
                0f, height, GRADIENT_BOTTOM);

        if (!worldBuilt) {
            buildWorld();
            worldBuilt = true;
        }
    }

    // Builds the whole level in design pixels. Called once on the first sized
    // tick and again on each restart and on every level advance; NOT on resize.
    private void buildWorld() {
        // Resolve the active level's tunables and apply the ones that affect the
        // shared world geometry (width, reef layout seed, portal extent).
        cfg = LEVELS[Math.min(currentLevel, LEVELS.length) - 1];
        levelWidth = cfg.width;
        traversableWidth = levelWidth + PORTAL_EXTENSION;
        // A different seed needs a freshly built Reef (the layout classes are
        // constructed with the seed); the same seed reuses the existing one.
        if (cfg.seed != appliedReefSeed) {
            reef = new Reef(cfg.seed);
            appliedReefSeed = cfg.seed;
        }
        // Size rock gaps against the turtle's real collision box, not its
        // full sprite frame, so rocks can be tall obstacles that still leave
        // a navigable channel.
        int turtleClearance = (int) Math.round(playerMovement.getHitboxHeight());
        reef.rebuild(levelWidth, DESIGN_HEIGHT, turtleClearance);
        // Drop any coral/rock that pokes past the right edge (the barrier line)
        // so the open portal water beyond it stays empty, and clear the band it
        // vacated from the collision map so the turtle can swim freely there.
        trimReefPastBarrier(reef.getCollisionMap(), levelWidth, DESIGN_HEIGHT);
        scenery.clear();
        scenery.addAll(reef.getCorals());
        scenery.addAll(reef.getRocks());

        // Build the end-of-level barrier and its golden key before the enemies,
        // so the barrier's solid rectangle is already stamped in the collision
        // map and its position (barrierX) is known. The swordfish patrol is then
        // capped to stay clear of those columns, so no enemy clips the wall.
        buildGoal(DESIGN_HEIGHT);

        buildJellyfish(DESIGN_HEIGHT);
        scenery.addAll(jellyfish);
        buildSwordfish(DESIGN_HEIGHT);
        scenery.addAll(swordfish);
        // Eels are built last so the reef collision map already contains the
        // corals, rocks AND the end barrier (stamped by buildGoal); each eel is
        // then nudged clear of that artwork before it is allowed to roam.
        buildEels(DESIGN_HEIGHT);
        scenery.addAll(eels);
        buildSeashells();
        scenery.addAll(seashells);

        // Collide against the coral artwork itself across the whole level. The
        // reef only fills the first levelWidth pixels, but the movement bounds
        // extend through the portal area so the turtle can swim past the barrier.
        playerMovement.setSolidWorld(reef.getCollisionMap());
        playerMovement.setWorldBounds(traversableWidth, DESIGN_HEIGHT);
    }

    // Builds the goal at the far right of the level: a tall barrier (barrier_rock.png
    // stretched to the full play-area height) that the turtle cannot pass, whose
    // width matches the existing rocks so it reads as one more pillar. The golden
    // key is placed at fixed coordinates (or dropped into a clear gap between two
    // of the level's existing floor rocks near the end). The barrier's columns are
    // stamped into the reef collision map so it actually blocks the player.
    // Nothing is built once the key has been collected (keyCollected).
    private void buildGoal(int height) {
        // Remove any goal sprites from a previous build, and clear the barrier's
        // solid band from the (now-rebuilt) collision map.
        if (barrier != null) {
            scenery.remove(barrier);
            barrier = null;
        }
        if (goldenKey != null) {
            scenery.remove(goldenKey);
            goldenKey = null;
        }
        CollisionMap map = reef.getCollisionMap();
        if (barrierW > 0) {
            map.clearRect(barrierX, 0, barrierW, height);
        }
        barrierX = 0;
        barrierW = 0;

        if (keyCollected) {
            return;
        }

        // Collect the existing floor rocks (rising from the bottom), sorted left
        // to right, so we can size the barrier to match them and nest the key in a
        // gap between two of them.
        java.util.List<Rock> floor = new java.util.ArrayList<>();
        for (Rock r : reef.getRocks()) {
            if (!r.isFlipVertical()) {
                floor.add(r);
            }
        }
        floor.sort(java.util.Comparator.comparingDouble(Rock::getX));

        // Barrier width matches the widest existing rock so the wall is not a thin
        // sliver, but it stays full height. Pinned flush to the level's right edge.
        int barrierWidth = BARRIER_WIDTH;
        for (Rock r : floor) {
            barrierWidth = Math.max(barrierWidth, r.getDrawnWidth());
        }
        barrierW = barrierWidth;
        barrierX = Math.max(0, levelWidth - barrierW);
        map.addRect(barrierX, 0, barrierW, height);
        barrier = new Barrier("barrier_rock.png", barrierX, barrierW, height);
        scenery.add(barrier);

        // Remove any existing reef rock (rock_1.png / rock_2.png) that sits under
        // the tall barrier so it is not seen poking out beneath the wall. Only
        // rocks are touched here; the coral artwork is left in place.
        for (Rock r : new java.util.ArrayList<>(reef.getRocks())) {
            double rLeft = r.getX();
            double rRight = rLeft + r.getDrawnWidth();
            if (rRight > barrierX && rLeft < barrierX + barrierW) {
                scenery.remove(r);
                reef.getRocks().remove(r);
            }
        }

        int keyFrame = Math.max(1, (int) Math.round(48 * KEY_SCALE));
        if (KEY_USE_MANUAL_POSITION) {
            // Manual mode: place the key at this level's configured coordinates.
            goldenKey = new GoldenKey(GOLDEN_KEY_SHEET, cfg.keyX, cfg.keyY, KEY_SCALE);
            scenery.add(goldenKey);
        } else {
            // Auto mode: drop the key into the rightmost clear horizontal gap
            // between two neighbouring floor rocks (kept left of the barrier)
            // that is wide enough for it, centred in that gap and just above the
            // rocks' tops so the turtle can reach it by swimming through.
            boolean placed = false;
            for (int i = floor.size() - 1; i >= 1 && !placed; i--) {
                Rock left = floor.get(i - 1);
                Rock right = floor.get(i);
                double gapLeft = left.getX() + left.getDrawnWidth();
                double gapRight = Math.min(right.getX(), barrierX);
                if (gapRight - gapLeft >= keyFrame) {
                    int keyX = (int) Math.round((gapLeft + gapRight) / 2.0) - keyFrame / 2;
                    double tops = Math.max(left.getY(), right.getY()); // top of shorter
                    int keyY = (int) Math.max(0, tops - keyFrame / 2.0);
                    goldenKey = new GoldenKey(GOLDEN_KEY_SHEET, keyX, keyY, KEY_SCALE);
                    scenery.add(goldenKey);
                    placed = true;
                }
            }
            if (!placed) {
                // Fallback: no roomy rock gap, so hover the key in the open
                // channel just left of the barrier.
                int keyX = Math.max(0, barrierX - keyFrame - 30);
                int keyY = Math.max(0, (height - keyFrame) / 2);
                goldenKey = new GoldenKey(GOLDEN_KEY_SHEET, keyX, keyY, KEY_SCALE);
                scenery.add(goldenKey);
            }
        }
    }

    // The golden key and the barrier are handled in two stages:
    //   1) Touching the key collects it (sets keyCollected, removes just the key).
    //   2) Once the key is held, the barrier only disappears when the turtle is
    //      also pressed against it.
    // Runs every tick and is deliberately NOT gated by invincibility, so pickup
    // and opening always work.
    private void checkKeyPickup(double deltaSeconds) {
        double px = playerMovement.getHitboxX();
        double py = playerMovement.getHitboxY();
        double pw = playerMovement.getHitboxWidth();
        double ph = playerMovement.getHitboxHeight();

        // Stage 1: collect the key when the turtle overlaps it.
        if (goldenKey != null) {
            double[] kh = goldenKey.getHitbox(); // {x, y, w, h} in world px
            boolean overlapKey = px < kh[0] + kh[2] && px + pw > kh[0]
                    && py < kh[1] + kh[3] && py + ph > kh[1];
            if (overlapKey) {
                keyCollected = true;
                scenery.remove(goldenKey);
                goldenKey = null;
            }
        }

        // Stage 2: with the key held, begin opening the barrier once the turtle
        // presses against it. The wall is solid, so the turtle cannot overlap
        // it; we treat "touching" as its right edge pressing within a few
        // pixels of the barrier's left face. Instead of vanishing, the rock
        // plays a ~1s rise-into-ceiling animation (with a shake) while the band
        // it vacates is cleared from the collision map, so the turtle can swim
        // under it as it lifts.
        if (keyCollected && barrier != null) {
            final double touchTolerance = 6.0; // px of give to count as touching
            if (!barrier.isOpening()) {
                double gapToWall = barrierX - (px + pw);
                boolean touchingBarrier = gapToWall <= touchTolerance && px < barrierX;
                if (touchingBarrier) {
                    barrier.startOpening();
                }
            }
            if (barrier.isOpening()) {
                barrier.update(deltaSeconds);
                // Clear the floor band the rising rock has vacated so the
                // passage opens from the bottom up as it slides into the
                // ceiling. getOpenFloorY() is the current bottom edge; everything
                // below it is now free.
                int openFloorY = barrier.getOpenFloorY();
                reef.getCollisionMap().clearRect(barrierX, openFloorY,
                        barrierW, Math.max(0, DESIGN_HEIGHT - openFloorY));
                if (barrier.isFinished()) {
                    // Fully off the top edge: drop the sprite and reset the
                    // remembered band so nothing stale is left behind.
                    reef.getCollisionMap().clearRect(barrierX, 0, barrierW, DESIGN_HEIGHT);
                    scenery.remove(barrier);
                    barrier = null;
                    barrierX = 0;
                    barrierW = 0;
                }
            }
        }
    }

    // True once the turtle reaches the glowing end portal. This is only a flag for
    // now; the future level-2 teleport will read it (and should also be where the
    // turtle is moved to the next level's start). The portal is at the far right of
    // the extended world, past the barrier, so it cannot be touched until the
    // barrier is gone and the turtle swims to the very end of the level.
    private void checkPortalTouch() {
        if (portalTouched) {
            return;
        }
        double px = playerMovement.getHitboxX();
        double pw = playerMovement.getHitboxWidth();
        double portalLeft = traversableWidth - PORTAL_CORE_WIDTH;
        if (px + pw >= portalLeft) {
            portalTouched = true;
            // Freeze on the level-complete screen; ENTER continues to the next level.
            gameState = GameState.LEVEL_COMPLETE;
        }
    }

    // Moves the turtle to the far-right end of the level, parked just in front of
    // the glowing portal and vertically centered, then scrolls the camera so the
    // portal is visible behind the level-complete overlay. The turtle is turned to
    // face right (into the portal) and the end barrier is removed, mirroring what
    // happens when the level is completed normally. Used by the N skip key.
    private void teleportToPortal() {
        double portalLeft = traversableWidth - PORTAL_CORE_WIDTH;
        double x = portalLeft - SPRITE_DRAW_SIZE;
        double y = (DESIGN_HEIGHT - SPRITE_DRAW_SIZE) / 2.0;
        playerMovement.setPosition(x, y);
        playerMovement.setFacing(1); // face into the portal
        removeBarrier();
        updateCamera();
    }

    // Removes the end-of-level barrier: drops its sprite, clears its solid columns
    // from the collision map, and resets the remembered band. Safe to call when
    // there is no barrier. Used by the N skip so the frozen end screen does not
    // still show (or block on) a wall the turtle has effectively passed.
    private void removeBarrier() {
        if (barrier != null) {
            scenery.remove(barrier);
            barrier = null;
        }
        if (barrierW > 0) {
            reef.getCollisionMap().clearRect(barrierX, 0, barrierW, DESIGN_HEIGHT);
        }
        barrierX = 0;
        barrierW = 0;
    }

    // Draws the glowing portal edge at the far right of the extended world. It lives
    // in world space, so the camera only reveals it once the turtle has passed the
    // barrier and swum into the PORTAL_EXTENSION of open water. A soft cyan glow
    // band fades in from the left into a bright, pulsing core line at the very end;
    // the glow quickens and brightens after the turtle touches it.
    private void drawPortal(Graphics2D g2d) {
        final double right = traversableWidth;
        final double bandLeft = right - PORTAL_GLOW_BAND;
        // Pulse between ~0.55 and 1.0; faster and stronger once touched.
        final double speed = portalTouched ? 9.0 : 4.0;
        final double base = portalTouched ? 0.75 : 0.45;
        final double range = portalTouched ? 0.25 : 0.18;
        final double pulse = base + range * (0.5 + 0.5 * Math.sin(portalPulse * speed));

        // Soft outer glow: transparent at bandLeft, semi-bright cyan at the edge.
        Color glowOuter = new Color(PORTAL_TINT.getRed(), PORTAL_TINT.getGreen(),
                PORTAL_TINT.getBlue(), 0);
        Color glowInner = new Color(PORTAL_TINT.getRed(), PORTAL_TINT.getGreen(),
                PORTAL_TINT.getBlue(), (int) Math.round(150 * pulse));
        GradientPaint glow = new GradientPaint(
                (float) bandLeft, 0f, glowOuter, (float) right, 0f, glowInner);
        g2d.setPaint(glow);
        g2d.fillRect((int) Math.round(bandLeft), 0,
                (int) Math.round(right - bandLeft), DESIGN_HEIGHT);

        // Bright core line at the very end of the level.
        int coreAlpha = (int) Math.round(255 * Math.min(1.0, pulse + 0.15));
        Color core = new Color(PORTAL_CORE_COLOR.getRed(), PORTAL_CORE_COLOR.getGreen(),
                PORTAL_CORE_COLOR.getBlue(), coreAlpha);
        g2d.setColor(core);
        g2d.fillRect((int) Math.round(right - PORTAL_CORE_WIDTH), 0,
                PORTAL_CORE_WIDTH, DESIGN_HEIGHT);
    }

    // Places a few jellyfish in the open middle band of water (clear of both
    // coral rows) spread across the level's width. Their fixed world x means
    // they scroll with the reef; their vertical limits keep the bobbing inside
    // the gap between the seafloor and ceiling corals.
    private void buildJellyfish(int height) {
        jellyfish.clear();
        int drawn = Jellyfish.drawnSize();
        CollisionMap map = reef.getCollisionMap();

        // Open stretches across the level, at the configured fractions of the
        // width so they land among the reef rather than at its very ends. Each
        // gets its own travel band and a staggered phase so they do not bob in
        // lock-step.
        double[] xs = cfg.jellyXs;
        for (int i = 0; i < xs.length; i++) {
            int worldX = (int) Math.round(levelWidth * xs[i]);
            // Scan this jellyfish's own vertical line (its centre column) in the
            // collision map, which already contains both corals and rocks, so the
            // travel band excludes the reef and any rock in that exact column.
            int[] band = jellyBandAt(map, worldX + drawn / 2, height, drawn);
            jellyfish.add(new Jellyfish(JELLYFISH_SHEET, JELLYFISH_ATTACK_SHEET,
                    worldX, band[0], band[1], cfg.jellySpeed, i * 700L));
        }
    }

    // Places one swordfish that patrols the open middle band of water. It spawns
    // parked on the right edge of the world (the full level width),
    // then on the first arrow-key press swims left to the far edge, turns
    // around and returns right, repeating forever. Its fixed y keeps it in the
    // clear lane between the seafloor and ceiling corals/rocks.
    private void buildSwordfish(int height) {
        swordfish.clear();
        int drawn = Swordfish.drawnSize();
        // One swordfish per configured vertical lane. leftX is the far left of the
        // level; rightX parks it at the world's right edge. The collision map is
        // passed so the fish steers above/below/between rocks.
        // The patrol's right end stops just before the barrier so the fish never
        // swims into (or visually clips) the wall. With no barrier built, this is
        // the world's right edge as before.
        double rightX = (barrier != null && barrierW > 0)
                ? Math.max(0.0, barrierX - drawn)
                : Math.max(0.0, levelWidth - drawn);
        for (int i = 0; i < cfg.swordfishCount; i++) {
            double frac = cfg.swordfishYFracs[Math.min(i, cfg.swordfishYFracs.length - 1)];
            int y = (int) Math.max(0, Math.min(height - drawn, height * frac - drawn / 2.0));
            Swordfish s = new Swordfish(SWORDFISH_SHEET, SWORDFISH_ATTACK_SHEET,
                    0, rightX, y, cfg.swordfishSpeed,
                    reef.getCollisionMap(), height);
            // If the player already pressed a key this run, it should not be parked.
            if (playerHasPressedKey) {
                s.start();
            }
            swordfish.add(s);
        }
    }

    // Places one eel per configured x fraction. Each starts tucked against the
    // reef - the ceiling for even indices, the floor for odd - then is slid
    // inward, column by column, until its whole drawn frame sits in clear water,
    // so it never spawns embedded in coral or rock. From there it idles until the
    // turtle comes within its aggro radius, then gives chase.
    private void buildEels(int height) {
        eels.clear();
        int drawn = AnimatedEnemy.drawnSize();
        CollisionMap map = reef.getCollisionMap();
        // Hard east bound: an eel may never chase the turtle past the barrier line.
        // We capture it here, when the barrier is still present, so the limit stays
        // in force even after the barrier rises away (buildEels does not re-run).
        // Mirrors the swordfish patrol cap; falls back to the reef's right edge.
        double eastLimit = (barrier != null && barrierW > 0)
                ? Math.max(0.0, barrierX - drawn)
                : Math.max(0.0, levelWidth - drawn);
        double[][] authored = cfg.eels;
        for (int i = 0; i < authored.length; i++) {
            // Spawn positions are real design pixels (top-left of the frame),
            // authored per level in LEVELS. Clamp the x inside the bounded span.
            int worldX = clampToRange((int) Math.round(authored[i][0]),
                    0, (int) eastLimit);
            // The authored y is the desired reef anchor (top for y near 0, floor for
            // y near height-drawn). Use it as-is unless it overlaps solid artwork,
            // in which case nudge to the nearest clear row as a safety net.
            int anchorY = clampToRange((int) Math.round(authored[i][1]),
                    0, Math.max(0, height - drawn));
            int worldY = eelClearRow(map, worldX, drawn, anchorY, height);
            eels.add(new Eel(EEL_WALK_SHEET, EEL_ATTACK_SHEET, EEL_IDLE_SHEET,
                    worldX, worldY, cfg.eelSpeed, cfg.eelVerticalFactor,
                    map, height, eastLimit, EEL_AGGRO_RADIUS));
        }
    }

    /**
     * Returns the y of the top edge for an eel whose left edge is at {@code x} and
     * whose authored anchor is {@code anchorY}. If the drawn frame
     * [x,x+drawn) x [anchorY,anchorY+drawn) is already clear of solid artwork it is
     * returned unchanged; otherwise the nearest clear row within the play area is
     * searched outward (alternating above/below the anchor). Falls back to
     * {@code anchorY} if nothing is clear, letting the eel's own steering keep it
     * from pushing deeper.
     */
    private int eelClearRow(CollisionMap map, int x, int drawn, int anchorY,
                            int height) {
        int maxY = Math.max(0, height - drawn);
        if (!map.isAreaSolid(x, anchorY, drawn, drawn)) {
            return anchorY;
        }
        // Expand outward from the anchor, preferring the direction with the smaller
        // distance, until a clear row is found.
        for (int off = 1; off <= maxY; off++) {
            int below = anchorY + off;
            if (below <= maxY && !map.isAreaSolid(x, below, drawn, drawn)) {
                return below;
            }
            int above = anchorY - off;
            if (above >= 0 && !map.isAreaSolid(x, above, drawn, drawn)) {
                return above;
            }
        }
        return anchorY;
    }

    /** Clamps {@code v} into the inclusive [lo, hi] range (returns lo when hi < lo). */
    private static int clampToRange(int v, int lo, int hi) {
        if (hi < lo) {
            return lo;
        }
        return Math.max(lo, Math.min(v, hi));
    }

    // Steps every eel toward the turtle this tick. The eel decides internally
    // whether it is close enough to wake and chase; passing the turtle's centre
    // lets it home in on the player.
    private void updateEels(double deltaSeconds) {
        double pcx = playerMovement.getX() + SPRITE_DRAW_SIZE / 2.0;
        double pcy = playerMovement.getY() + SPRITE_DRAW_SIZE / 2.0;
        for (Eel e : eels) {
            e.update(deltaSeconds, pcx, pcy);
        }
        separateEels();
    }

    /**
     * Soft separation: after every eel has chased the turtle this tick, push any
     * overlapping pair of eels apart so a pack never fully merges into one body.
     * When two chasing eels coincide, the turtle could hide in the seam between
     * their thin hitboxes and take no damage; keeping the bodies in contact
     * (slightly apart, never stacked) closes that seam. Only eels that are
     * actually overlapping are moved, and only along whichever axis has the
     * smaller overlap, so independent pursuers are unaffected in normal play.
     * The correction is capped per tick so eels glide apart rather than teleport.
     */
    private void separateEels() {
        if (eels.size() < 2) {
            return;
        }
        int drawn = SPRITE_DRAW_SIZE;
        // How much two eels may overlap (0..1 of a body) before we push them apart.
        // A small tolerance keeps near-misses from jittering.
        final double overlapTolPx = drawn * 0.50;
        // Max per-axis correction per tick, so separation is smooth.
        final double maxNudgePx = drawn * 0.50;
        for (int i = 0; i < eels.size(); i++) {
            Eel a = eels.get(i);
            double ax = a.getX(), ay = a.getY();
            for (int j = i + 1; j < eels.size(); j++) {
                Eel b = eels.get(j);
                double bx = b.getX(), by = b.getY();
                // Overlap of two {drawn x drawn} bodies on each axis.
                double ovX = drawn - Math.abs(ax - bx);
                double ovY = drawn - Math.abs(ay - by);
                if (ovX <= overlapTolPx || ovY <= overlapTolPx) {
                    continue; // not overlapping enough on both axes
                }
                // Push apart along the axis with the smaller overlap.
                double nudge = Math.min(ovX, ovY) / 2.0;
                nudge = Math.min(nudge, maxNudgePx);
                if (ovX < ovY) {
                    double s = ax < bx ? 1.0 : -1.0;
                    a.nudge(-s * nudge, 0);
                    b.nudge(s * nudge, 0);
                } else {
                    double s = ay < by ? 1.0 : -1.0;
                    a.nudge(0, -s * nudge);
                    b.nudge(0, s * nudge);
                }
                // Refresh a's position in case the nudge was clamped at a bound.
                ax = a.getX();
                ay = a.getY();
            }
        }
    }

    /**
     * Picks the vertical travel band for a sprite of the given drawn height whose
     * centre column is at world x {@code cx}. The collision map holds the opaque
     * pixels of every solid (corals and rocks), so each clear run of rows along
     * {@code cx} is a gap between obstacles. We keep the run that lets the sprite
     * bob the furthest. With no rock in the column this is the single clear run
     * (full height minus the reefs there); with a rock the column splits and we
     * take the larger run (reef-to-rock). The returned bounds are for the sprite's
     * TOP edge and keep the whole body inside the chosen run. If no run is tall
     * enough, both values are equal so the sprite is pinned and never sits inside
     * a rock or reef.
     *
     * @return a two-element array {lowTopY, highTopY} for the sprite's top edge
     */
    private int[] jellyBandAt(CollisionMap map, int cx, int height, int drawn) {
        int bestLow = -1;   // top edge of the widest clear run found
        int bestHigh = -1;  // bottom-most valid top edge within that run
        int bestLen = -1;   // travel length of that run, used to keep the widest

        int runStart = -1;
        for (int y = 0; y <= height; y++) {
            // Treat y == height as a solid boundary so a free run that reaches
            // the bottom of the column is still closed and measured below.
            boolean solid = (y >= height) || map.isSolid(cx, y);
            if (!solid) {
                if (runStart < 0) {
                    runStart = y; // begin a free run
                }
                continue;
            }
            // Hit a solid row: close off any open run [runStart, y-1]
            if (runStart >= 0) {
                int runLen = (y - 1) - runStart + 1;
                if (runLen >= drawn) {
                    int low = runStart;
                    int high = (y - 1) - drawn + 1;
                    int travel = high - low;
                    if (travel > bestLen) {
                        bestLen = travel;
                        bestLow = low;
                        bestHigh = high;
                    }
                }
                runStart = -1;
            }
        }

        // Fallback: no run tall enough for the whole sprite; pin it centred so it
        // still shows and, being stationary, never drifts into a rock or reef.
        if (bestLen < 0) {
            int mid = Math.max(0, (height - drawn) / 2);
            return new int[]{mid, mid};
        }
        return new int[]{bestLow, bestHigh};
    }

    // Drawn width of a scenery sprite in design pixels, used for viewport
    // culling. Falls back to the full visible width (so it is never culled) for
    // any scenery type that does not report a width.
    private int sceneryDrawnWidth(Sprite s) {
        if (s instanceof Coral c) {
            return c.getDrawnWidth();
        }
        if (s instanceof Rock r) {
            return r.getDrawnWidth();
        }
        if (s instanceof Jellyfish j) {
            return j.getDrawnWidth();
        }
        if (s instanceof Swordfish s2) {
            return s2.getDrawnWidth();
        }
        if (s instanceof Eel e) {
            return e.getDrawnWidth();
        }
        if (s instanceof GoldenKey k) {
            return k.getDrawnWidth();
        }
        if (s instanceof Seashell sh) {
            return sh.getDrawnWidth();
        }
        if (s instanceof Barrier b) {
            return b.getDrawnWidth();
        }
        return viewWidth;
    }

    // Method to add sprites to the game panel
    public void addSprite(Sprite s) {
        this.sprites.add(s);
    }

    /**
     * Adds the player sprite driven by this panel's movement state.
     *
     * @param s the player's animated sprite
     */
    public void addPlayer(AnimatedSprite s) {
        player = s;
        sprites.add(s);
    }

    /** The movement state that the arrow keys drive. */
    public MovementState getPlayerMovement() {
        return playerMovement;
    }

    // Method that loops through all sprites and draws them every time repaint is called by the timer
    protected void paintComponent(Graphics g) {
        // This super call is required! The panel is non-opaque, so this does not
        // do a redundant full-panel background clear; the gradient below is the
        // only background fill each frame.
        super.paintComponent(g);

        Graphics2D g2d = (Graphics2D) g;

        // Vertical gradient background (light blue to dark navy), painted in real
        // window pixels *before* the scale transform so it covers the entire
        // panel. The paint is cached and only rebuilt on resize. The null guard
        // covers a first paint before the sized tick has run.
        GradientPaint gradient = backgroundPaint;
        if (gradient == null) {
            gradient = new GradientPaint(
                    0f, 0f, GRADIENT_TOP, 0f, getHeight(), GRADIENT_BOTTOM);
        }
        g2d.setPaint(gradient);
        g2d.fillRect(0, 0, getWidth(), getHeight());

        // Scale the whole scene by the uniform factor so the design-height world
        // fills the current window height (and width, via viewWidth). Everything
        // drawn below - the reef, sprites, HUD and overlay text - is expressed in
        // design pixels and shrinks/grows together.
        AffineTransform previous = g2d.getTransform();
        g2d.scale(scale, scale);

        // The transform in design space with no camera shift, kept so the HUD and
        // overlays (screen-fixed) can be drawn after the world without the camera
        // offset but still under the same scale.
        AffineTransform designSpace = g2d.getTransform();

        // Shift the world left by the camera so the reef scrolls past the
        // (near-center) turtle.
        g2d.translate(-cameraX, 0);

        // The reef sits behind the player. Skip scenery lying entirely off the
        // camera so far-away corals and rocks are never drawn.
        double camLeft = cameraX;
        double camRight = cameraX + viewWidth;
        for (Sprite s : scenery) {
            double left = s.getX();
            double right = left + sceneryDrawnWidth(s);
            if (right < camLeft || left > camRight) {
                continue;
            }
            s.draw(g2d, s.getX(), s.getY(), viewWidth, DESIGN_HEIGHT);
        }

        // Loop through sprites and call draw on each
        for (Sprite s : sprites) {
            s.draw(g2d, s.getX(), s.getY(), viewWidth, DESIGN_HEIGHT);
        }

        // The glowing end-of-level portal, drawn in world space (so it scrolls in
        // only once the turtle passes the barrier) and on top of the sprites.
        drawPortal(g2d);

        // HUD / overlays are drawn in design space (camera shift removed, but the
        // scale kept). The title and lose screens replace the in-game HUD with a
        // dimmed overlay showing their own text.
        g2d.setTransform(designSpace);
        switch (gameState) {
            case TITLE -> drawTitleScreen(g2d);
            case LOST -> drawLoseScreen(g2d);
            case LEVEL_COMPLETE -> drawLevelCompleteScreen(g2d);
            case SHOP -> drawShopScreen(g2d);
            case WON -> drawWinScreen(g2d);
            default -> {
                drawHud(g2d);
            }
        }

        g2d.setTransform(previous);

        // Flush the frame to the display now (helps choppy animation on X11 /
        // remote displays).
        Toolkit.getDefaultToolkit().sync();
    }

    // Dims the whole panel so overlay text reads clearly over the live reef
    // that scrolls (frozen) behind it. Drawn in design space, so it covers the
    // full visible span.
    private void dimScreen(Graphics2D g2d) {
        g2d.setColor(DIM_COLOR);
        g2d.fillRect(0, 0, viewWidth, DESIGN_HEIGHT);
    }

    // Centers a line of text horizontally at the given baseline y (design px).
    private void drawCenteredString(Graphics2D g2d, String text, int y) {
        FontMetrics fm = g2d.getFontMetrics();
        int x = (viewWidth - fm.stringWidth(text)) / 2;
        g2d.drawString(text, x, y);
    }

    // Centers a line of text horizontally at the given baseline y, anchored on a
    // specific center x (design px) rather than the full view width. Used by the
    // overlay cards so their text follows the card even if the card is not
    // screen-centered.
    private void drawCenteredStringAtX(Graphics2D g2d, String text, int centerX, int y) {
        FontMetrics fm = g2d.getFontMetrics();
        int x = centerX - fm.stringWidth(text) / 2;
        g2d.drawString(text, x, y);
    }

    // The title screen: an ocean-themed card with the game's name, placeholder
    // copy, and a Start button. Laid out in design pixels under the scene scale.
    private void drawTitleScreen(Graphics2D g2d) {
        overlayButtons.clear();
        int[] origin = drawOverlayCard(g2d, 650, 440);
        int px = origin[0];
        int py = origin[1];
        int cx = px + 325;
        FontMetrics fm;

        g2d.setColor(Color.WHITE);
        g2d.setFont(TITLE_FONT);
        fm = g2d.getFontMetrics();
        g2d.drawString(TITLE_NAME, cx - fm.stringWidth(TITLE_NAME) / 2, py + 80);

        g2d.setColor(SHOP_CARD_DIM);
        g2d.setFont(BODY_FONT);
        int lineY = py + 130;
        for (String line : TITLE_PLACEHOLDER_LINES) {
            if (!line.isEmpty()) {
                fm = g2d.getFontMetrics();
                g2d.drawString(line, cx - fm.stringWidth(line) / 2, lineY);
            }
            lineY += 28;
        }

        int btnX = cx;
        int btnY = py + 330;
        drawOverlayButton(g2d, btnX, btnY, BTN_START, this::startOrRestart);
    }

    private int[] drawOverlayCard(Graphics2D g2d, int w, int h) {
        dimScreen(g2d);
        int cx = viewWidth / 2;
        int cy = DESIGN_HEIGHT / 2;
        int px = (viewWidth - w) / 2;
        int py = cy - h / 2;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        RoundRectangle2D card = new RoundRectangle2D.Float(px, py, w, h, 48, 48);
        g2d.setPaint(new GradientPaint(
                px, py, SHOP_PANEL_BG_TOP,
                px, py + h, SHOP_PANEL_BG_BOTTOM));
        g2d.fill(card);
        g2d.setColor(SHOP_PANEL_BORDER);
        g2d.setStroke(new BasicStroke(4f));
        g2d.draw(card);
        // A few decorative bubbles for the ocean feel.
        g2d.setColor(new Color(0xff, 0xff, 0xff, 22));
        int[][] bubbles = {
                {px + 50, py + 60, 7},
                {px + 85, py + 110, 4},
                {px + w - 65, py + 80, 9},
                {px + w - 40, py + 140, 4},
        };
        for (int[] b : bubbles) {
            g2d.fillOval(b[0], b[1], b[2] * 2, b[2] * 2);
        }
        return new int[]{px, py};
    }

    // The lose screen shown when the turtle runs out of health. An ocean-themed
    // card with a headline, the final score, and two buttons: "Try Again"
    // (restarts the level) and "Shop" (opens the upgrade shop).
    private void drawLoseScreen(Graphics2D g2d) {
        overlayButtons.clear();
        int[] origin = drawOverlayCard(g2d, 600, 380);
        int px = origin[0];
        int py = origin[1];
        int cx = px + 300;

        g2d.setColor(LOSE_COLOR);
        g2d.setFont(LOSE_HEADLINE_FONT);
        drawCenteredStringAtX(g2d, LOSE_HEADLINE, cx, py + 95);

        g2d.setColor(Color.WHITE);
        g2d.setFont(LOSE_SCORE_FONT);
        drawCenteredStringAtX(g2d, "Shells: " + shells, cx, py + 145);

        g2d.setColor(SHOP_CARD_DIM);
        g2d.setFont(BODY_FONT);
        drawCenteredStringAtX(g2d, "The turtle didn't make it... :(", cx, py + 185);

        int btnY = py + 250;
        int btnX1 = cx - OVERLAY_BUTTON_W / 2 - OVERLAY_BUTTON_GAP / 2;
        int btnX2 = cx + OVERLAY_BUTTON_W / 2 + OVERLAY_BUTTON_GAP / 2;
        drawOverlayButton(g2d, btnX1, btnY, BTN_TRY_AGAIN, this::restartAfterDeath);
        drawOverlayButton(g2d, btnX2, btnY, BTN_SHOP, () -> enterShop(true));
    }

    // The level-complete screen shown when the turtle reaches the end portal.
    // An ocean-themed card with a congratulatory headline, the shell collection
    // count, and two buttons: "Shop" (spend shells on upgrades) and "Next Level"
    // (skip the shop and advance immediately). On the final level the second
    // button becomes "Finish" and goes to the win screen.
    private void drawLevelCompleteScreen(Graphics2D g2d) {
        overlayButtons.clear();
        int[] origin = drawOverlayCard(g2d, 600, 380);
        int px = origin[0];
        int py = origin[1];
        int cx = px + 300;

        boolean isFinal = currentLevel >= LEVELS.length;

        g2d.setColor(LEVEL_COMPLETE_COLOR);
        g2d.setFont(LOSE_FONT);
        String headline = "Level " + currentLevel + " complete!";
        drawCenteredStringAtX(g2d, headline, cx, py + 95);

        g2d.setColor(Color.WHITE);
        g2d.setFont(LOSE_SCORE_FONT);
        int collected = Math.min(shellsTotal, shellsTotal - seashells.size());
        String shellLine = collected + "/" + shellsTotal + " shells collected";
        drawCenteredStringAtX(g2d, shellLine, cx, py + 145);

        g2d.setColor(SHOP_CARD_DIM);
        g2d.setFont(BODY_FONT);
        String carriedLine = "Carrying: " + shells;
        drawCenteredStringAtX(g2d, carriedLine, cx, py + 185);

        int btnY = py + 250;
        if (isFinal) {
            // Final level: a single centered "Finish" button (no shop).
            drawOverlayButton(g2d, cx, btnY, BTN_FINISH, this::continueToNextLevel);
        } else {
            int btnX1 = cx - OVERLAY_BUTTON_W / 2 - OVERLAY_BUTTON_GAP / 2;
            int btnX2 = cx + OVERLAY_BUTTON_W / 2 + OVERLAY_BUTTON_GAP / 2;
            drawOverlayButton(g2d, btnX1, btnY, BTN_SHOP, () -> enterShop(false));
            drawOverlayButton(g2d, btnX2, btnY, BTN_NEXT_LEVEL, this::continueToNextLevel);
        }
    }

    // The win screen shown after the turtle finishes the final level. An
    // ocean-themed card with a congratulatory headline, the cumulative score
    // and shells collected across the entire run, and a Play Again button.
    private void drawWinScreen(Graphics2D g2d) {
        overlayButtons.clear();
        int[] origin = drawOverlayCard(g2d, 600, 400);
        int px = origin[0];
        int py = origin[1];
        int cx = px + 300;

        g2d.setColor(WIN_COLOR);
        g2d.setFont(LOSE_FONT);
        drawCenteredStringAtX(g2d, WIN_HEADLINE, cx, py + 90);

        g2d.setColor(LEVEL_COMPLETE_COLOR);
        g2d.setFont(BODY_FONT);
        drawCenteredStringAtX(g2d, WIN_SUBLINE, cx, py + 135);

        g2d.setColor(Color.WHITE);
        g2d.setFont(LOSE_SCORE_FONT);
        String finalLine = "Final Shells: " + shells;
        drawCenteredStringAtX(g2d, finalLine, cx, py + 180);

        String totalLine = "Total Shells: " + totalShellsCollected + "/" + totalShellsPlaced;
        drawCenteredStringAtX(g2d, totalLine, cx, py + 215);

        int btnY = py + 300;
        drawOverlayButton(g2d, cx, btnY, BTN_PLAY_AGAIN, this::returnToTitle);
    }

    // Advances from the level-complete screen to the next level. Keeps the running
    // score and current health, moves the turtle back to the start, and rebuilds
    // the world for the new level. (Levels currently share the same layout; the
    // per-level configuration is the next step.)
    private void continueToNextLevel() {
        // Fold this level's shell stats into the running totals BEFORE the world
        // is rebuilt (which would reset seashells and shellsTotal).
        totalShellsCollected += Math.min(shellsTotal, shellsTotal - seashells.size());
        totalShellsPlaced += shellsTotal;

        // Reaching the portal on the final level ends the run on the win screen;
        // the world stays frozen so the player can review their totals.
        if (currentLevel >= LEVELS.length) {
            gameState = GameState.WON;
            return;
        }

        currentLevel++;
        // Snapshot the score at the start of this new level. If the turtle dies
        // here, restartAfterDeath() rolls back to exactly this value.
        shellsCollectedThisLevel = 0; // new level: no shells pre-collected yet
        // Start each new level with a full set of lives (purchased max health
        // upgrades persist, so top up to maxHealth, not the base MAX_HEALTH).
        health = maxHealth;
        hurtTimer = 0.0;
        invincibleTimer = 0.0;
        keyCollected = false;
        portalTouched = false;
        portalPulse = 0.0;
        playerHasPressedKey = false;
        playerMovement.clearInput();
        playerMovement.setPosition(START_X, START_Y);
        playerMovement.setFacing(1); // start every level facing right
        if (worldBuilt) {
            buildWorld();
        } else {
            updateForWindowSize();
        }
        gameState = GameState.PLAYING;
    }

    // Entry to the between-levels shop screen. On the final level there is no
    // next level, so the level-complete screen goes straight to the win screen
    // instead of here; this method always has a real next level to offer.
    private void enterShop() {
        // The shop is reachable from the lose screen on any level, including the
        // final one, so there is no early-out here. (The shop's own Continue /
        // Finish button routes on to the next level or the win screen.)
        // Preserve the existing flag: the lose screen passes true, the
        // level-complete screen passes false, and callers that don't specify
        // keep whatever value was set last (defaults to false = level-complete).
        shopMessage = null;
        shopMessageTimer = 0.0;
        gameState = GameState.SHOP;
    }

    // Overload that records WHY the shop was opened, so the Continue button can
    // route back correctly (re-attempt the same level on death, or advance on a
    // completed level).
    private void enterShop(boolean fromLose) {
        shopEnteredFromLose = fromLose;
        enterShop();
    }

    // The screen-space (design pixels) hit-rect of each shop upgrade card, in
    // Upgrade-ordinal order. Recomputed every frame by drawShopScreen and used
    // by the mouse listener to decide which card a click lands on.
    private final java.awt.Rectangle[] shopCardRects = {
            new java.awt.Rectangle(), new java.awt.Rectangle(), new java.awt.Rectangle()
    };

    // Handles a click (or 1/2/3 key press) on the shop screen. All the rules
    // (price, affordability, one-shot purchase) live in Shop; this method only
    // applies the effect of a successful purchase and sets the short feedback line.
    private void handleShopBuy(Shop.Upgrade upgrade) {
        if (shop.buy(upgrade)) {
            switch (upgrade) {
                case SWIM_SPEED -> playerMovement.setSpeed(
                        playerMovement.getSpeed() + SPEED_UPGRADE_BONUS);
                case MAX_HEALTH -> {
                    maxHealth++;
                    health++;
                }
                case INVINCIBILITY -> invincibleDurationSec += INVINCIBILITY_UPGRADE_BONUS;
            }
            // Sync the HUD shell counter with the shop balance after spending.
            shells = shop.getShells();
            int newLevel = shop.levelOf(upgrade);
            shopMessage = newLevel >= Shop.MAX_LEVEL
                    ? "Maxed out!"
                    : "Level " + newLevel + " purchased!";
        } else {
            shopMessage = shop.full(upgrade)
                    ? "Already maxed"
                    : "Not enough shells!";
        }
        shopMessageTimer = SHOP_MESSAGE_SECONDS;
    }

    // The between-levels shop overlay: one big ocean-themed card centered on
    // the dimmed frozen world, holding the headline, the shell balance, and
    // three upgrade cards side by side. Each upgrade card lists the upgrade and
    // the shells it costs; clicking a card (or pressing 1-3) buys the upgrade.
    // All purchase rules live in Shop.
    private void drawShopScreen(Graphics2D g2d) {
        dimScreen(g2d);
        int cy = DESIGN_HEIGHT / 2;
        int panelX = (viewWidth - SHOP_PANEL_W) / 2;
        int panelY = cy - SHOP_PANEL_H / 2;
        int cx = panelX + SHOP_PANEL_W / 2;

        // --- The one big ocean-themed card ---------------------------------
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        RoundRectangle2D panel = new RoundRectangle2D.Float(
                panelX, panelY, SHOP_PANEL_W, SHOP_PANEL_H, 48, 48);
        g2d.setPaint(new GradientPaint(
                panelX, panelY, SHOP_PANEL_BG_TOP,
                panelX, panelY + SHOP_PANEL_H, SHOP_PANEL_BG_BOTTOM));
        g2d.fill(panel);
        g2d.setColor(SHOP_PANEL_BORDER);
        g2d.setStroke(new BasicStroke(4f));
        g2d.draw(panel);

        // Bubbles drifting inside the panel for a little life.
        g2d.setColor(new Color(0xff, 0xff, 0xff, 22));
        int[][] bubbles = {
                {panelX + 55, panelY + 70, 7},
                {panelX + 90, panelY + 120, 4},
                {panelX + SHOP_PANEL_W - 70, panelY + 90, 9},
                {panelX + SHOP_PANEL_W - 45, panelY + 150, 4},
                {panelX + SHOP_PANEL_W / 2 - 60, panelY + 40, 5},
                {panelX + SHOP_PANEL_W / 2 + 70, panelY + 45, 6},
        };
        for (int[] b : bubbles) {
            g2d.fillOval(b[0], b[1], b[2] * 2, b[2] * 2);
        }

        // Headline and shell balance.
        g2d.setColor(LEVEL_COMPLETE_COLOR);
        g2d.setFont(LOSE_FONT);
        drawCenteredStringAtX(g2d, SHOP_HEADLINE, cx, panelY + 80);

        g2d.setColor(SHOP_CARD_DIM);
        g2d.setFont(LOSE_SCORE_FONT);
        drawCenteredStringAtX(g2d, SHOP_BALANCE_CAPTION, cx, panelY + 130);
        g2d.setColor(PROMPT_COLOR);
        g2d.setFont(new Font(ARIMO_BOLD_FAMILY, Font.BOLD, 34));
        drawCenteredStringAtX(g2d, String.valueOf(shop.getShells()), cx, panelY + 172);

        // --- The three upgrade cards, side by side -------------------------
        int totalCardW = 3 * SHOP_CARD_W + 2 * SHOP_CARD_GAP;
        int cardsX = cx - totalCardW / 2;
        int cardsY = panelY + 210;
        Shop.Upgrade[] ups = Shop.Upgrade.values();
        for (int i = 0; i < ups.length; i++) {
            Shop.Upgrade up = ups[i];
            int x = cardsX + i * (SHOP_CARD_W + SHOP_CARD_GAP);
            shopCardRects[i].setBounds(x, cardsY, SHOP_CARD_W, SHOP_CARD_H);
            drawShopCard(g2d, x, cardsY, up, i);
        }

        // Feedback line (inside the panel, below the cards).
        if (shopMessage != null && shopMessageTimer > 0.0) {
            g2d.setColor(PROMPT_COLOR);
            g2d.setFont(PROMPT_FONT);
            drawCenteredStringAtX(g2d, shopMessage, cx, cardsY + SHOP_CARD_H + 40);
        }
        // Continue button at the bottom of the panel. The shop is only ever
        // reached from a level-complete screen or the lose screen, so this
        // button always continues forward (or re-attempts the same level after
        // a death). It is never the final-level "finish" action - that path
        // goes straight from level-complete to the win screen - so the label
        // says "Continue", not "Finish", even on the final level.
        overlayButtons.clear();
        String label = BTN_CONTINUE;
        // Route the Continue button based on WHY the shop was opened:
        //  - from the lose screen  → re-attempt the same level (restartAfterDeath)
        //  - from level-complete   → advance to the next level (continueToNextLevel)
        Runnable action = shopEnteredFromLose
                ? this::restartAfterDeath
                : this::continueToNextLevel;
        drawOverlayButton(g2d, panelX + SHOP_PANEL_W / 2,
                cardsY + SHOP_CARD_H + 60,
                label,
                action);
    }

    // Draws one of the three upgrade cards on the shop panel: a rounded
    // ocean-colored card with the upgrade label, its shell cost, and either an
    // "Owned" stamp or a "Click to buy" hint. The border glows when affordable.
    private void drawShopCard(Graphics2D g2d, int x, int y,
                              Shop.Upgrade up, int index) {
        int level = shop.levelOf(up);
        boolean maxed = level >= Shop.MAX_LEVEL;
        boolean affordable = !maxed && shop.getShells() >= shop.nextCostOf(up);
        boolean hovered = !maxed && (hoveredShopCardIndex == index);
        boolean pressed = !maxed && (pressedShopCardIndex == index);
        int w = SHOP_CARD_W;
        int h = SHOP_CARD_H;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        // Sunk offset when pressed; slight lift when hovered.
        int dy = pressed ? 4 : (hovered ? -2 : 0);
        int cy = y + dy;
        RoundRectangle2D card = new RoundRectangle2D.Float(x, cy, w, h, 28, 28);
        // Pressed: darker. Hovered: brighter. Otherwise: normal.
        Color top, bottom;
        if (pressed) {
            top = new Color(0x08, 0x3a, 0x52);
            bottom = new Color(0x04, 0x22, 0x34);
        } else if (hovered) {
            top = new Color(0x1e, 0x94, 0xba);
            bottom = new Color(0x10, 0x5e, 0x80);
        } else {
            top = SHOP_CARD_BG_TOP;
            bottom = SHOP_CARD_BG_BOTTOM;
        }
        g2d.setPaint(new GradientPaint(
                x, cy, top, x, cy + h, bottom));
        g2d.fill(card);
        // Border: white flash when pressed, bright glow when hovered.
        Color borderColor;
        float borderWidth;
        if (maxed) {
            borderColor = SHOP_CARD_BORDER;
            borderWidth = 2f;
        } else if (pressed) {
            borderColor = Color.WHITE;
            borderWidth = 4f;
        } else if (hovered) {
            borderColor = new Color(0xc8, 0xff, 0xff, 255);
            borderWidth = 3.5f;
        } else {
            borderColor = affordable ? SHOP_CARD_BORDER_AFFORD : SHOP_CARD_BORDER;
            borderWidth = 3f;
        }
        g2d.setColor(borderColor);
        g2d.setStroke(new BasicStroke(borderWidth));
        g2d.draw(card);
        // All inner content is shifted by dy to match the card's position.
        int innerY = cy;
        int cx = x + w / 2;
        if (maxed) {
            // Dim the whole card and stamp it.
            g2d.setColor(new Color(0, 0, 0, 90));
            g2d.fill(card);
            g2d.setColor(LEVEL_COMPLETE_COLOR);
            g2d.setFont(new Font(ARIMO_BOLD_FAMILY, Font.BOLD, 26));
            g2d.drawString("Maxed", cx - g2d.getFontMetrics().stringWidth("Maxed") / 2, innerY + h / 2);
            g2d.setColor(SHOP_CARD_DIM);
            g2d.setFont(BODY_FONT);
            String ownLabel = SHOP_UPGRADE_LABELS[index];
            g2d.drawString(ownLabel, cx - g2d.getFontMetrics().stringWidth(ownLabel) / 2, innerY + h / 2 + 36);
            return;
        }
        // Item glyph (a small emoji-style mark) at the top of the card.
        g2d.setColor(SHOP_CARD_TEXT);
        // Powerup icon drawn as a Graphics2D vector shape (lightning bolt / heart /
        // crossed swords) so it renders identically on every platform with no
        // dependency on an emoji-capable font.
        drawShopIcon(g2d, index, cx, innerY + 80);
        // Current level (e.g. "Level 2 / 3").
        g2d.setColor(LEVEL_COMPLETE_COLOR);
        g2d.setFont(new Font(ARIMO_BOLD_FAMILY, Font.BOLD, 16));
        String levelLabel = "Level " + level + " / " + Shop.MAX_LEVEL;
        g2d.drawString(levelLabel, cx - g2d.getFontMetrics().stringWidth(levelLabel) / 2, innerY + 112);
        // Upgrade label, word-wrapped to fit the card width.
        g2d.setColor(SHOP_CARD_TEXT);
        g2d.setFont(new Font(ARIMO_BOLD_FAMILY, Font.BOLD, 20));
        drawWrappedCentered(g2d, SHOP_UPGRADE_LABELS[index], cx, innerY + 145, w - 36);
        // Small detail line: exactly what this next level changes.
        g2d.setColor(SHOP_CARD_DIM);
        g2d.setFont(new Font(ARIMO_REGULAR_FAMILY, Font.PLAIN, 14));
        String detail = shopUpgradeDetail(up);
        g2d.drawString(detail, cx - g2d.getFontMetrics().stringWidth(detail) / 2, innerY + 196);
        // Price line for the next level.
        g2d.setColor(SHOP_CARD_TEXT);
        g2d.setFont(new Font(ARIMO_REGULAR_FAMILY, Font.PLAIN, 18));
        String price = shop.nextCostOf(up) + " shells";
        g2d.drawString(price, cx - g2d.getFontMetrics().stringWidth(price) / 2, innerY + h - 64);
        // Affordable highlight, or a "too poor" dimmed hint.
        g2d.setFont(new Font(ARIMO_BOLD_FAMILY, Font.BOLD, 18));
        g2d.setColor(affordable ? PROMPT_COLOR : SHOP_CARD_DIM);
        String hint = affordable ? SHOP_CARD_CLICK_HINT : "Need "
                + (shop.nextCostOf(up) - shop.getShells()) + " more";
        g2d.drawString(hint, cx - g2d.getFontMetrics().stringWidth(hint) / 2, innerY + h - 34);
    }

    // Builds the small "current -> next" description shown under a shop card's
    // main label, e.g. "3 lives -> 4 lives". Reflects the player's live stats,
    // so after a level is bought the card shows the next step up.
    private String shopUpgradeDetail(Shop.Upgrade up) {
        switch (up) {
            case SWIM_SPEED -> {
                // Expressed as a multiple of the base speed, where 1x is PLAYER_SPEED.
                java.text.DecimalFormat df = new java.text.DecimalFormat("0.#");
                double curMult = playerMovement.getSpeed() / PLAYER_SPEED;
                double nextMult = curMult + SPEED_UPGRADE_BONUS / PLAYER_SPEED;
                return df.format(curMult) + "x -> " + df.format(nextMult) + "x swim speed";
            }
            case MAX_HEALTH -> {
                return maxHealth + " -> " + (maxHealth + 1) + " lives";
            }
            case INVINCIBILITY -> {
                // 1.0 -> 1.8 s, trimmed of trailing zeros.
                java.text.DecimalFormat df = new java.text.DecimalFormat("0.#");
                return df.format(invincibleDurationSec) + " -> "
                        + df.format(invincibleDurationSec + INVINCIBILITY_UPGRADE_BONUS)
                        + " s invincibility";
            }
        }
        return "";
    }

    // Draws a string centered horizontally on {@code cx} and wrapping its lines
    // to fit within {@code maxWidth}; the first line's baseline starts at {@code y}.
    private void drawWrappedCentered(Graphics2D g2d, String text,
                                     int cx, int y, int maxWidth) {
        FontMetrics fm = g2d.getFontMetrics();
        String[] words = text.split("\\s+");
        StringBuilder line = new StringBuilder();
        int cursor = y;
        for (String word : words) {
            String probe = line.length() == 0 ? word : line + " " + word;
            if (fm.stringWidth(probe) > maxWidth && line.length() > 0) {
                g2d.drawString(line.toString(),
                        cx - fm.stringWidth(line.toString()) / 2, cursor);
                line = new StringBuilder(word);
                cursor += fm.getHeight();
            } else {
                line = new StringBuilder(probe);
            }
        }
        g2d.drawString(line.toString(),
                cx - fm.stringWidth(line.toString()) / 2, cursor);
    }

    // Converts a mouse click in the panel into the shop card it landed on
    // (null if none), matching the card rects computed by drawShopScreen.
    private Shop.Upgrade shopCardAt(int x, int y) {
        if (x < 0 || y < 0 || x >= getWidth() || y >= getHeight()) {
            return null;
        }
        double sx = x / scale;
        double sy = y / scale;
        for (int i = 0; i < shopCardRects.length; i++) {
            if (shopCardRects[i].contains(sx, sy)) {
                return Shop.Upgrade.values()[i];
            }
        }
        return null;
    }

    // Returns the index (0-2) of the shop upgrade card under the given panel
    // pixel coordinates, or -1 if none. Used for hover/press tracking.
    private int shopCardIndexAt(int x, int y) {
        if (x < 0 || y < 0 || x >= getWidth() || y >= getHeight()) {
            return -1;
        }
        double sx = x / scale;
        double sy = y / scale;
        for (int i = 0; i < shopCardRects.length; i++) {
            if (shopCardRects[i].contains(sx, sy)) {
                return i;
            }
        }
        return -1;
    }

    // Returns the index (into overlayButtons) of the overlay action button
    // under the given panel pixel coordinates, or -1 if none.
    private int overlayButtonIndexAt(int x, int y) {
        if (x < 0 || y < 0 || x >= getWidth() || y >= getHeight()) {
            return -1;
        }
        double sx = x / scale;
        double sy = y / scale;
        for (int i = 0; i < overlayButtons.size(); i++) {
            if (overlayButtons.get(i).rect.contains(sx, sy)) {
                return i;
            }
        }
        return -1;
    }

    // Draws one ocean-themed overlay action button centered horizontally at
    // {@code cx} with its top at {@code y}. The button is added to the current
    // overlayButtons list so the mouse listener can hit-test it.
    private void drawOverlayButton(Graphics2D g2d, int cx, int y,
                                   String label, Runnable action) {
        int x = cx - OVERLAY_BUTTON_W / 2;
        java.awt.Rectangle rect = new java.awt.Rectangle(x, y, OVERLAY_BUTTON_W, OVERLAY_BUTTON_H);
        int idx = overlayButtons.size();
        overlayButtons.add(new OverlayButton(rect, label, action));
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        boolean hovered = (hoveredButtonIndex == idx);
        boolean pressed = (pressedButtonIndex == idx);
        // Sunk offset when pressed; slight lift when hovered.
        int dy = pressed ? 3 : (hovered ? -1 : 0);
        int by = y + dy;
        RoundRectangle2D btn = new RoundRectangle2D.Float(
                x, by, OVERLAY_BUTTON_W, OVERLAY_BUTTON_H, 22, 22);
        // Pressed: darker gradient. Hovered: brighter gradient.
        Color top = pressed ? new Color(0x0a, 0x45, 0x5e)
                : (hovered ? new Color(0x25, 0xa5, 0xd0) : OVERLAY_BUTTON_BG_TOP);
        Color bottom = pressed ? new Color(0x06, 0x2e, 0x40)
                : (hovered ? new Color(0x14, 0x72, 0x94) : OVERLAY_BUTTON_BG_BOTTOM);
        g2d.setPaint(new GradientPaint(
                x, by, top, x, by + OVERLAY_BUTTON_H, bottom));
        g2d.fill(btn);
        // Border: bright glow when hovered, white flash when pressed.
        g2d.setColor(pressed ? Color.WHITE
                : (hovered ? new Color(0xc8, 0xff, 0xff, 255) : OVERLAY_BUTTON_BORDER));
        g2d.setStroke(new BasicStroke(pressed ? 3.5f : (hovered ? 3f : 2.5f)));
        g2d.draw(btn);
        g2d.setColor(OVERLAY_BUTTON_TEXT);
        g2d.setFont(new Font(ARIMO_BOLD_FAMILY, Font.BOLD, 22));
        FontMetrics fm = g2d.getFontMetrics();
        int tx = x + (OVERLAY_BUTTON_W - fm.stringWidth(label)) / 2;
        int ty = by + (OVERLAY_BUTTON_H + fm.getAscent() - fm.getDescent()) / 2;
        g2d.drawString(label, tx, ty);
    }

    // Handles a mouse click in the panel: maps it to design pixels and checks
    // the current overlayButtons list. Returns true if a button was hit and its
    // action fired, so the caller can consume the event.
    private boolean handleOverlayClick(int x, int y) {
        if (x < 0 || y < 0 || x >= getWidth() || y >= getHeight()) {
            return false;
        }
        double sx = x / scale;
        double sy = y / scale;
        for (OverlayButton btn : overlayButtons) {
            if (btn.rect.contains(sx, sy)) {
                btn.action.run();
                return true;
            }
        }
        return false;
    }

    // Removes any coral or rock whose drawn box pokes past {@code rightEdge} (the
    // barrier line) from the reef, so the portal water beyond it stays empty, and
    // clears the solid pixels those sprites stamped into the collision map. The
    // map does not extend past rightEdge, so a clearRect to the map's width is
    // enough to wipe the band.
    private void trimReefPastBarrier(CollisionMap map, int rightEdge, int height) {
        java.util.List<Coral> corals = reef.getCorals();
        java.util.List<Rock> rocks = reef.getRocks();
        boolean removed = false;
        for (Coral c : new java.util.ArrayList<>(corals)) {
            if (c.getX() + c.getDrawnWidth() > rightEdge) {
                corals.remove(c);
                removed = true;
            }
        }
        for (Rock r : new java.util.ArrayList<>(rocks)) {
            if (r.getX() + r.getDrawnWidth() > rightEdge) {
                rocks.remove(r);
                removed = true;
            }
        }
        if (removed) {
            map.clearRect(rightEdge, 0, map.getWidth() - rightEdge, height);
        }
    }

    // Builds the collectible seashells from the level's shell-placement table.
    // Every listed coordinate is guaranteed to spawn, so the level's shell count
    // always matches the number of entries in the table (this is what makes the
    // "N/total" line on the level-complete screen exact). A shell is never left
    // sitting inside solid artwork: if a coordinate's ink box overlaps a rock,
    // coral or the barrier, the shell is nudged outward (searching in expanding
    // rings around the requested spot) to the nearest patch of open water that
    // still fits inside the level. Because the nudge is small, the authored
    // coordinates remain the values you edit by hand to reposition a shell; a
    // shell whose coordinate is already in open water is placed exactly there.
    // Rebuilt with the world (on start / restart), so every shell reappears for a
    // new run.
    private void buildSeashells() {
        seashells.clear();
        CollisionMap map = reef.getCollisionMap();
        // Maximum distance (design px) to search outward for open water before we
        // give up and just keep the requested spot. Comfortably larger than a
        // single coral/rock so a hand-placed shell almost always finds a nearby gap.
        final int maxNudge = 320;
        int placed = 0;
        for (int[] p : cfg.shells) {
            // Shells already collected on a previous attempt of this level stay
            // collected: they are skipped so they do not respawn on a restart.
            if (placed < shellsCollectedThisLevel) {
                placed++;
                continue;
            }
            int col = p[2];
            int row = p[3];
            // Build a probe shell at the requested position to learn its tight ink
            // box (offset within the 16x16 frame, and its size). These offsets are
            // fixed for a given (col,row,scale), so we can reuse them for nudging.
            Seashell probe = new Seashell(SEASHELL_SHEET, col, row, p[0], p[1], SHELL_SCALE);
            double[] hb = probe.getHitbox();
            double inkOffX = hb[0] - p[0]; // ink box left, relative to frame top-left
            double inkOffY = hb[1] - p[1]; // ink box top, relative to frame top-left
            double inkW = hb[2];
            double inkH = hb[3];

            // Find the closest frame top-left whose ink box is fully in open water.
            int[] spot = findOpenShellSpot(map, p[0], p[1],
                    inkOffX, inkOffY, inkW, inkH, maxNudge);
            Seashell shell = new Seashell(SEASHELL_SHEET, col, row,
                    spot[0], spot[1], SHELL_SCALE);
            seashells.add(shell);
        }
        // The level's shell denominator is the number of shells configured for it
        // (10 / 15 / 25), NOT the count that physically spawned this time. On a
        // restart the already-collected shells are skipped above, so seashells.size()
        // would shrink and the totals would drift. Anchoring to cfg.shells.length
        // keeps every level's "out of" value fixed no matter how many were collected.
        shellsTotal = cfg.shells.length;
    }

    // Searches outward from (startX, startY) for the nearest frame top-left
    // position at which a shell's ink box (offset inkOffX/inkOffY, size inkW x inkH,
    // relative to the frame top-left) is clear of all solid artwork and fully
    // inside the level. Ring radii step by SHELL_NUDGE_STEP px up to maxNudge; the
    // exact start position is tested first so an already-clear shell is not moved.
    // Returns {x, y} for the chosen frame top-left. If nothing clear is found
    // within maxNudge, the original requested position is returned unchanged.
    private int[] findOpenShellSpot(CollisionMap map, int startX, int startY,
                                    double inkOffX, double inkOffY,
                                    double inkW, double inkH, int maxNudge) {
        final int step = SHELL_NUDGE_STEP;
        if (isShellSpotOpen(map, startX, startY, inkOffX, inkOffY, inkW, inkH)) {
            return new int[]{startX, startY};
        }
        // Expanding square rings of candidate offsets around the start point.
        for (int radius = step; radius <= maxNudge; radius += step) {
            for (int dx = -radius; dx <= radius; dx += step) {
                for (int dy = -radius; dy <= radius; dy += step) {
                    // Only test cells on this ring's perimeter (skip interior,
                    // which was covered by smaller radii).
                    if (Math.abs(dx) != radius && Math.abs(dy) != radius) {
                        continue;
                    }
                    int cx = startX + dx;
                    int cy = startY + dy;
                    if (isShellSpotOpen(map, cx, cy, inkOffX, inkOffY, inkW, inkH)) {
                        return new int[]{cx, cy};
                    }
                }
            }
        }
        return new int[]{startX, startY};
    }

    // True when a shell placed with its frame top-left at (fx, fy) has its ink box
    // fully inside the level and overlapping no solid reef/rock/barrier pixels.
    private boolean isShellSpotOpen(CollisionMap map, int fx, int fy,
                                    double inkOffX, double inkOffY,
                                    double inkW, double inkH) {
        double left = fx + inkOffX;
        double top = fy + inkOffY;
        // Keep the whole ink box inside the horizontal span the reef/barrier
        // occupies and inside the vertical play area.
        if (left < 0 || top < 0 || left + inkW > levelWidth || top + inkH > DESIGN_HEIGHT) {
            return false;
        }
        return !map.isAreaSolid(left, top, inkW, inkH);
    }

    // Each tick, check the (non-invincible-gated) turtle hitbox against every
    // remaining seashell. On overlap: collect it, remove its sprite from the
    // scenery, and raise the score. Deliberately NOT gated by i-frames, so
    // pickups always register. Uses an Iterator so no list copy is made.
    private void checkShellPickup() {
        if (seashells.isEmpty()) {
            return;
        }
        double px = playerMovement.getHitboxX();
        double py = playerMovement.getHitboxY();
        double pw = playerMovement.getHitboxWidth();
        double ph = playerMovement.getHitboxHeight();
        Iterator<Seashell> it = seashells.iterator();
        while (it.hasNext()) {
            Seashell shell = it.next();
            double[] hb = shell.getHitbox(); // {x, y, w, h} in world px
            boolean overlap = px < hb[0] + hb[2] && px + pw > hb[0]
                    && py < hb[1] + hb[3] && py + ph > hb[1];
            if (overlap) {
                shell.collect();
                shells += SHELL_POINTS;
                shop.addShells(1); // shells are the shop currency and carry across levels
                shellsCollectedThisLevel++; // stays collected even if the turtle dies
                it.remove();
                scenery.remove(shell);
            }
        }
    }

    // Draws the top-left HUD: a single translucent back panel behind the health
    // hearts, the current level counter ("Level N") and the shell counter (a
    // small seashell icon from the sprite sheet followed by the number of shells
    // the turtle is carrying). All content is centered within the panel.
    private void drawHud(Graphics2D g2d) {
        final int pad = 12;
        final int gap = 24; // spacing between the three HUD groups
        final int panelPadX = 12;
        final int panelPadY = 8;
        // --- Measure each group ---
        // Hearts: maxHealth icons of HEART_SIZE with pad spacing.
        int heartsW = maxHealth * HEART_SIZE + (maxHealth - 1) * pad;
        // Level text.
        g2d.setFont(LEVEL_FONT);
        FontMetrics levelFm = g2d.getFontMetrics();
        String levelText = "Level " + currentLevel;
        int levelW = levelFm.stringWidth(levelText);
        // Shell: icon + small gap + number.
        g2d.setFont(SCORE_FONT);
        FontMetrics shellFm = g2d.getFontMetrics();
        String shellNum = String.valueOf(shells);
        int shellNumW = shellFm.stringWidth(shellNum);
        int shellGap = 6;
        int shellW = HUD_ICON_SIZE + shellGap + shellNumW;
        // Total content width and panel size.
        int contentW = heartsW + gap + levelW + gap + shellW;
        int panelW = contentW + 2 * panelPadX;
        int panelH = HEART_SIZE + 2 * panelPadY;
        int panelLeft = 16;
        int panelTop = 12;
        int contentX = panelLeft + panelPadX;
        int contentY = panelTop + panelPadY;
        // Vertical center of the panel content area, used to center every element.
        int centerY = panelTop + panelH / 2;
        // --- Draw the translucent back panel ---
        g2d.setColor(HUD_BACK_COLOR);
        g2d.fillRoundRect(panelLeft, panelTop, panelW, panelH, 14, 14);
        // --- Hearts ---
        int heartY = centerY - HEART_SIZE / 2;
        for (int i = 0; i < maxHealth; i++) {
            int hx = contentX + i * (HEART_SIZE + pad);
            boolean full = i < health;
            g2d.setColor(full ? HEART_FULL_COLOR : HEART_EMPTY_COLOR);
            drawHeart(g2d, hx, heartY);
        }
        // --- Level counter (baseline centered on the panel) ---
        int levelX = contentX + heartsW + gap;
        int levelBaseline = centerY + levelFm.getAscent() / 2 - levelFm.getDescent() / 2;
        g2d.setFont(LEVEL_FONT);
        g2d.setColor(Color.WHITE);
        g2d.drawString(levelText, levelX, levelBaseline);
        // --- Shell counter (icon + count, both centered on the panel) ---
        int shellIconX = levelX + levelW + gap;
        int shellIconY = centerY - HUD_ICON_SIZE / 2;
        g2d.drawImage(shellIcon, shellIconX, shellIconY, null);
        int shellNumX = shellIconX + HUD_ICON_SIZE + shellGap;
        int shellBaseline = centerY + shellFm.getAscent() / 2 - shellFm.getDescent() / 2;
        g2d.setFont(SCORE_FONT);
        g2d.drawString(shellNum, shellNumX, shellBaseline);
    }

    // Builds the heart silhouette once, at the origin: two lobes plus a point,
    // unioned into one shape so a thin black outline traces only the silhouette
    // (no lines cross the interior where the parts overlap).
    private static Shape createHeart(int size) {
        double r = size / 4.0;
        double w = size / 2.0;
        java.awt.geom.Area heart = new java.awt.geom.Area(
                new java.awt.geom.Ellipse2D.Double(0, 0, 2 * r, 2 * r));
        heart.add(new java.awt.geom.Area(
                new java.awt.geom.Ellipse2D.Double(w, 0, 2 * r, 2 * r)));
        java.awt.geom.Path2D.Double point = new java.awt.geom.Path2D.Double();
        point.moveTo(0, r);
        point.lineTo(size, r);
        point.lineTo(size / 2.0, size);
        point.closePath();
        heart.add(new java.awt.geom.Area(point));
        return heart;
    }

    // Fills and outlines the cached heart shape at (x, y). The fill colour is
    // chosen by drawHealth.
    private void drawHeart(Graphics2D g2d, int x, int y) {
        Stroke previousStroke = g2d.getStroke();
        g2d.translate(x, y);
        g2d.fill(HEART_SHAPE);
        g2d.setColor(Color.BLACK);
        g2d.setStroke(HEART_STROKE);
        g2d.draw(HEART_SHAPE);
        g2d.setStroke(previousStroke);
        g2d.translate(-x, -y);
    }

    // Draws the shop upgrade icon as a Graphics2D vector shape, centered on the
    // baseline point (cx, y). index 0 = lightning bolt (swim speed), 1 = heart
    // (max health), 2 = crossed swords (invincibility). Drawn in white with a thin
    // dark outline so it reads on the card's gradient, matching the heart HUD style.
    // Replaces the old emoji glyph, which required an emoji-capable font and
    // rendered as missing-glyph boxes on platforms without one.
    private void drawShopIcon(Graphics2D g2d, int index, int cx, int y) {
        final int size = 40; // icon bounding box in design px
        final int left = cx - size / 2;
        final int top = y - size; // y is the baseline the old drawString used
        java.awt.geom.AffineTransform savedTransform = g2d.getTransform();
        g2d.translate(left, top);
        g2d.setColor(Color.WHITE);
        g2d.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        switch (index) {
            case 0 -> { // Lightning bolt
                java.awt.geom.Path2D bolt = new java.awt.geom.Path2D.Double();
                bolt.moveTo(size * 0.55, 0);
                bolt.lineTo(size * 0.15, size * 0.55);
                bolt.lineTo(size * 0.45, size * 0.55);
                bolt.lineTo(size * 0.30, size);
                bolt.lineTo(size * 0.85, size * 0.40);
                bolt.lineTo(size * 0.52, size * 0.40);
                bolt.closePath();
                g2d.fill(bolt);
                g2d.setColor(Color.BLACK);
                g2d.draw(bolt);
            }
            case 1 -> { // Heart (reuse the cached HUD heart shape, scaled up)
                double s = (double) size / HEART_SIZE;
                java.awt.geom.AffineTransform heartTransform = g2d.getTransform();
                heartTransform.scale(s, s);
                g2d.setTransform(heartTransform);
                g2d.setColor(Color.WHITE);
                g2d.fill(HEART_SHAPE);
                g2d.setColor(Color.BLACK);
                g2d.setStroke(HEART_STROKE);
                g2d.draw(HEART_SHAPE);
                g2d.setTransform(savedTransform);
                g2d.translate(left, top);
            }
            default -> { // Crossed swords (two diagonal blades + hilts)
                java.awt.geom.Path2D swords = new java.awt.geom.Path2D.Double();
                // Blade 1: top-left to bottom-right
                swords.moveTo(size * 0.10, size * 0.10);
                swords.lineTo(size * 0.90, size * 0.90);
                // Blade 2: top-right to bottom-left
                swords.moveTo(size * 0.90, size * 0.10);
                swords.lineTo(size * 0.10, size * 0.90);
                g2d.setColor(Color.WHITE);
                g2d.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2d.draw(swords);
                // Small hilt crossguards near each blade's lower end.
                java.awt.geom.Path2D hilts = new java.awt.geom.Path2D.Double();
                hilts.moveTo(size * 0.72, size * 0.82);
                hilts.lineTo(size * 0.88, size * 0.98);
                hilts.moveTo(size * 0.28, size * 0.82);
                hilts.lineTo(size * 0.12, size * 0.98);
                g2d.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2d.draw(hilts);
            }
        }
        g2d.setTransform(savedTransform);
    }

}






