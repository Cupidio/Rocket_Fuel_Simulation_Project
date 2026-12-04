import java.util.Arrays;

public class ChamberSolver {

    private static final double COURANT_NUMBER = 0.4;
    private static final double MIN_PRESSURE = 1e3; // [Pa]
    private static final double MIN_DENSITY = 1e-3; // [kg/m^3]

    private static final int[] AXIAL_STEP = { -1, 1, 0, 0 };
    private static final int[] RADIAL_STEP = { 0, 0, -1, 1 };

    private final Grid grid;
    private final CFDState state;
    private final Propellant propellant;
    private final Nozzle nozzle;
    private final double ambientPressure;
    private final double ambientTemperature;
    private final RiemannSolver riemann;

    private final double[] injectedMass; // [kg]
    private final double[] burnedFraction;
    private final double[] residual;
    private final boolean[] justOpened;
    private final int[] openedCells;
    private final double[] faceVolume = new double[4];
    private final int[] faceNeighbour = new int[4];

    private double burnArea; // [m^2]
    private double totalMassExhausted; // [kg]

    public ChamberSolver(Grid grid, CFDState state, Propellant propellant, Nozzle nozzle,
            double ambientPressure, double ambientTemperature) {
        this.grid = grid;
        this.state = state;
        this.propellant = propellant;
        this.nozzle = nozzle;
        this.ambientPressure = ambientPressure;
        this.ambientTemperature = ambientTemperature;
        this.riemann = new RiemannSolver(propellant.getSpecificHeatRatio());

        int cellCount = grid.getTotalCellCount();
        injectedMass = new double[cellCount];
        burnedFraction = new double[cellCount];
        residual = new double[4 * cellCount];
        justOpened = new boolean[cellCount];
        openedCells = new int[cellCount];
    }

    public double step(double timeAcceleration) {
        double timeStep = updatePrimitives();
        burnPropellant(timeStep, timeAcceleration);
        computeFluxes(timeStep);
        updateGasCells(timeStep);
        regressGrain();
        return timeStep;
    }

    // CFL condition: dt = C / max[(|u| + a)/dz + (|v| + a)/dr] [CFL], [Toro Ch. 6]
    public double updatePrimitives() {
        double maxSignalRate = 1e-30;
        for (int cell = 0; cell < grid.getTotalCellCount(); cell++) {
            if (!state.isGas(cell)) {
                continue;
            }
            setPrimitives(cell);
            double sound = propellant.soundSpeed(state.pressure[cell], state.density[cell]);
            double signalRate = (Math.abs(state.axialVelocity[cell]) + sound) / grid.getAxialCellSize()
                    + (Math.abs(state.radialVelocity[cell]) + sound) / grid.getRadialCellSize();
            maxSignalRate = Math.max(maxSignalRate, signalRate);
        }
        return COURANT_NUMBER / maxSignalRate;
    }

    private void setPrimitives(int cell) {
        state.axialVelocity[cell] = state.axialMomentum[cell] / state.density[cell];
        state.radialVelocity[cell] = state.radialMomentum[cell] / state.density[cell];
        double pressure = propellant.pressure(state.density[cell], state.axialMomentum[cell],
                state.radialMomentum[cell], state.totalEnergy[cell]);
        state.pressure[cell] = Math.max(pressure, MIN_PRESSURE);
    }

    // Gas produced: m_dot = rho_p A_b r [Sutton 12.1]
    private void burnPropellant(double timeStep, double timeAcceleration) {
        Arrays.fill(injectedMass, 0);
        Arrays.fill(burnedFraction, 0);
        burnArea = 0;

        for (int i = 0; i < grid.getAxialCellCount(); i++) {
            for (int j = 0; j < grid.getRadialCellCount(); j++) {
                int cell = grid.cellIndex(i, j);
                if (state.isGas(cell)) {
                    continue;
                }
                double fraction = state.propellantFraction[cell];
                double innerSq = Math.pow(j * grid.getRadialCellSize(), 2);
                double outerSq = Math.pow((j + 1) * grid.getRadialCellSize(), 2);

                int burningFaces = 0;
                for (int d = 0; d < 4; d++) {
                    int ni = i + AXIAL_STEP[d];
                    int nj = j + RADIAL_STEP[d];
                    if (!grid.isInside(ni, nj)) {
                        continue;
                    }
                    int neighbour = grid.cellIndex(ni, nj);
                    if (!state.isGas(neighbour)) {
                        continue;
                    }
                    double area;
                    if (RADIAL_STEP[d] == 0) {
                        area = grid.getAxialFaceArea(j);
                    } else {
                        double surfaceRadiusSq = RADIAL_STEP[d] < 0
                                ? outerSq - fraction * (outerSq - innerSq)
                                : innerSq + fraction * (outerSq - innerSq);
                        area = 2 * Math.PI * Math.sqrt(surfaceRadiusSq) * grid.getAxialCellSize();
                    }
                    faceVolume[burningFaces] = propellant.burnRate(state.pressure[neighbour]) * area * timeStep
                            * timeAcceleration;
                    faceNeighbour[burningFaces] = neighbour;
                    burningFaces++;
                    burnArea += area;
                }
                if (burningFaces == 0) {
                    continue;
                }

                double wantedVolume = 0;
                for (int f = 0; f < burningFaces; f++) {
                    wantedVolume += faceVolume[f];
                }
                double cellVolume = grid.getCellVolume(j);
                double scale = Math.min(1.0, fraction * cellVolume / wantedVolume);
                for (int f = 0; f < burningFaces; f++) {
                    injectedMass[faceNeighbour[f]] += propellant.getDensity() * faceVolume[f] * scale
                            / timeAcceleration;
                }
                burnedFraction[cell] = wantedVolume * scale / cellVolume;
            }
        }
    }

