import java.util.ArrayList;

public class StateEstimation {

    // init
    // Propellant and Nozzle are built by the input code
    private final Propellant simPropellant;
    private final Nozzle simNozzle;
    private final Combustion_test simCombustor;
    private final double ambientPressure; // Back pressure the nozzle exhausts into (Pa)
    private ThermodynamicSolver solver; // chamber pressure depends on the inputs

    // Results
    private double kn;
    private double contractionRatio;
    private double expansionRatio;
    private double entranceMach;
    private double designExitMach;
    private double designExitPressure;
    private double exitShockPressure;
    private double shockUpstreamMach = Double.NaN; // Only when shock in the nozzle
    private double shockArea = Double.NaN;
    private double optimalAltitude;
    private NozzleRegime regime;
    private FlowState[] flowStates; // Every stage, in order
    private double[] stageAreas; // Area of each stage, same order as flowStates
    private ThrustData[] stageThrust; // Only the stages where thrust makes sense
    private FlowState exitState;
    private ThrustData performanceData;

    // Sea level
    public StateEstimation(Propellant propellant, Nozzle nozzle) {
        this(propellant, nozzle, StandardAtmosphere.getSeaLevelPressure());
    }

    public StateEstimation(Propellant propellant, Nozzle nozzle, double ambientPressure) {
        if (propellant == null || nozzle == null) {
            throw new IllegalArgumentException("Propellant and nozzle cannot be null");
        }
        this.simPropellant = propellant;
        this.simNozzle = nozzle;
        this.ambientPressure = InputCheck.requirePositive("Ambient pressure", ambientPressure);
        this.simCombustor = new Combustion_test();
    }

    // Standalone test
    public static void main(String[] args) {
        Propellant testPropellant = new Propellant("Test APCP", 9.4, 1750.0, 2.81e-5, 0.35, 1.4, 3000.0, 287.05);
        // nozzle values that give us Mach 3 at the exit
        Nozzle testNozzle = new Nozzle(0.15, 0.05, 0.2115);

        StateEstimation simulation = new StateEstimation(testPropellant, testNozzle);
        simulation.runSimulation();
        simulation.calcPrelim();
        simulation.calcFinal();
    }

    // Runs the whole sim
    public void runSimulation() {
        double entranceArea = simNozzle.getEntranceArea();
        double throatArea = simNozzle.getThroatArea();
        double exitArea = simNozzle.getExitArea();
        if (entranceArea <= throatArea || exitArea <= throatArea) {
            throw new IllegalArgumentException(
                    "The throat must be smaller than both the entrance and the exit area");
        }

        // Chamber pressure from the propellant burning at steady state
        double gamma = simPropellant.getSpecificHeatRatio();
        double gasConstant = simPropellant.getGasConstant();
        double flameTemp = simPropellant.getFlameTemperature();
        // Sutton & Biblarz, Rocket Propulsion Elements, 9th edition
        kn = simPropellant.getPropellantArea() / throatArea;
        double chamberPressure = ThermodynamicSolver.equilibriumChamberPressure(
                simPropellant.getPropellantArea(), throatArea, simPropellant.getDensity(),
                simPropellant.getBurnRateCoefficient(), simPropellant.getPressureExponent(),
                gamma, gasConstant, flameTemp);
        solver = new ThermodynamicSolver(gamma, gasConstant, chamberPressure, flameTemp);

        // sutton & biblarz, Rocket Propulsion Elements, 9th edition
        contractionRatio = entranceArea / throatArea;
        expansionRatio = exitArea / throatArea;

        // solve for Mach numbers
        entranceMach = solver.solveMachFromAreaRatio(contractionRatio, false); // Subsonic
        designExitMach = solver.solveMachFromAreaRatio(expansionRatio, true); // Supersonic
        designExitPressure = solver.designExitPressure(expansionRatio);
        exitShockPressure = solver.exitShockPressure(expansionRatio);
        regime = solver.classifyRegime(expansionRatio, ambientPressure);

        // flow states
        FlowState combustor = solver.computeIsentropicFlow("Combustor", 0.0);
        FlowState entrance = solver.computeIsentropicFlow("Entrance", entranceMach);
        FlowState throat = solver.computeIsentropicFlow("Throat", 1.0); // Choked

        boolean[] stageHasThrust;
        // Anderson, Modern Compressible Flow 3rd edition
        if (regime == NozzleRegime.SHOCK_IN_NOZZLE) {
            // Subsonic exit at ambient pressure fixes the exit Mach and the post-shock
            double exitMach = solver.solveShockInNozzleExitMach(ambientPressure, throatArea, exitArea);
            double exitTotalPressure = ambientPressure * solver.stagnationPressureRatio(exitMach);

            // The total pressure lost tells us the shock strength
            shockUpstreamMach = solver.solveMachFromTotalPressureRatio(exitTotalPressure / solver.getChamberPressure());
            shockArea = solver.areaRatioFromMach(shockUpstreamMach) * throatArea;

            FlowState preShock = solver.computeIsentropicFlow("Pre-Shock", shockUpstreamMach);
            FlowState postShock = solver.computeNormalShock("Post-Shock", preShock);
            exitState = solver.computeIsentropicFlow("Exit (subsonic)", exitMach, exitTotalPressure);

            flowStates = new FlowState[] { combustor, entrance, throat, preShock, postShock, exitState };
            stageAreas = new double[] { entranceArea, entranceArea, throatArea, shockArea, shockArea, exitArea };
            stageHasThrust = new boolean[] { false, false, true, true, false, true };
        } else {
            // Shock-free inside; any mismatch with ambient is resolved outside
            shockUpstreamMach = Double.NaN;
            shockArea = Double.NaN;
            exitState = solver.computeIsentropicFlow("Exit", designExitMach);
            flowStates = new FlowState[] { combustor, entrance, throat, exitState };
            stageAreas = new double[] { entranceArea, entranceArea, throatArea, exitArea };
            stageHasThrust = new boolean[] { false, false, true, true };
        }

        // Used Sutton's Thrust Eq to calc
        // Thrust if the nozzle were cut off at a stage
        double massFlowRate = solver.chokedMassFlow(throatArea);
        ArrayList<ThrustData> thrustList = new ArrayList<>();
        for (int i = 0; i < flowStates.length; i++) {
            if (stageHasThrust[i]) {
                thrustList.add(solver.calculateThrust(massFlowRate, flowStates[i], stageAreas[i], ambientPressure));
            }
        }
        stageThrust = thrustList.toArray(new ThrustData[0]);
        performanceData = solver.calculateThrust(massFlowRate, exitState, exitArea, ambientPressure);

        // Altitude where ambient pressure matches the design exit pressure
        optimalAltitude = StandardAtmosphere.altitudeForPressure(designExitPressure);
    }

