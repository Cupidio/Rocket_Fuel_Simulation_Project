public class ThermodynamicSolver {

    private static final double MAX_SUPERSONIC_MACH = 50.0; // Upper bracket for the Mach solvers
    private static final double DESIGN_TOLERANCE = 1e-3; // |Pa - Pe| / Pe that counts as design
    private static final int MAX_ITERATIONS = 200;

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

    // Getters

    public double getChamberPressure() {
        return chamberPressure;
    }

    public double getChamberTemp() {
        return chamberTemp;
    }

    public double getSpecificHeatRatio() {
        return specificHeatRatio;
    }

    public double getGasConstant() {
        return gasConstant;
    }

    // Isentropic relations

    // Anderson, Modern COmpressible Flow 3rd edition
    // T0 / T = 1 + (gamma - 1) / 2 * M^2
    public double stagnationTemperatureRatio(double machNumber) {
        return 1.0 + ((specificHeatRatio - 1.0) / 2.0) * machNumber * machNumber;
    }

    // Anderson, Modern COmpressible Flow 3rd edition
    // P0 / P = (T0 / T)^(gamma / (gamma - 1))
    public double stagnationPressureRatio(double machNumber) {
        double gamma = specificHeatRatio;
        return Math.pow(stagnationTemperatureRatio(machNumber), gamma / (gamma - 1.0));
    }

    // Anderson, Modern COmpressible Flow 3rd edition
    // A / A* for a given Mach number
    public double areaRatioFromMach(double machNumber) {
        double gamma = specificHeatRatio;
        double exponent = (gamma + 1.0) / (2.0 * (gamma - 1.0));
        return (1.0 / machNumber) * Math.pow((2.0 / (gamma + 1.0)) * stagnationTemperatureRatio(machNumber), exponent);
    }

    // Isentropic state using the chamber as the stagnation condition.
    public FlowState computeIsentropicFlow(String stageName, double machNumber) {
        return computeIsentropicFlow(stageName, machNumber, chamberPressure);
    }

    // Isentropic state for a given total pressure (lower than the chamber's after
    // shock)
    public FlowState computeIsentropicFlow(String stageName, double machNumber, double totalPressure) {
        double temp = chamberTemp / stagnationTemperatureRatio(machNumber);
        double pressure = totalPressure / stagnationPressureRatio(machNumber);
        double velocity = machNumber * Math.sqrt(specificHeatRatio * gasConstant * temp);
        return new FlowState(stageName, pressure, temp, machNumber, velocity, totalPressure);
    }

    // Anderson, Modern COmpressible Flow 3rd edition
    public double solveMachFromAreaRatio(double areaRatio, boolean isSupersonic) {
        if (!(areaRatio >= 1.0)) {
            throw new IllegalArgumentException(String.format(
                    "Area ratio must be at least 1 (the throat has to be the smallest area), but was %.4f",
                    areaRatio));
        }

        // Bounds based on flow regime
        double low = isSupersonic ? 1.00001 : 0.00001;
        double high = isSupersonic ? MAX_SUPERSONIC_MACH : 0.99999;
        double tolerance = 1e-6;

        // using bisection method cause area/Mach have no closed form answer
        double midMach = 1.0;
        for (int i = 0; i < MAX_ITERATIONS && high - low > 1e-12; i++) {
            midMach = (low + high) / 2.0;

            // Area-Mach equation. Kept inside the loop on purpose: gamma won't be
            // constant once this is hooked up to the CFD
            double calculatedRatio = areaRatioFromMach(midMach);

            if (Math.abs(calculatedRatio - areaRatio) < tolerance) {
                break;
            }

            // change bounds based on flow behavior
            if (isSupersonic) {
                // In supersonic flow, Area Ratio increases as Mach increases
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

    // Normal shock relations

    // Anderson, Modern COmpressible Flow 3rd edition
    // Mach number just downstream of a normal shock
    public double normalShockMach(double upstreamMach) {
        double gamma = specificHeatRatio;
        double m1Sq = upstreamMach * upstreamMach;
        return Math.sqrt((1.0 + ((gamma - 1.0) / 2.0) * m1Sq) / (gamma * m1Sq - (gamma - 1.0) / 2.0));
    }

    // Anderson, Modern Compressible Flow 3rd edition
    // Static pressure ratio p2 / p1 across a normal shock
    public double normalShockPressureRatio(double upstreamMach) {
        double gamma = specificHeatRatio;
        return 1.0 + (2.0 * gamma / (gamma + 1.0)) * (upstreamMach * upstreamMach - 1.0);
    }

    // Anderson, Modern Compressible Flow 3rd edition
    // Total pressure ratio p02 / p01 across a normal shock (always < 1, entropy
    // rises)
    public double totalPressureRatio(double upstreamMach) {
        double gamma = specificHeatRatio;
        double m1Sq = upstreamMach * upstreamMach;
        double densityTerm = ((gamma + 1.0) * m1Sq) / ((gamma - 1.0) * m1Sq + 2.0);
        double pressureTerm = (gamma + 1.0) / (2.0 * gamma * m1Sq - (gamma - 1.0));
        return Math.pow(densityTerm, gamma / (gamma - 1.0)) * Math.pow(pressureTerm, 1.0 / (gamma - 1.0));
    }

    // Upstream Mach of the normal shock that produces a given p02 / p01.
    // p02 / p01 falls steadily as M1 rises, so bisection works.
    public double solveMachFromTotalPressureRatio(double ratio) {
        if (!(ratio > 0) || !(ratio <= 1.0)) {
            throw new IllegalArgumentException("Total pressure ratio must be in (0, 1], but was " + ratio);
        }
        double low = 1.0;
        double high = MAX_SUPERSONIC_MACH;
        double mid = 1.0;
        for (int i = 0; i < MAX_ITERATIONS && high - low > 1e-12; i++) {
            mid = (low + high) / 2.0;
            if (totalPressureRatio(mid) > ratio) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return mid;
    }

    // Anderson, Modern COmpressible Flow 3rd edition
    // State just downstream of a normal shock
    public FlowState computeNormalShock(String stageName, FlowState preShockState) {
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

    // Anderson, Modern COmpressible Flow 3rd edition
    // Exit pressure for fully supersonic, shock-free flow.
    public double designExitPressure(double expansionRatio) {
        return chamberPressure / stagnationPressureRatio(solveMachFromAreaRatio(expansionRatio, true));
    }

    // Anderson, Modern COmpressible Flow 3rd edition
    // Back pressure that puts a normal shock exactly at the exit plane.
    public double exitShockPressure(double expansionRatio) {
        double exitMach = solveMachFromAreaRatio(expansionRatio, true);
        return designExitPressure(expansionRatio) * normalShockPressureRatio(exitMach);
    }

    // Anderson, Modern COmpressible Flow 3rd edition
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

    // Anderson, Modern COmpressible Flow 3rd edition
    public double solveShockInNozzleExitMach(double backPressure, double throatArea, double exitArea) {
        double gamma = specificHeatRatio;
        double k = (chamberPressure * throatArea) / (backPressure * exitArea);
        double a = 1.0 / (gamma - 1.0);
        double c = (2.0 / (gamma - 1.0)) * Math.pow(2.0 / (gamma + 1.0), (gamma + 1.0) / (gamma - 1.0));
        return Math.sqrt(-a + Math.sqrt(a * a + c * k * k));
    }

    // Combustion chamber

    // Sutton Rocket Propulsion Elements 9th
    // Characteristic velocity c* indep of the nozzle.
    public static double calculateCharacteristicVelocity(double gamma, double gasConstant, double chamberTemp) {
        double gammaTerm = Math.pow(2.0 / (gamma + 1.0), (gamma + 1.0) / (gamma - 1.0));
        return Math.sqrt(gamma * gasConstant * chamberTemp) / (gamma * Math.sqrt(gammaTerm));
    }

    public double getCharacteristicVelocity() {
        return calculateCharacteristicVelocity(specificHeatRatio, gasConstant, chamberTemp);
    }

    // Sutton Rocket Propulsion Elements 9th
    // steady state
    public static double equilibriumChamberPressure(double burningArea, double throatArea,
            double propellantDensity, double burnRateCoefficient, double pressureExponent,
            double gamma, double gasConstant, double chamberTemp) {
        if (!(burningArea > 0) || !(throatArea > 0) || !(propellantDensity > 0) || !(burnRateCoefficient > 0)) {
            throw new IllegalArgumentException(String.format(
                    "Burning area, throat area, density and burn rate coefficient must be positive "
                            + "(got A_b=%g, A_t=%g, rho=%g, a=%g)",
                    burningArea, throatArea, propellantDensity, burnRateCoefficient));
        }
        // n >= 1: burn rate outgrows throat outflow, so no stable pressure
        if (!(pressureExponent >= 0) || !(pressureExponent < 1.0)) {
            throw new IllegalArgumentException("Pressure exponent n must satisfy 0 <= n < 1");
        }
        double cStar = calculateCharacteristicVelocity(gamma, gasConstant, chamberTemp);
        double kn = burningArea / throatArea;
        return Math.pow(kn * propellantDensity * burnRateCoefficient * cStar, 1.0 / (1.0 - pressureExponent));
    }

    // Mass flow and thrust

    // Sutton Rocket Propulsion Elements 9th
    // Choked mass flow through the throat.
    public double chokedMassFlow(double throatArea) {
        return chamberPressure * throatArea / getCharacteristicVelocity();
    }

    // Sutton Rocket Propulsion Elements 9th
    // Thrust for a shock-free nozzle with the given exit Mach
    public ThrustData calculateThrustState(double throatArea, double exitMach, double ambientPressure) {
        FlowState exitState = computeIsentropicFlow("Exit", exitMach);
        double exitArea = areaRatioFromMach(exitMach) * throatArea;
        return calculateThrust(chokedMassFlow(throatArea), exitState, exitArea, ambientPressure);
    }

    public ThrustData calculateThrust(double massFlowRate, FlowState exitState, double exitArea,
            double ambientPressure) {
        double momentumThrust = massFlowRate * exitState.getVelocity();
        double pressureThrust = (exitState.getPressure() - ambientPressure) * exitArea;
        double totalThrust = momentumThrust + pressureThrust;
        double isp = totalThrust / (massFlowRate * StandardAtmosphere.getStandardGravity());
        return new ThrustData(exitState.getStageName(), totalThrust, exitState.getPressure(), massFlowRate, isp);
    }
}