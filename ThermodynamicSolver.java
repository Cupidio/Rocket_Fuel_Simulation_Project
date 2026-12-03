public class ThermodynamicSolver {

    private static final double MAX_SUPERSONIC_MACH = 50.0; // Upper bracket for the Mach solvers
    private static final double DESIGN_TOLERANCE = 1e-3; // |Pa - Pe| / Pe that counts as design

    private final double chamberTemp;
    private final double specificHeatRatio; // Gamma
    private final double gasConstant;
    private final double chamberPressure;

    public ThermodynamicSolver(double specificHeatRatio, double gasConstant, double chamberPressure,
            double chamberTemp) {
        this.specificHeatRatio = specificHeatRatio;
        this.gasConstant = gasConstant;
        this.chamberPressure = chamberPressure;
        this.chamberTemp = chamberTemp;
    }

    public FlowState computeIsentropicFlow(String stageName, double machNumber) {
        double gamma = specificHeatRatio;
        return Math.pow(stagnationTemperatureRatio(machNumber), gamma / (gamma - 1.0));
    }

    public double areaRatioFromMach(double machNumber) {
        double gamma = specificHeatRatio;
        double exponent = (gamma + 1.0) / (2.0 * (gamma - 1.0));
        return (1.0 / machNumber) * Math.pow((2.0 / (gamma + 1.0)) * stagnationTemperatureRatio(machNumber), exponent);
    }

    // Isentropic state using the chamber as the stagnation condition.
    public FlowState computeIsentropicFlow(String stageName, double machNumber) {
        return computeIsentropicFlow(stageName, machNumber, chamberPressure);
    }

    // Isentropic state for a given total pressure (lower than the chamber's after a
    // shock).
    public FlowState computeIsentropicFlow(String stageName, double machNumber, double totalPressure) {
        double temp = chamberTemp / stagnationTemperatureRatio(machNumber);
        double pressure = totalPressure / stagnationPressureRatio(machNumber);
        double velocity = machNumber * Math.sqrt(specificHeatRatio * gasConstant * temp);
        return new FlowState(stageName, pressure, temp, machNumber, velocity, totalPressure);
    }

    public double solveMachFromAreaRatio(double areaRatio, boolean isSupersonic) {
        double gamma = this.specificHeatRatio;

        // Bounds based on flow regime
        double low = isSupersonic ? 1.00001 : 0.00001;
        double high = isSupersonic ? 15.0 : 0.99999;
        double tolerance = 1e-6;
        double midMach = 0;

        // using bisection method cause area-Mach have no closed form answer
        double midMach = 1.0;
        for (int i = 0; i < 200 && high - low > 1e-12; i++) {
            midMach = (low + high) / 2.0;

            // Area-Mach equations
            // Technically I can take the gammaFactor and exponent out of the for loop as
            // these values
            // dont change for an isentropic flow, but I think im going to keep it as gamma
            // isnt constant
            // in the CFD
            double gammaFactor = 2.0 / (gamma + 1.0);
            double tempRatio = 1.0 + ((gamma - 1.0) / 2.0) * Math.pow(midMach, 2);
            double exponent = (gamma + 1.0) / (2.0 * (gamma - 1.0));
            double calculatedRatio = (1.0 / midMach) * Math.pow(gammaFactor * tempRatio, exponent);

            if (Math.abs(calculatedRatio - areaRatio) < tolerance) {
                break;
            }

            // change bounds based on flow behavior
            if (isSupersonic) {
                if (calculatedRatio < areaRatio)
                    low = midMach;
                else
                    high = midMach;
            } else {
                // In subsonic flow, Area Ratio decreases as Mach increases toward 1.0
                if (calculatedRatio > areaRatio)
                    low = midMach;
                else
                    high = midMach;
            }
        }
        return midMach;
    }

    public ThrustData calculateThrustState(double throatArea, double exitMach, double ambientPressure) {
        double gamma = specificHeatRatio;
        double m1 = preShockState.getMachNumber();
        double m2 = normalShockMach(m1);
        double p2 = preShockState.getPressure() * normalShockPressureRatio(m1);

        // Total temperature (T0) stays constant across a normal shock
        double t2 = chamberTemp / stagnationTemperatureRatio(m2);
        double v2 = m2 * Math.sqrt(gamma * gasConstant * t2);

        // entropy rises across the shock
        double p02 = preShockState.getTotalPressure() * totalPressureRatio(m1);

        return new FlowState(stageName, p2, t2, m2, v2, p02);
    }

    // Nozzle operating regime

    // Exit pressure for fully supersonic, shock-free flow.
    public double designExitPressure(double expansionRatio) {
        return chamberPressure / stagnationPressureRatio(solveMachFromAreaRatio(expansionRatio, true));
    }

    // Back pressure that puts a normal shock exactly at the exit plane.
    public double exitShockPressure(double expansionRatio) {
        double exitMach = solveMachFromAreaRatio(expansionRatio, true);
        return designExitPressure(expansionRatio) * normalShockPressureRatio(exitMach);
    }

    public NozzleRegime classifyRegime(double expansionRatio, double backPressure) {
        // Back pressure above this and the throat never chokes: not a working rocket
        // nozzle
        double chokingLimit = chamberPressure / stagnationPressureRatio(solveMachFromAreaRatio(expansionRatio, false));

        if (backPressure >= chokingLimit) {
            throw new IllegalArgumentException(String.format(
                    "Nozzle does not choke: ambient pressure (%,.0f Pa) must be below %,.0f Pa",
                    backPressure, chokingLimit));
        }

        double pDesign = designExitPressure(expansionRatio);
        if (backPressure >= exitShockPressure(expansionRatio)) {
            return NozzleRegime.SHOCK_IN_NOZZLE;
        }
        if (Math.abs(backPressure - pDesign) <= DESIGN_TOLERANCE * pDesign) {
            return NozzleRegime.DESIGN;
        }
        if (backPressure > pDesign) {
            return NozzleRegime.OVEREXPANDED;
        }
        return NozzleRegime.UNDEREXPANDED;
    }

    // Exit Mach when a normal shock sits inside the nozzle. The exit is subsonic so
    // Pe = Pb,
    // and mass conservation (P01 * At = P0e * A*e) gives a closed form (Anderson,
    // Eq. 5.28).

    public double solveShockInNozzleExitMach(double backPressure, double throatArea, double exitArea) {
        double gamma = specificHeatRatio;
        double k = (chamberPressure * throatArea) / (backPressure * exitArea);
        double a = 1.0 / (gamma - 1.0);
        double c = (2.0 / (gamma - 1.0)) * Math.pow(2.0 / (gamma + 1.0), (gamma + 1.0) / (gamma - 1.0));
        return Math.sqrt(-a + Math.sqrt(a * a + c * k * k));
    }

    // Combustion chamber

    // Characteristic velocity c* indep of the nozzle.
    public static double calculateCharacteristicVelocity(double gamma, double gasConstant, double chamberTemp) {
        double gammaTerm = Math.pow(2.0 / (gamma + 1.0), (gamma + 1.0) / (gamma - 1.0));
        return Math.sqrt(gamma * gasConstant * chamberTemp) / (gamma * Math.sqrt(gammaTerm));
    }

    public double getCharacteristicVelocity() {
        return calculateCharacteristicVelocity(specificHeatRatio, gasConstant, chamberTemp);
    }

    // steady staet
    public static double equilibriumChamberPressure(double burningArea, double throatArea,
            double propellantDensity, double burnRateCoefficient, double pressureExponent,
            double gamma, double gasConstant, double chamberTemp) {
        if (!(burningArea > 0) || !(throatArea > 0) || !(propellantDensity > 0) || !(burnRateCoefficient > 0)) {
            throw new IllegalArgumentException(
                    "Burning area, throat area, density and burn rate coefficient must be positive");
        }
        // n >= 1: burn rate outgrows throat outflow, so no stable pressure
        if (!(pressureExponent >= 0) || !(pressureExponent < 1.0)) {
            throw new IllegalArgumentException("Pressure exponent n must satisfy 0 <= n < 1");
        }
        double cStar = calculateCharacteristicVelocity(gamma, gasConstant, chamberTemp);
        double kn = burningArea / throatArea;
        return Math.pow(kn * propellantDensity * burnRateCoefficient * cStar, 1.0 / (1.0 - pressureExponent));
    }

    // Mass fllow and thrust

    // Choked mass flow through the throat.
    public double chokedMassFlow(double throatArea) {
        return chamberPressure * throatArea / getCharacteristicVelocity();
    }

    public ThrustData calculateThrust(double massFlowRate, FlowState exitState, double exitArea,
            double ambientPressure) {
        double momentumThrust = massFlowRate * exitState.getVelocity();
        double pressureThrust = (exitState.getPressure() - ambientPressure) * exitArea;
        double totalThrust = momentumThrust + pressureThrust;
        double isp = totalThrust / (massFlowRate * StandardAtmosphere.getStandardGravity());
        return new ThrustData(totalThrust, exitState.getPressure(), massFlowRate, isp);
    }
}