    // Prints the nozzle kinematics and the state at each stage
    public void calcPrelim() {
        requireRun();
        System.out.println("=== NOZZLE KINEMATICS ===");
        System.out.printf("Propellant:        %s (Kn = %.1f)\n", simPropellant.getName(), kn);
        System.out.printf("Chamber Pressure:  %,.0f Pa\n", getChamberPressure());
        System.out.printf("Contraction Ratio: %.2f  -> Entrance Mach: %.3f\n", contractionRatio, entranceMach);
        System.out.printf("Expansion Ratio:   %.2f  -> Exit Mach:     %.3f\n", expansionRatio, designExitMach);
        System.out.printf("Regime:            %s\n", getRegimeDescription());
        if (hasNormalShock()) {
            System.out.printf("Normal Shock:      M1 = %.3f at A = %.4f m^2\n", shockUpstreamMach, shockArea);
        }
        System.out.println();

        System.out.println("=== PRELIMINARY STATE ESTIMATION ===");
        for (int i = 0; i < flowStates.length; i++) {
            flowStates[i].printState();
            System.out.printf("Area:        %.4f m^2\n\n", stageAreas[i]);
        }

        System.out.println("=== THRUST BY STAGE (if the nozzle ended there) ===");
        for (ThrustData thrust : stageThrust) {
            thrust.printThrust();
        }
    }

    // Prints the overall engine performance
    public void calcFinal() {
        requireRun();
        System.out.println("=== FINAL ENGINE PERFORMANCE METRICS ===");
        System.out.printf("Mass Flow Rate:   %.2f kg/s\n", performanceData.getMassFlowRate());
        System.out.printf("Total Thrust:     %,.0f N (%.2f kN)\n", performanceData.getThrustForce(),
                performanceData.getThrustForce() / 1000.0);
        System.out.printf("Specific Impulse: %,.1f s\n", performanceData.getIsp());
        System.out.printf("Optimal Alt:      %s\n", getOptimalAltitudeText());
    }

    private void requireRun() {
        if (solver == null) {
            throw new IllegalStateException("Call runSimulation() before printing results");
        }
    }

    // Getters

    // Use getStageName() on each entry to see which stage it is.
    public ThrustData[] getStageThrustData() {
        return stageThrust;
    }

    // Every stage in order
    public FlowState[] getFlowStates() {
        return flowStates;
    }

    // Area of each stage, same order as getFlowStates()
    public double[] getStageAreas() {
        return stageAreas;
    }

    public FlowState getExitState() {
        return exitState;
    }

    public ThrustData getPerformanceData() {
        return performanceData;
    }

    public NozzleRegime getRegime() {
        return regime;
    }

    public String getRegimeDescription() {
        return regime.getDescription();
    }

    public Propellant getPropellant() {
        return simPropellant;
    }

    public Nozzle getNozzle() {
        return simNozzle;
    }

    public Combustion_test getCombustor() {
        return simCombustor;
    }

    public double getChamberPressure() {
        return solver.getChamberPressure();
    }

    public double getChamberTemp() {
        return solver.getChamberTemp();
    }

    public double getCharacteristicVelocity() {
        return solver.getCharacteristicVelocity();
    }

    public double getAmbientPressure() {
        return ambientPressure;
    }

    public double getContractionRatio() {
        return contractionRatio;
    }

    public double getExpansionRatio() {
        return expansionRatio;
    }

    public double getEntranceMach() {
        return entranceMach;
    }

    public double getDesignExitMach() {
        return designExitMach;
    }

    public double getDesignExitPressure() {
        return designExitPressure;
    }

    public double getExitShockPressure() {
        return exitShockPressure;
    }

    public double getShockUpstreamMach() {
        return shockUpstreamMach;
    }

    public double getShockArea() {
        return shockArea;
    }

    public double getKn() {
        return kn;
    }

    public double getOptimalAltitude() {
        return optimalAltitude;
    }

    public boolean hasNormalShock() {
        return regime == NozzleRegime.SHOCK_IN_NOZZLE;
    }

    public String getOptimalAltitudeText() {
        if (Double.isNaN(optimalAltitude)) {
            return "Below sea level";
        }
        if (Double.isInfinite(optimalAltitude)) {
            return "Above 11,000 m";
        }
        return String.format("%,.0f m", optimalAltitude);
    }
}