import java.util.Locale;

public class CFDStateRecord {

    // C: Added variables
    private final int id;
    private final double burnTimeSec;
    private final double maxPressureKpa;
    private final double minTempk;
    private final double maxTempk;
    private final double netMassFlowKgPerSec;
    private final double thrustN;
    private final double burnAreaM2;

    public CFDStateRecord(int id, double burnTimeSec, double maxPressureKpa,
            double minTempK, double maxTempK,
            double netMassFlowKgPerSec, double thrustN, double burnAreaM2) {
        this.id = id;
        this.burnTimeSec = burnTimeSec;
        this.maxPressureKpa = maxPressureKpa;
        this.minTempk = minTempK;
        this.maxTempk = maxTempK;
        this.netMassFlowKgPerSec = netMassFlowKgPerSec;
        this.thrustN = thrustN;
        this.burnAreaM2 = burnAreaM2;

    }

    // C: Getters created
    public int getId() {
        return id;
    }

    public double getBurnTimeSec() {
        return burnTimeSec;
    }

    public double getMaxPressureKpa() {
        return maxPressureKpa;
    }

    public double getMinTempK() {
        return minTempk;
    }

    public double getMaxTempK() {
        return maxTempk;
    }

    public double getNetMassFlowKgPerSec() {
        return netMassFlowKgPerSec;
    }

    public double getThrustN() {
        return thrustN;
    }

    public double getBurnAreaM2() {
        return burnAreaM2;
    }

}
