public class Propellant {

    // All values in SI units
    private String name;
    private double propellantArea; // Burning surface area A_b (m^2)
    private double density; // kg/m^3
    private double burnRateCoefficient; // St. Robert's law a (m/s per Pa^n)
    private double pressureExponent; // St. Robert's law n
    private double specificHeatRatio; // Gamma of the combustion products
    private double flameTemperature; // K
    private double gasConstant; // Specific gas constant of the products, J/(kg*K)

    // Full constructor, used by StateEstimation (every value checked by its setter)
    public Propellant(String name, double propellantArea, double density, double burnRateCoefficient,
            double pressureExponent, double specificHeatRatio, double flameTemperature, double gasConstant) {
        setName(name);
        setPropellantArea(propellantArea);
        setDensity(density);
        setBurnRateCoefficient(burnRateCoefficient);
        setPressureExponent(pressureExponent);
        setSpecificHeatRatio(specificHeatRatio);
        setFlameTemperature(flameTemperature);
        setGasConstant(gasConstant);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Name cannot be empty");
        }
        this.name = name;
    }

    public double getPropellantArea() {
        return propellantArea;
    }

    public void setPropellantArea(double propellantArea) {
        if (propellantArea <= 0) {
            throw new IllegalArgumentException("Propellant area must be positive");
        }
        this.propellantArea = propellantArea;
    }

    public double getDensity() {
        return density;
    }

    public void setDensity(double density) {
        if (density <= 0) {
            throw new IllegalArgumentException("Density must be positive");
        }
        this.density = density;
    }

    public double getBurnRateCoefficient() {
        return burnRateCoefficient;
    }

    public void setBurnRateCoefficient(double burnRateCoefficient) {
        if (burnRateCoefficient <= 0) {
            throw new IllegalArgumentException("Burn rate coefficient must be positive");
        }
        this.burnRateCoefficient = burnRateCoefficient;
    }

    public double getPressureExponent() {
        return pressureExponent;
    }

    public void setPressureExponent(double pressureExponent) {
        if (pressureExponent < 0 || pressureExponent >= 1.0) {
            throw new IllegalArgumentException("Pressure exponent (n) must satisfy 0 <= n < 1");
        }
        this.pressureExponent = pressureExponent;
    }

    public double getSpecificHeatRatio() {
        return specificHeatRatio;
    }

    public void setSpecificHeatRatio(double specificHeatRatio) {
        if (specificHeatRatio <= 1.0) {
            throw new IllegalArgumentException("Specific heat ratio (gamma) must be > 1.0");
        }
        this.specificHeatRatio = specificHeatRatio;
    }

    public double getFlameTemperature() {
        return flameTemperature;
    }

    public void setFlameTemperature(double flameTemperature) {
        if (flameTemperature <= 0) {
            throw new IllegalArgumentException("Flame temperature must be positive");
        }
        this.flameTemperature = flameTemperature;
    }

    public double getGasConstant() {
        return gasConstant;
    }

    public void setGasConstant(double gasConstant) {
        if (gasConstant <= 0) {
            throw new IllegalArgumentException("Gas constant must be positive");
        }
        this.gasConstant = gasConstant;
    }

    // For CFD sim

    public Propellant() {
    }

    // No burning area here: the CFD gets it from the grain geometry. Don't pass a
    // Propellant built this way to StateEstimation without calling
    // setPropellantArea() first.
    public Propellant(String name, double density, double burnRateCoefficient, double pressureExponent,
            double specificHeatRatio, double flameTemperature, double gasConstant) {
        setName(name);
        setDensity(density);
        setBurnRateCoefficient(burnRateCoefficient);
        setPressureExponent(pressureExponent);
        setSpecificHeatRatio(specificHeatRatio);
        setFlameTemperature(flameTemperature);
        setGasConstant(gasConstant);
    }

    // True when every value the simulation needs has been set
    public boolean isComplete() {
        return name != null && density > 0 && burnRateCoefficient > 0 && specificHeatRatio > 1.0
                && flameTemperature > 0 && gasConstant > 0;
    }

    // Specific heat at constant pressure, J/(kg*K)
    public double getSpecificHeatCp() {
        return specificHeatRatio * gasConstant / (specificHeatRatio - 1.0);
    }

    // Vandenkerckhove function
    public double getKerckhoveConstant() {
        double k = specificHeatRatio;
        return Math.sqrt(k) * Math.pow(2.0 / (k + 1.0), (k + 1.0) / (2.0 * (k - 1.0)));
    }

    // Characteristic velocity c*, m/s
    public double getCharacteristicVelocity() {
        return Math.sqrt(gasConstant * flameTemperature) / getKerckhoveConstant();
    }

    // St. Robert's law r = a * p^n, m/s (pressure floored at 1 bar)
    public double burnRate(double pressure) {
        return burnRateCoefficient * Math.pow(Math.max(pressure, 1e5), pressureExponent);
    }

    // ---- Gas relations: stored (conserved) values <-> pressure, temperature,
    // sound speed ----

    public double pressure(double gasDensity, double axialMomentum, double radialMomentum, double totalEnergy) {
        double axialVelocity = axialMomentum / gasDensity;
        double radialVelocity = radialMomentum / gasDensity;
        double kineticEnergy = 0.5 * gasDensity * (axialVelocity * axialVelocity + radialVelocity * radialVelocity);
        return (specificHeatRatio - 1.0) * (totalEnergy - kineticEnergy);
    }

    public double totalEnergy(double gasDensity, double axialVelocity, double radialVelocity, double pressure) {
        double kineticEnergy = 0.5 * gasDensity * (axialVelocity * axialVelocity + radialVelocity * radialVelocity);
        return pressure / (specificHeatRatio - 1.0) + kineticEnergy;
    }

    public double soundSpeed(double pressure, double gasDensity) {
        return Math.sqrt(specificHeatRatio * pressure / gasDensity);
    }

    public double temperature(double pressure, double gasDensity) {
        return pressure / (gasDensity * gasConstant);
    }

    public double gasDensity(double pressure, double temperature) {
        return pressure / (gasConstant * temperature);
    }
}