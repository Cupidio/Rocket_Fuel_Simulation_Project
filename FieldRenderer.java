import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Locale;
import javax.imageio.ImageIO;

public class FieldRenderer {

    private static final int PIXELS_PER_AXIAL_CELL  = 4;
    private static final int PIXELS_PER_RADIAL_CELL = 3;
    private static final int TITLE_HEIGHT = 24;

    private final Grid grid;
    private final CFDState state;

    public FieldRenderer(Grid grid, CFDState state) {
        this.grid  = grid;
        this.state = state;
    }

    public void save(double[] field, String title, String fileName) throws IOException {
        int axialCount  = grid.getAxialCellCount();
        int radialCount = grid.getRadialCellCount();

        double low = Double.MAX_VALUE, high = -Double.MAX_VALUE;
        for (int cell = 0; cell < grid.getTotalCellCount() - radialCount; cell++) {
            if (state.isGas(cell)) {
                low  = Math.min(low, field[cell]);
                high = Math.max(high, field[cell]);
            }
        }
        if (high - low < 1e-9) {
            high = low + 1;
        }

        int width  = axialCount * PIXELS_PER_AXIAL_CELL;
        int height = 2 * radialCount * PIXELS_PER_RADIAL_CELL;
        BufferedImage image = new BufferedImage(width, height + TITLE_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, width, TITLE_HEIGHT);
        graphics.setColor(Color.BLACK);
        graphics.drawString(String.format(Locale.US, "%s   [%.0f to %.0f]", title, low, high), 6, 16);

        for (int i = 0; i < axialCount; i++) {
            for (int j = 0; j < radialCount; j++) {
                int cell = grid.cellIndex(i, j);
                if (state.isGas(cell)) {
                    graphics.setColor(jetColor((field[cell] - low) / (high - low)));
                } else {
                    int shade = 90 + (int) (70 * state.propellantFraction[cell]);
                    graphics.setColor(new Color(shade, shade * 2 / 3, shade / 3));
                }
                int x = i * PIXELS_PER_AXIAL_CELL;
                int yAbove = TITLE_HEIGHT + (radialCount - 1 - j) * PIXELS_PER_RADIAL_CELL;
                int yBelow = TITLE_HEIGHT + (radialCount + j) * PIXELS_PER_RADIAL_CELL;
                graphics.fillRect(x, yAbove, PIXELS_PER_AXIAL_CELL, PIXELS_PER_RADIAL_CELL);
                graphics.fillRect(x, yBelow, PIXELS_PER_AXIAL_CELL, PIXELS_PER_RADIAL_CELL);
            }
        }
        graphics.dispose();
        ImageIO.write(image, "png", new File(fileName));
    }

    private Color jetColor(double t) {
        t = clamp(t);
        int red   = (int) (255 * clamp(1.5 - Math.abs(4 * t - 3)));
        int green = (int) (255 * clamp(1.5 - Math.abs(4 * t - 2)));
        int blue  = (int) (255 * clamp(1.5 - Math.abs(4 * t - 1)));
        return new Color(red, green, blue);
    }

    private double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }
}