    // Finite-volume form: V dU/dt = -sum(F A) + sources [LeVeque Ch. 4], [Toro Ch.
    // 6]
    private void computeFluxes(double timeStep) {
        Arrays.fill(residual, 0);
        int axialCount = grid.getAxialCellCount();
        int radialCount = grid.getRadialCellCount();
        double[] f = riemann.flux;

        for (int i = 0; i <= axialCount; i++) {
            for (int j = 0; j < radialCount; j++) {
                double area = grid.getAxialFaceArea(j);
                int left = i > 0 ? grid.cellIndex(i - 1, j) : -1;
                int right = i < axialCount ? grid.cellIndex(i, j) : -1;
                boolean leftIsGas = left >= 0 && state.isGas(left);
                boolean rightIsGas = right >= 0 && state.isGas(right);

                if (leftIsGas && rightIsGas) {
                    riemann.hllc(state.density[left], state.axialVelocity[left], state.radialVelocity[left],
                            state.pressure[left],
                            state.density[right], state.axialVelocity[right], state.radialVelocity[right],
                            state.pressure[right]);
                    addFlux(left, -1, area, f[0], f[1], f[2], f[3]);
                    addFlux(right, +1, area, f[0], f[1], f[2], f[3]);
                } else if (leftIsGas && i == axialCount && j < grid.getThroatCellCount()) {
                    exhaustThroughThroat(left, j, area, timeStep);
                } else if (leftIsGas) {
                    addFlux(left, -1, area, 0, state.pressure[left], 0, 0);
                } else if (rightIsGas) {
                    addFlux(right, +1, area, 0, state.pressure[right], 0, 0);
                }
            }
        }

        for (int i = 0; i < axialCount; i++) {
            for (int j = 1; j <= radialCount; j++) {
                double area = grid.getRadialFaceArea(j);
                int inner = grid.cellIndex(i, j - 1);
                int outer = j < radialCount ? grid.cellIndex(i, j) : -1;
                boolean innerIsGas = state.isGas(inner);
                boolean outerIsGas = outer >= 0 && state.isGas(outer);

                if (innerIsGas && outerIsGas) {
                    riemann.hllc(state.density[inner], state.radialVelocity[inner], state.axialVelocity[inner],
                            state.pressure[inner],
                            state.density[outer], state.radialVelocity[outer], state.axialVelocity[outer],
                            state.pressure[outer]);
                    addFlux(inner, -1, area, f[0], f[2], f[1], f[3]);
                    addFlux(outer, +1, area, f[0], f[2], f[1], f[3]);
                } else if (innerIsGas) {
                    addFlux(inner, -1, area, 0, 0, state.pressure[inner], 0);
                } else if (outerIsGas) {
                    addFlux(outer, +1, area, 0, 0, state.pressure[outer], 0);
                }
            }
        }
    }

    private void addFlux(int cell, double sign, double area,
            double mass, double axialMomentum, double radialMomentum, double energy) {
        residual[4 * cell] += sign * mass * area;
        residual[4 * cell + 1] += sign * axialMomentum * area;
        residual[4 * cell + 2] += sign * radialMomentum * area;
        residual[4 * cell + 3] += sign * energy * area;
    }

    private void exhaustThroughThroat(int cell, int j, double area, double timeStep) {
        double pressure = state.pressure[cell];
        double density = state.density[cell];
        double u = state.axialVelocity[cell];
        double v = state.radialVelocity[cell];
        double k = propellant.getSpecificHeatRatio();
        double cp = propellant.getSpecificHeatCp();

        double temperature = propellant.temperature(pressure, density);
        double velocityToNozzle = Math.max(u, 0);
        // Stagnation state: T0 = T + u^2/(2 cp), p0 = p (T0/T)^(k/(k-1)) [Anderson Ch.
        // 3], [Sutton 3.2]
        double stagnationTemperature = temperature + 0.5 * velocityToNozzle * velocityToNozzle / cp;
        double stagnationPressure = pressure * Math.pow(stagnationTemperature / temperature, k / (k - 1));

        double massFlux = nozzle.throatMassFlux(stagnationPressure, stagnationTemperature, propellant, ambientPressure);
        double maxMassFlux = 0.5 * density * grid.getCellVolume(j) / (area * timeStep);
        massFlux = Math.min(massFlux, maxMassFlux);

        double energyPerKg = cp * temperature + 0.5 * (u * u + v * v);
        addFlux(cell, -1, area, massFlux, massFlux * u + pressure, massFlux * v, massFlux * energyPerKg);
        totalMassExhausted += massFlux * area * timeStep;
    }

