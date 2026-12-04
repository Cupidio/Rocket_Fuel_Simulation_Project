public class RiemannSolver {

    public final double[] flux = new double[4];

    private final double k;

    public RiemannSolver(double specificHeatRatio) {
        this.k = specificHeatRatio;
    }

    // HLLC approximate Riemann solver   [Toro94], [Toro 10.4]
    public void hllc(double densityL, double normalL, double tangentialL, double pressureL,
                     double densityR, double normalR, double tangentialR, double pressureR) {
        double soundL  = Math.sqrt(k * pressureL / densityL);
        double soundR  = Math.sqrt(k * pressureR / densityR);
        double energyL = pressureL / (k - 1) + 0.5 * densityL * (normalL * normalL + tangentialL * tangentialL);
        double energyR = pressureR / (k - 1) + 0.5 * densityR * (normalR * normalR + tangentialR * tangentialR);

        // Direct wave-speed estimates S_L = min(u_L - a_L, u_R - a_R), S_R = max(u_L + a_L, u_R + a_R)   [Davis], [Toro 10.5.1]
        double waveL = Math.min(normalL - soundL, normalR - soundR);
        double waveR = Math.max(normalL + soundL, normalR + soundR);
        double massL = densityL * (waveL - normalL);
        double massR = densityR * (waveR - normalR);
        // Contact speed S* = (p_R - p_L + rho_L u_L (S_L - u_L) - rho_R u_R (S_R - u_R))
        //                   / (rho_L (S_L - u_L) - rho_R (S_R - u_R))   [Toro 10.5]
        double contactWave = (pressureR - pressureL + normalL * massL - normalR * massR) / (massL - massR);

        if (waveL >= 0) {
            physicalFlux(densityL, normalL, tangentialL, pressureL, energyL);
        } else if (waveR <= 0) {
            physicalFlux(densityR, normalR, tangentialR, pressureR, energyR);
        } else if (contactWave >= 0) {
            starFlux(densityL, normalL, tangentialL, pressureL, energyL, waveL, massL, contactWave);
        } else {
            starFlux(densityR, normalR, tangentialR, pressureR, energyR, waveR, massR, contactWave);
        }
    }

    private void physicalFlux(double density, double normal, double tangential, double pressure, double energy) {
        flux[0] = density * normal;
        flux[1] = density * normal * normal + pressure;
        flux[2] = density * normal * tangential;
        flux[3] = (energy + pressure) * normal;
    }

    // Flux of one side corrected across its outer wave to the "star" state next to the contact:
    // F*_K = F_K + S_K (U*_K - U_K)   [Toro 10.4]
    private void starFlux(double density, double normal, double tangential, double pressure, double energy,
                          double wave, double massRate, double contactWave) {
        physicalFlux(density, normal, tangential, pressure, energy);
        double factor = massRate / (wave - contactWave);
        double starDensity    = factor;
        double starNormal     = factor * contactWave;
        double starTangential = factor * tangential;
        double starEnergy     = factor * (energy / density + (contactWave - normal) * (contactWave + pressure / massRate));
        flux[0] += wave * (starDensity    - density);
        flux[1] += wave * (starNormal     - density * normal);
        flux[2] += wave * (starTangential - density * tangential);
        flux[3] += wave * (starEnergy     - energy);
    }
}
