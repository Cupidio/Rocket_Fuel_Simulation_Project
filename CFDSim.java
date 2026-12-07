
/*
 * References:
 *   [Sutton]   G. P. Sutton and O. Biblarz, Rocket Propulsion Elements, 9th ed., Wiley, 2017.
 *   [Anderson] J. D. Anderson, Modern Compressible Flow, 3rd ed., McGraw-Hill, 2003.
 *   [Toro]     E. F. Toro, Riemann Solvers and Numerical Methods for Fluid Dynamics, 3rd ed., Springer, 2009.
 *   [Toro94]   E. F. Toro, M. Spruce and W. Speares, "Restoration of the contact surface in the
 *              HLL-Riemann solver", Shock Waves 4 (1994) 25-34.
 *   [Davis]    S. F. Davis, "Simplified second-order Godunov-type methods",
 *              SIAM J. Sci. Stat. Comput. 9 (1988) 445-473.
 *   [LeVeque]  R. J. LeVeque, Finite Volume Methods for Hyperbolic Problems, Cambridge Univ. Press, 2002.
 *   [CFL]      R. Courant, K. Friedrichs and H. Lewy, Math. Annalen 100 (1928) 32-74.
 */
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Locale;

public class CFDSim {

    private static final double STARTUP_DURATION = 0.03; // [sec.]
    private static final double BURNOUT_DEPLETION = 0.999;
    private static final String CSV_HEADER = "Burn Time [s], Max Pressure [kPa], Min Temperature [K], "
            + "Max Temperature [K], Net Mass Flow [kg/s], Thrust [N], Burn Area [m^2]";

    private final Propellant propellant;
    private final Nozzle nozzle;
    private final double ambientPressure;
    private final double reportInterval; // [sec.]
    private final double timeAcceleration;
    private final Grid grid;
    private final CFDState state;
    private final ChamberSolver solver;
    private final FieldRenderer renderer;

    private double massExhaustedAtLastReport;

    public CFDSim(Propellant propellant, Nozzle nozzle, MotorGeometry geometry, double altitude,
            double axialCellSize, double radialCellSize, double reportInterval, double timeAcceleration) {
        if (!propellant.isComplete()) {
            throw new IllegalArgumentException("Propellant is missing one or more values");
        }
        if (nozzle.getExitArea() <= nozzle.getThroatArea()) {
            throw new IllegalArgumentException("Nozzle exit area must be larger than throat area");
        }
        if (nozzle.getThroatRadius() >= geometry.getCaseRadius()) {
            throw new IllegalArgumentException("Throat radius must be smaller than case radius");
        }
        this.propellant = propellant;
        this.nozzle = nozzle;
        this.reportInterval = InputCheck.requirePositive("Report interval", reportInterval);
        this.timeAcceleration = InputCheck.requirePositive("Time acceleration", timeAcceleration);
        this.ambientPressure = StandardAtmosphere.pressureAt(altitude);
        double ambientTemperature = StandardAtmosphere.temperatureAt(altitude);

        grid = new Grid(geometry, nozzle, axialCellSize, radialCellSize);
        state = new CFDState(0, grid, propellant, ambientPressure, ambientTemperature);
        solver = new ChamberSolver(grid, state, propellant, nozzle, ambientPressure, ambientTemperature);
        renderer = new FieldRenderer(grid, state);
    }

    public void run(String csvFileName) throws IOException {
        double flowTime = 0; // [sec.]
        double burnTime = 0; // [sec.]
        double nextReportTime = 0;
        double flowTimeSinceReport = 0;
        int nextSnapshotPercent = 0;

        try (PrintWriter csv = new PrintWriter(csvFileName)) {
            printLine(csv, CSV_HEADER);

            while (state.getDepletion() < BURNOUT_DEPLETION) {
                double acceleration = flowTime < STARTUP_DURATION ? 1.0 : timeAcceleration;
                double timeStep = solver.step(acceleration);
                if (!(timeStep > 0)) {
                    throw new IllegalStateException("The solver diverged");
                }
                flowTime += timeStep;
                burnTime += acceleration * timeStep;
                flowTimeSinceReport += timeStep;
                if (solver.getBurnArea() > 0) {
                    propellant.setPropellantArea(solver.getBurnArea());
                }

                if (burnTime >= nextReportTime) {
                    printLine(csv, reportRow(burnTime, flowTimeSinceReport));
                    flowTimeSinceReport = 0;
                    while (nextReportTime <= burnTime) {
                        nextReportTime += reportInterval;
                    }
                }

                if (nextSnapshotPercent <= 80 && flowTime >= STARTUP_DURATION
                        && state.getDepletion() * 100 >= nextSnapshotPercent) {
                    saveSnapshots(nextSnapshotPercent, burnTime);
                    nextSnapshotPercent += 20;
                }
            }

            if (flowTimeSinceReport > 0) {
                printLine(csv, reportRow(burnTime, flowTimeSinceReport));
            }
            saveSnapshots(100, burnTime);
        }
    }

    private String reportRow(double burnTime, double flowTimeSinceReport) {
        solver.updatePrimitives();
        double maxPressure = 0;
        double minTemperature = Double.MAX_VALUE;
        double maxTemperature = 0;
        for (int cell = 0; cell < grid.getTotalCellCount(); cell++) {
            if (state.isGas(cell)) {
                double temperature = propellant.temperature(state.pressure[cell], state.density[cell]);
                maxPressure = Math.max(maxPressure, state.pressure[cell]);
                minTemperature = Math.min(minTemperature, temperature);
                maxTemperature = Math.max(maxTemperature, temperature);
            }
        }

        double massExhausted = solver.getTotalMassExhausted();
        double massFlow = (massExhausted - massExhaustedAtLastReport) / flowTimeSinceReport;
        massExhaustedAtLastReport = massExhausted;

        // p_c = m_dot * c* / A_t [Sutton 3.3]
        double chamberPressure = massFlow * propellant.getCharacteristicVelocity() / grid.getGridThroatArea();
        double thrust = nozzle.thrust(massFlow, chamberPressure, propellant, ambientPressure);

        return String.format(Locale.US, "%.4f, %.0f, %.0f, %.0f, %.3f, %.0f, %.4f",
                burnTime, maxPressure / 1000, minTemperature, maxTemperature, massFlow, thrust,
                propellant.getPropellantArea());
    }

