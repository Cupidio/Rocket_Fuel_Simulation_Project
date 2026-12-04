public class Nozzle {
    
    public double stateOne;
    public double stateTwo;
    public double stateThree;
    public double stateFour;
    public double stateFive;

    // Physical attributes
    private double entranceArea;
    private double throatArea;
    private double exitArea;
    private double nozzleLength;

    public Nozzle(double entranceArea, double throatArea, double exitArea) {
        setEntranceArea(entranceArea);
        setThroatArea(throatArea);
        setExitArea(exitArea);
    }

    public double getEntranceArea() { 
        return entranceArea; 
    }
    public void setEntranceArea(double entranceArea) { 
        if (entranceArea <= 0) {
            throw new IllegalArgumentException("Entrance area must be positive");
        }
        this.entranceArea = entranceArea; 
    }

    public double getThroatArea() { 
        return throatArea; 
    }
    public void setThroatArea(double throatArea) { 
        if (throatArea <= 0) {
            throw new IllegalArgumentException("Throat area must be positive");
        }
        this.throatArea = throatArea; 
    }

    public double getExitArea() { 
        return exitArea; 
    }
    public void setExitArea(double exitArea) { 
        if (exitArea <= 0) {
            throw new IllegalArgumentException("Exit area must be positive");
        }
        this.exitArea = exitArea; 
    }

    public double getNozzleLength() { 
        return nozzleLength; 
    }
    public void setNozzleLength(double nozzleLength) { 
        if (nozzleLength <= 0) {
            throw new IllegalArgumentException("Nozzle length must be positive");
        }
        this.nozzleLength = nozzleLength; 
    }

    // For CFD sim

    public double getThroatRadius() {
        return Math.sqrt(throatArea / Math.PI);
    }

    public double getExpansionRatio() {
        return exitArea / throatArea;
    }

    // Mass flux through the throat (kg/m^2/s) from the stagnation state just upstream
    public double throatMassFlux(double stagnationPressure, double stagnationTemperature,
                                 Propellant propellant, double ambientPressure) {
        if (stagnationPressure <= ambientPressure) {
            return 0;   // not pressurised yet: nozzle treated as plugged
        }
        double k = propellant.getSpecificHeatRatio();
        double gasConstant = propellant.getGasConstant();
        double chokingPressure = ambientPressure * Math.pow((k + 1) / 2, k / (k - 1));

        if (stagnationPressure >= chokingPressure) {   // choked: sonic at the throat
            return propellant.getKerckhoveConstant() * stagnationPressure / Math.sqrt(gasConstant * stagnationTemperature);
        }
        // not choked: gas expands to ambient pressure
        double exitTemperature = stagnationTemperature * Math.pow(ambientPressure / stagnationPressure, (k - 1) / k);
        double exitVelocity = Math.sqrt(2 * propellant.getSpecificHeatCp() * (stagnationTemperature - exitTemperature));
        return ambientPressure / (gasConstant * exitTemperature) * exitVelocity;
    }

    // Supersonic exit Mach number for this nozzle's expansion ratio (found by bisection)
    public double exitMachNumber(double specificHeatRatio) {
        double low = 1.0001, high = 20;
        for (int i = 0; i < 200; i++) {
            double mid = 0.5 * (low + high);
            if (areaRatio(mid, specificHeatRatio) < getExpansionRatio()) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return 0.5 * (low + high);
    }

    // Exit pressure divided by chamber pressure
    public double exitPressureRatio(double specificHeatRatio) {
        double k = specificHeatRatio;
        double mach = exitMachNumber(k);
        return Math.pow(1 + 0.5 * (k - 1) * mach * mach, -k / (k - 1));
    }

    // Ideal thrust, N
    public double thrust(double massFlow, double chamberPressure, Propellant propellant, double ambientPressure) {
        if (massFlow <= 0) {
            return 0;
        }
        double k = propellant.getSpecificHeatRatio();
        double pressureRatio = exitPressureRatio(k);
        double exitPressure = chamberPressure * pressureRatio;
        double exitVelocity = Math.sqrt(2 * propellant.getSpecificHeatCp() * propellant.getFlameTemperature()
                                        * (1 - Math.pow(pressureRatio, (k - 1) / k)));
        return Math.max(0, massFlow * exitVelocity + (exitPressure - ambientPressure) * exitArea);
    }

    // A / A* for a given Mach number
    private static double areaRatio(double mach, double k) {
        return Math.pow(2 / (k + 1) * (1 + 0.5 * (k - 1) * mach * mach), (k + 1) / (2 * (k - 1))) / mach;
    }
}