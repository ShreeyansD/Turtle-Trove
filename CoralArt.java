import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * CoralArt class
 * One decoded coral PNG together with the opacity data of its visible artwork.
 * The image is read and analysed once and then shared by every Coral placed in
 * the reef, so rebuilding the layout after a window resize does not touch the
 * disk again.
 *
 * @author Shreeyans Dodda
 * @version December 6, 2025
 */
class CoralArt {

    /** Alpha above this counts as drawn artwork. */
    static final int ALPHA_THRESHOLD = 128;

    private final String filename;
    private final BufferedImage image;
    // Where the visible artwork starts inside the PNG
    private final int sourceX;
    private final int sourceY;
    // Opacity data cropped to the visible artwork, in source pixels
    private final AlphaMask inkMask;

    private CoralArt(String filename, BufferedImage image, int sourceX, int sourceY,
                     AlphaMask inkMask) {
        this.filename = filename;
        this.image = image;
        this.sourceX = sourceX;
        this.sourceY = sourceY;
        this.inkMask = inkMask;
    }

    /**
     * Reads a coral PNG and works out the bounds of its visible pixels.
     *
     * @param filename path to the PNG
     * @return the loaded artwork, or a blank placeholder if the file is missing
     */
    static CoralArt load(String filename) {
        BufferedImage loaded;
        try {
            loaded = ImageIO.read(new File(filename));
        } catch (IOException e) {
            loaded = null;
            System.err.println("Could not read " + filename);
            e.printStackTrace();
        }
        if (loaded == null) {
            // Placeholder keeps the reef (and the game loop) alive on a bad file
            loaded = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        }

        AlphaMask full = newMask(loaded, 0, 0, loaded.getWidth(), loaded.getHeight());
        AlphaMask cropped = newMask(loaded, full.getInkMinX(), full.getInkMinY(),
                full.getInkWidth(), full.getInkHeight());
        return new CoralArt(filename, loaded, full.getInkMinX(), full.getInkMinY(), cropped);
    }

    // Builds an opacity mask for a rectangular region of an image
    private static AlphaMask newMask(BufferedImage img, int sx, int sy, int w, int h) {
        int[] pixels = img.getRGB(sx, sy, w, h, null, 0, w);
        return new AlphaMask(w, h, pixels, ALPHA_THRESHOLD);
    }

    /**
     * Loads every coral used by the reef, in the order coral_1.png,
     * coral_2.png, and so on.
     *
     * @param count how many coral files to load
     * @return the loaded artwork list
     */
    static List<CoralArt> loadAll(int count) {
        List<CoralArt> arts = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            arts.add(load("coral_" + i + ".png"));
        }
        return arts;
    }

    /** The decoded PNG. */
    BufferedImage getImage() {
        return image;
    }

    /** Opacity data for the visible artwork, cropped, in source pixels. */
    AlphaMask getInkMask() {
        return inkMask;
    }

    /** Width of the visible artwork in source pixels. */
    int getInkWidth() {
        return inkMask.getWidth();
    }

    /** Height of the visible artwork in source pixels. */
    int getInkHeight() {
        return inkMask.getHeight();
    }

    /** World x of the first drawn pixel inside the PNG. */
    int getSourceX() {
        return sourceX;
    }

    /** World y of the first drawn pixel inside the PNG. */
    int getSourceY() {
        return sourceY;
    }

    /** Ink width of every artwork in the list, for feeding ReefLayout. */
    static int[] inkWidths(List<CoralArt> arts) {
        int[] widths = new int[arts.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = arts.get(i).getInkWidth();
        }
        return widths;
    }

    /** Ink height of every artwork in the list, for feeding ReefLayout. */
    static int[] inkHeights(List<CoralArt> arts) {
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
