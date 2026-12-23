package com.xxsx.earth.chemistry;

/**
 * Pure stoichiometric, pH, distillation, electrolysis, and hydrometallurgical yield math.
 */
public final class ChemistryMath {
    private ChemistryMath() {}

    public enum AcidityClass {
        STRONG_ACID, WEAK_ACID, NEUTRAL, WEAK_ALKALI, STRONG_ALKALI
    }

    public static AcidityClass classifyPh(double ph) {
        if (ph < 3.0) return AcidityClass.STRONG_ACID;
        if (ph < 6.4) return AcidityClass.WEAK_ACID;
        if (ph <= 7.6) return AcidityClass.NEUTRAL;
        if (ph <= 11.0) return AcidityClass.WEAK_ALKALI;
        return AcidityClass.STRONG_ALKALI;
    }

    /**
     * Computes refined metal powder yield from raw ore via acid leaching or electrolysis.
     * Acid leaching gives higher yield when heated above 50C.
     */
    public static int computeRefiningYield(boolean isLeaching, double tempCelsius, boolean hasCatalyst) {
        int base = isLeaching ? 3 : 2;
        if (tempCelsius >= 80.0 && isLeaching) {
            base += 1;
        }
        if (hasCatalyst) {
            base += 1;
        }
        return Math.min(5, base);
    }

    /**
     * Computes distillation efficiency (0.0 to 1.0) based on thermal source temperature.
     */
    public static double distillationEfficiency(double heatTempCelsius) {
        if (heatTempCelsius < 100.0) return 0.0;
        if (heatTempCelsius >= 600.0) return 1.0;
        return Math.round(((heatTempCelsius - 100.0) / 500.0) * 100.0) / 100.0;
    }

    /**
     * Neutralization exothermic energy release (kJ) proportional to neutralized molar amount.
     */
    public static double neutralizationEnthalpyKj(double molesAcid, double molesAlkali) {
        double reacted = Math.max(0.0, Math.min(molesAcid, molesAlkali));
        return Math.round(reacted * 57.3 * 100.0) / 100.0;
    }

    public static int computeLeachingYield(boolean hasAcidCharge, boolean hasCatalystBoost) {
        if (!hasAcidCharge) return 0;
        return hasCatalystBoost ? 3 : 2;
    }

    public static final long ELECTROLYSIS_EOU_PER_TICK = 4L;

    /**
     * Validates whether an adjacent EnergyStorage can honestly supply electrical power to an Electrolysis Cell.
     * Rejects non-extractable sinks (e.g. Ore Crusher buffers) and storages below the 4 EOU/tick threshold.
     */
    public static boolean canSupplyElectrolysisPower(boolean isElectricalType, boolean canExtract, long storedEou) {
        return isElectricalType && canExtract && storedEou >= ELECTROLYSIS_EOU_PER_TICK;
    }
}