    private void updateGasCells(double timeStep) {
        double ringSourceFactor = 2 * Math.PI * grid.getAxialCellSize() * grid.getRadialCellSize();
        double injectedEnthalpy = propellant.getSpecificHeatCp() * propellant.getFlameTemperature();
        double minInternalEnergy = MIN_PRESSURE / (propellant.getSpecificHeatRatio() - 1);

        for (int cell = 0; cell < grid.getTotalCellCount(); cell++) {
            if (!state.isGas(cell)) {
                continue;
            }
            int j = cell % grid.getRadialCellCount();
            residual[4 * cell + 2] += state.pressure[cell] * ringSourceFactor;
            residual[4 * cell] += injectedMass[cell] / timeStep;
            residual[4 * cell + 3] += injectedMass[cell] / timeStep * injectedEnthalpy;

            // Forward-Euler update U_new = U + dt/V * residual [LeVeque Ch. 4]
            double scale = timeStep / grid.getCellVolume(j);
            state.density[cell] += scale * residual[4 * cell];
            state.axialMomentum[cell] += scale * residual[4 * cell + 1];
            state.radialMomentum[cell] += scale * residual[4 * cell + 2];
            state.totalEnergy[cell] += scale * residual[4 * cell + 3];

            state.density[cell] = Math.max(state.density[cell], MIN_DENSITY);
            double kineticEnergy = 0.5 * (state.axialMomentum[cell] * state.axialMomentum[cell]
                    + state.radialMomentum[cell] * state.radialMomentum[cell]) / state.density[cell];
            state.totalEnergy[cell] = Math.max(state.totalEnergy[cell], kineticEnergy + minInternalEnergy);
        }
    }

    private void regressGrain() {
        int radialCount = grid.getRadialCellCount();
        int openedCount = 0;
        for (int cell = 0; cell < grid.getTotalCellCount(); cell++) {
            if (burnedFraction[cell] <= 0) {
                continue;
            }
            state.propellantFraction[cell] -= burnedFraction[cell];
            state.propellantVolume -= burnedFraction[cell] * grid.getCellVolume(cell % radialCount);
            if (state.propellantFraction[cell] <= 1e-9) {
                state.propellantFraction[cell] = 0;
                openedCells[openedCount++] = cell;
                justOpened[cell] = true;
            }
        }

        for (int pass = 0; pass < 4; pass++) {
            for (int q = 0; q < openedCount; q++) {
                int cell = openedCells[q];
                if (justOpened[cell]) {
                    fillFromNeighbours(cell);
                }
            }
        }
        for (int q = 0; q < openedCount; q++) {
            int cell = openedCells[q];
            if (justOpened[cell]) {
                double ambientDensity = propellant.gasDensity(ambientPressure, ambientTemperature);
                state.density[cell] = ambientDensity;
                state.axialMomentum[cell] = 0;
                state.radialMomentum[cell] = 0;
                state.totalEnergy[cell] = propellant.totalEnergy(ambientDensity, 0, 0, ambientPressure);
                justOpened[cell] = false;
                setPrimitives(cell);
            }
        }
    }

    private void fillFromNeighbours(int cell) {
        int i = cell / grid.getRadialCellCount();
        int j = cell % grid.getRadialCellCount();
        int count = 0;
        double density = 0, axialMomentum = 0, radialMomentum = 0, energy = 0;
        for (int d = 0; d < 4; d++) {
            int ni = i + AXIAL_STEP[d];
            int nj = j + RADIAL_STEP[d];
            if (!grid.isInside(ni, nj)) {
                continue;
            }
            int neighbour = grid.cellIndex(ni, nj);
            if (state.isGas(neighbour) && !justOpened[neighbour]) {
                density += state.density[neighbour];
                axialMomentum += state.axialMomentum[neighbour];
                radialMomentum += state.radialMomentum[neighbour];
                energy += state.totalEnergy[neighbour];
                count++;
            }
        }
        if (count > 0) {
            state.density[cell] = density / count;
            state.axialMomentum[cell] = axialMomentum / count;
            state.radialMomentum[cell] = radialMomentum / count;
            state.totalEnergy[cell] = energy / count;
            justOpened[cell] = false;
            setPrimitives(cell);
        }
    }

    public double getBurnArea() {
        return burnArea;
    }

    public double getTotalMassExhausted() {
        return totalMassExhausted;
    }
}
