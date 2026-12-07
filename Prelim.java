// (saving / loading / GUI), everything is available through the getters.
public class Prelim {

    private final FlowState[] flowStates; // Every stage, in order
    private final double[] stageAreas; // Area of each stage, same order as flowStates
    private final ThrustData[] stageThrust; // Only the stages where thrust makes sense
    private final StateEstimation estimation; // Full simulation, null if built from saved results

    private int id;
    // Run a new simulation

    public Prelim(int id, Propellant propellant, Nozzle nozzle, double ambientPressure) {
        this.id = id;
        this.estimation = new StateEstimation(propellant, nozzle, ambientPressure);
        estimation.runSimulation();
        this.flowStates = estimation.getFlowStates();
        this.stageAreas = estimation.getStageAreas();
        this.stageThrust = estimation.getStageThrustData();
    }

    // C: Cleaing up and creating new constructor that will work with database and
    // GUI; Adds the results into the constructor
    public Prelim(int id, FlowState[] flowStates, double[] stageAreas, ThrustData[] stageThrust) {
        this.id = id;
        this.estimation = null;
        this.flowStates = flowStates;
        this.stageAreas = stageAreas;
        this.stageThrust = stageThrust;
    }

    // Every stage in order
    public FlowState[] getFlowStates() {
        return flowStates;
    }

    // Area of each stage, same order as getFlowStates()
    public double[] getStageAreas() {
        return stageAreas;
    }

    // Thrust only for the throat, pre-shock (if any) and exit, match it to a stage
    // with getStageName()

    public ThrustData[] getStageThrust() {
        return stageThrust;
    }

    // The full simulation (regime, chamber pressure, optimal altitude, reports...).
    // Null for a Prelim built from saved results.
    public StateEstimation getEstimation() {
        return estimation;
    }

    // Thrust for a stage, or null if that stage has none
    public ThrustData findThrust(String stageName) {
        for (ThrustData t : stageThrust) {
            if (t.getStageName().equals(stageName)) {
                return t;
            }
        }
        return null;
    }

    // Short table of every stage, works for new and loaded simulations
    public void printResults() {
        System.out.printf("%-16s %10s %13s %9s %6s %9s %11s %7s\n",
                "Stage", "Area m^2", "Pressure Pa", "Temp K", "Mach", "Vel m/s", "Thrust N", "Isp s");
        for (int i = 0; i < flowStates.length; i++) {
            FlowState f = flowStates[i];
            ThrustData t = findThrust(f.getStageName());
            String thrust = (t == null) ? "-" : String.format("%,.0f", t.getThrustForce());
            String isp = (t == null) ? "-" : String.format("%.1f", t.getIsp());
            System.out.printf("%-16s %10.4f %,13.0f %9.1f %6.2f %9.2f %11s %7s\n",
                    f.getStageName(), stageAreas[i], f.getPressure(), f.getTemperature(),
                    f.getMachNumber(), f.getVelocity(), thrust, isp);
        }
        System.out.println();
    }

    public int getId() {
        return id;
    }
}