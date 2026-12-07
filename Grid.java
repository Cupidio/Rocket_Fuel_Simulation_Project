public class Grid {

    private final double axialCellSize; // [m]
    private final double radialCellSize; // [m]

    private final int radialCellCount;
    private final int axialCellCount;
    private final int coreCellIndex;
    private final int throatCellCount;
    private final int segmentCellCount;
    private final int segmentSeparationCellCount;
    private final int headSeparationCellCount;
    private final int numSegments;

    private final double gridThroatArea; // [m^2]

    private final double[] axialFaceArea;
    private final double[] cellVolume;
    private final double[] radialFaceArea;

    public Grid(MotorGeometry geometry, Nozzle nozzle, double axialCellSize, double radialCellSize) {
        this.axialCellSize = InputCheck.requirePositive("Axial cell size", axialCellSize);
        this.radialCellSize = InputCheck.requirePositive("Radial cell size", radialCellSize);

        radialCellCount = InputCheck.requirePositive("Cells across the case radius",
                gridTransform(geometry.getCaseRadius(), radialCellSize));
        coreCellIndex = InputCheck.requirePositive("Cells across the core radius",
                gridTransform(geometry.getCoreRadius(), radialCellSize));
        throatCellCount = InputCheck.requirePositive("Cells across the throat radius",
                gridTransform(nozzle.getThroatRadius(), radialCellSize));
        segmentCellCount = InputCheck.requirePositive("Cells along a segment",
                gridTransform(geometry.getSegmentLen(), axialCellSize));
        segmentSeparationCellCount = gridTransform(geometry.getSegmentSeparation(), axialCellSize);
        headSeparationCellCount = gridTransform(geometry.getHeadSeparation(), axialCellSize);
        int aftSeparationCellCount = gridTransform(geometry.getAftSeparation(), axialCellSize);
        numSegments = geometry.getNumSegments();

        axialCellCount = headSeparationCellCount
                + numSegments * segmentCellCount
                + (numSegments - 1) * segmentSeparationCellCount
                + aftSeparationCellCount;

        gridThroatArea = Math.PI * Math.pow(throatCellCount * radialCellSize, 2);

        axialFaceArea = new double[radialCellCount];
        cellVolume = new double[radialCellCount];
        radialFaceArea = new double[radialCellCount + 1];
        for (int j = 0; j < radialCellCount; j++) {
            double innerRadius = j * radialCellSize;
            double outerRadius = (j + 1) * radialCellSize;
            axialFaceArea[j] = Math.PI * (outerRadius * outerRadius - innerRadius * innerRadius);
            cellVolume[j] = axialFaceArea[j] * axialCellSize;
        }
        for (int j = 0; j <= radialCellCount; j++) {
            radialFaceArea[j] = 2 * Math.PI * (j * radialCellSize) * axialCellSize;
        }
    }

    public static int gridTransform(double measurement, double dimCellSize) {
        return (int) Math.round(measurement / dimCellSize);
    }

    public int cellIndex(int axialIndex, int radialIndex) {
        return axialIndex * radialCellCount + radialIndex;
    }

    public boolean isInside(int axialIndex, int radialIndex) {
        return axialIndex >= 0 && axialIndex < axialCellCount && radialIndex >= 0 && radialIndex < radialCellCount;
    }

    public int segmentStartIndex(int segment) {
        return headSeparationCellCount + segment * (segmentCellCount + segmentSeparationCellCount);
    }

    public double getAxialFaceArea(int j) {
        return axialFaceArea[j];
    }

    public double getCellVolume(int j) {
        return cellVolume[j];
    }

    public double getRadialFaceArea(int j) {
        return radialFaceArea[j];
    }

    public double getAxialCellSize() {
        return axialCellSize;
    }

    public double getRadialCellSize() {
        return radialCellSize;
    }

    public int getRadialCellCount() {
        return radialCellCount;
    }

    public int getAxialCellCount() {
        return axialCellCount;
    }

    public int getTotalCellCount() {
        return axialCellCount * radialCellCount;
    }

    public int getCoreCellIndex() {
        return coreCellIndex;
    }

    public int getThroatCellCount() {
        return throatCellCount;
    }

    public int getSegmentCellCount() {
        return segmentCellCount;
    }

    public int getNumSegments() {
        return numSegments;
    }

    public double getGridThroatArea() {
        return gridThroatArea;
    }
}
