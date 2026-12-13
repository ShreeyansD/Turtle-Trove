import javax.swing.*;
import java.awt.*;

/**
 * Main class
 * Creates the SwingUtilities invoke later
 * Initializes the GamePanel object and adds sprites
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

public class Main {

    // Main method for the program
    public static void main(String[] args) {
        // Run the GUI
        createGUI();
    }

    /*
     * Declares the invokeLater()
     * Sets up the JFrame and GamePanel
     * Adds sprites to the GamePanel
     */
    private static void createGUI() {
        SwingUtilities.invokeLater(() -> {
            // Initialize JFrame
            JFrame frame = new JFrame("Turtle Trove");

            // Initialize GamePanel to be a dark green
            GamePanel panel = new GamePanel(Color.decode("#2f7a30"));

            // The turtle sprite is driven by the panel's arrow-key movement
            // state: it plays "walk" while a key is held and "idle" when not.
            AnimatedSprite turtle = new AnimatedSprite(panel.getPlayerMovement(), "idle")
                    .addAnimation("idle", "turtle_idle.png", 6)
                    .addAnimation("walk", "turtle_walk.png", 8)
                    // Played briefly when the turtle takes a hit (2 frames, 96x48)
                    .addAnimation("hurt", "turtle_hurt.png", 8);
            // addPlayer stores the sprite so GamePanel can drive the hurt
            // animation and i-frames on contact damage.
            panel.addPlayer(turtle);

            // Shrink the collision box to the turtle's visible body instead of
            // the whole 144 px frame. 2 source px of slack keeps the box just
            // inside the shell so it never looks like a hit through nothing.
            turtle.applyAlphaHitbox(-2);

            // Set up the frame parameters and make visible
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(800, 600);
            frame.setLocationRelativeTo(null);
            frame.add(panel);
            frame.setVisible(true);
            frame.setExtendedState(JFrame.MAXIMIZED_BOTH);

        });
    }
}

