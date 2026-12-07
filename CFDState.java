import java.util.Arrays;

public class CFDState {

    public final double[] density; // [kg/m^3]
    public final double[] axialMomentum; // [kg/m^2/sec.]
    public final double[] radialMomentum; // [kg/m^2/sec.]
    public final double[] totalEnergy; // [J/m^3]

    public final double[] propellantFraction;

    public final double[] pressure; // [Pa]
    public final double[] axialVelocity; // [m/sec.]
    public final double[] radialVelocity; // [m/sec.]

    public double propellantVolume; // [m^3]
    public final double initialPropellantVolume; // [m^3]
    public final int id;

    public CFDState(int id, Grid grid, Propellant propellant, double ambientPressure, double ambientTemperature) {
        this.id = id;
        int cellCount = grid.getTotalCellCount();
        density = new double[cellCount];
        axialMomentum = new double[cellCount];
        radialMomentum = new double[cellCount];
        totalEnergy = new double[cellCount];
        propellantFraction = new double[cellCount];
        pressure = new double[cellCount];
        axialVelocity = new double[cellCount];
        radialVelocity = new double[cellCount];

        double ambientDensity = propellant.gasDensity(ambientPressure, ambientTemperature);
        Arrays.fill(density, ambientDensity);
        Arrays.fill(totalEnergy, propellant.totalEnergy(ambientDensity, 0, 0, ambientPressure));
        Arrays.fill(pressure, ambientPressure);

        double volume = 0;
        for (int segment = 0; segment < grid.getNumSegments(); segment++) {
            int firstAxialIndex = grid.segmentStartIndex(segment);
            for (int i = firstAxialIndex; i < firstAxialIndex + grid.getSegmentCellCount(); i++) {
                for (int j = grid.getCoreCellIndex(); j < grid.getRadialCellCount(); j++) {
                    propellantFraction[grid.cellIndex(i, j)] = 1.0;
                    volume += grid.getCellVolume(j);
                }
            }
        }
        initialPropellantVolume = volume;
        propellantVolume = volume;
    }

    public boolean isGas(int cell) {
        return propellantFraction[cell] <= 0;
    }

    public double getDepletion() {
        return 1.0 - propellantVolume / initialPropellantVolume;
    }

    // C: Added getters just to get the CFD State to the Database file
    public int getId() {
        return id;
    }

    public double getPropellantVolume() {
        return propellantVolume;
    }

    public double getInitialPropellantVolume() {
        return initialPropellantVolume;
    }

    public double[] getPressue() {
        return pressure;
    }

    public double[] getDensity() {
        return density;
    }

}