    // C: Created a new function to compute the same as reportRow() within the
    // mainRun program
    private CFDStateRecord storeRecord(int id, double burnTime, double flowTimeSinceReport) {
        solver.updatePrimitives();
        double maxPressure = 0;
        double minTemperature = Double.MAX_VALUE;
        double maxTemperature = 0;
        for (int cell = 0; cell < grid.getTotalCellCount(); cell++) {
            if (state.isGas(cell)) {
                double temperature = propellant.temperature(state.pressure[cell], state.density[cell]);
                maxPressure = Math.max(maxPressure, state.pressure[cell]);
                minTemperature = Math.min(minTemperature, temperature);
                maxTemperature = Math.max(maxTemperature, temperature);
            }
        }

        double massExhausted = solver.getTotalMassExhausted();
        double massFlow = (massExhausted - massExhaustedAtLastReport) / flowTimeSinceReport;
        massExhaustedAtLastReport = massExhausted;

        // p_c = m_dot * c* / A_t [Sutton 3.3]
        double chamberPressure = massFlow * propellant.getCharacteristicVelocity() / grid.getGridThroatArea();
        double thrust = nozzle.thrust(massFlow, chamberPressure, propellant, ambientPressure);

        CFDStateRecord record = new CFDStateRecord(id, burnTime, maxPressure, minTemperature, maxTemperature, massFlow,
                thrust, thrust);

        return record;
    }

    // C: Class created to reflect the run() function; Had to turn it into a list;
    // Had to update and turn into public method!
    public java.util.List<CFDStateRecord> runStoreRecord(int id) {

        java.util.List<CFDStateRecord> records = new java.util.ArrayList<>();

        double flowTime = 0;
        double burnTime = 0;
        double nextReportTime = 0;
        double flowTimeSinceReport = 0;

        while (state.getDepletion() < BURNOUT_DEPLETION) {
            double acceleration = flowTime < STARTUP_DURATION ? 1.0 : timeAcceleration;
            double timeStep = solver.step(acceleration);
            if (!(timeStep > 0)) {
                throw new IllegalStateException("The solver diverged");
            }
            flowTime += timeStep;
            burnTime += acceleration * timeStep;
            flowTimeSinceReport += timeStep;
            if (solver.getBurnArea() > 0) {
                propellant.setPropellantArea(solver.getBurnArea());
            }

            if (burnTime >= nextReportTime) {
                records.add(storeRecord(id, burnTime, flowTimeSinceReport));
                flowTimeSinceReport = 0;
                while (nextReportTime <= burnTime) {
                    nextReportTime += reportInterval;
                }
            }
        }

        if (flowTimeSinceReport > 0) {
            records.add(storeRecord(id, burnTime, flowTimeSinceReport));
        }

        return records;
    }

    private void saveSnapshots(int percent, double burnTime) throws IOException {
        solver.updatePrimitives();
        double[] pressureKPa = new double[grid.getTotalCellCount()];
        double[] temperature = new double[grid.getTotalCellCount()];
        for (int cell = 0; cell < grid.getTotalCellCount(); cell++) {
            if (state.isGas(cell)) {
                pressureKPa[cell] = state.pressure[cell] / 1000;
                temperature[cell] = propellant.temperature(state.pressure[cell], state.density[cell]);
            }
        }
        String when = String.format(Locale.US, "%.1f%% depleted, t = %.3f s", state.getDepletion() * 100, burnTime);
        renderer.save(pressureKPa, "Pressure [kPa], " + when, String.format("pressure_%03d.png", percent));
        renderer.save(temperature, "Temperature [K], " + when, String.format("temperature_%03d.png", percent));
    }

    private void printLine(PrintWriter csv, String line) {
        csv.println(line);
        csv.flush();
        System.out.println(line);
    }

    public static void main(String[] args) {
        try {
            Propellant propellant = new Propellant("Generic composite", 1800, 3.0e-5, 0.35, 1.2, 3000, 8314.0 / 28.0);

            double throatArea = Math.PI * 0.009 * 0.009;
            Nozzle nozzle = new Nozzle(Math.PI * 0.040 * 0.040, throatArea, 6.0 * throatArea);

            MotorGeometry geometry = new MotorGeometry(0.040, 0.015, 0.1, 0.004, 0.01, 0.02, 4);

            double altitude = 0; // [m]
            double axialCellSize = 0.002; // [m]
            double radialCellSize = 0.001; // [m]
            double reportInterval = 0.1; // [sec.]
            double timeAcceleration = 25;

            CFDSim sim = new CFDSim(propellant, nozzle, geometry, altitude,
                    axialCellSize, radialCellSize, reportInterval, timeAcceleration);
            sim.run("combustorResults.csv");
        } catch (IllegalArgumentException e) {
            System.out.println("Input error: " + e.getMessage());
        } catch (IllegalStateException e) {
            System.out.println("Simulation error: " + e.getMessage());
        } catch (IOException e) {
            System.out.println("Could not save results: " + e.getMessage());
        }
    }
}
