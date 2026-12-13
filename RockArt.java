import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * RockArt class
 * One decoded rock PNG together with the opacity data of its visible artwork,
 * mirroring {@link CoralArt} for the level-1 rocks (rock_1.png, rock_2.png).
 * The image is read once and shared by every Rock placed in the level, so
 * rebuilding after a resize costs no extra disk access.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
class RockArt {

    /** Alpha above this counts as drawn artwork. */
    static final int ALPHA_THRESHOLD = 128;

    /** The rock files used in level 1, in order: rock_1.png, rock_2.png. */
    static final int ROCK_COUNT = 2;

    private final String filename;
    private final BufferedImage image;
    private final int sourceX;
    private final int sourceY;
    private final AlphaMask inkMask;

    private RockArt(String filename, BufferedImage image, int sourceX, int sourceY,
                    AlphaMask inkMask) {
        this.filename = filename;
        this.image = image;
        this.sourceX = sourceX;
        this.sourceY = sourceY;
        this.inkMask = inkMask;
    }

    /**
     * Reads a rock PNG and works out the bounds of its visible pixels.
     *
     * @param filename path to the PNG
     * @return the loaded artwork, or a blank placeholder if the file is missing
     */
    static RockArt load(String filename) {
        BufferedImage loaded;
        try {
            loaded = ImageIO.read(new File(filename));
        } catch (IOException e) {
            loaded = null;
            System.err.println("Could not read " + filename);
            e.printStackTrace();
        }
        if (loaded == null) {
            loaded = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        }

        AlphaMask full = newMask(loaded, 0, 0, loaded.getWidth(), loaded.getHeight());
        AlphaMask cropped = newMask(loaded, full.getInkMinX(), full.getInkMinY(),
                full.getInkWidth(), full.getInkHeight());
        return new RockArt(filename, loaded, full.getInkMinX(), full.getInkMinY(), cropped);
    }

    private static AlphaMask newMask(BufferedImage img, int sx, int sy, int w, int h) {
        int[] pixels = img.getRGB(sx, sy, w, h, null, 0, w);
        return new AlphaMask(w, h, pixels, ALPHA_THRESHOLD);
    }

    /**
     * Loads both rock files, rock_1.png then rock_2.png.
     *
     * @return the loaded artwork list
     */
    static List<RockArt> loadAll() {
        List<RockArt> arts = new ArrayList<>();
        for (int i = 1; i <= ROCK_COUNT; i++) {
            arts.add(load("rock_" + i + ".png"));
        }
        return arts;
    }

    BufferedImage getImage() {
        return image;
    }

    AlphaMask getInkMask() {
        return inkMask;
    }

    int getInkWidth() {
        return inkMask.getWidth();
    }

    int getInkHeight() {
        return inkMask.getHeight();
    }

    int getSourceX() {
        return sourceX;
    }

    int getSourceY() {
        return sourceY;
    }

    /** Ink width of every artwork in the list, for feeding RockLayout. */
    static int[] inkWidths(List<RockArt> arts) {
        int[] widths = new int[arts.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = arts.get(i).getInkWidth();
        }
        return widths;
    }

    /** Ink height of every artwork in the list, for feeding RockLayout. */
    static int[] inkHeights(List<RockArt> arts) {
        int[] heights = new int[arts.size()];
        for (int i = 0; i < heights.length; i++) {
            heights[i] = arts.get(i).getInkHeight();
        }
        return heights;
    }

    String getFilename() {
        return filename;
    }
}
