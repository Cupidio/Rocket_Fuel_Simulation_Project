public class ThrustData {
    private final String stageName; // Stage the thrust was calculated at, e.g. "Throat", "Exit"
    private final double thrustForce;
    private final double exitPressure;
    private final double massFlowRate;
    private final double isp;

    public ThrustData(String stageName, double thrustForce, double exitPressure, double massFlowRate, double isp) {
        this.stageName = stageName;
        this.thrustForce = thrustForce;
        this.exitPressure = exitPressure;
        this.massFlowRate = massFlowRate;
        this.isp = isp;
    }

    public String getStageName() {
        return stageName;
    }

    public double getThrustForce() {
        return thrustForce;
    }

    public double getExitPressure() {
        return exitPressure;
    }

    public double getMassFlowRate() {
        return massFlowRate;
    }

    public double getIsp() {
        return isp;
    }

    public void printThrust() {
        System.out.printf("--- %s ---\n", stageName);
        System.out.printf("Thrust:      %,.0f N\n", thrustForce);
        System.out.printf("Mass Flow:   %.2f kg/s\n", massFlowRate);
        System.out.printf("Isp:         %.1f s\n\n", isp);
    }
}