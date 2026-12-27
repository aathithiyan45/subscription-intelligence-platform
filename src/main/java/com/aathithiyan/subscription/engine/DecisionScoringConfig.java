package com.aathithiyan.subscription.engine;

/**
 * Thread-safe Singleton (Bill Pugh static holder pattern) that centralizes
 * scoring weights and optimization tier thresholds for {@link DecisionEngine}.
 */
public final class DecisionScoringConfig {

    private final double overlapWeight = 35.0;
    private final double neverUsedWeight = 40.0;
    private final double inefficientWeight = 30.0;
    private final double underutilizedWeight = 15.0;
    private final double highRiskWeight = 25.0;
    private final double mediumRiskWeight = 10.0;
    private final double maxScore = 100.0;
    private final double highTierThreshold = 60.0;
    private final double mediumTierThreshold = 35.0;

    private DecisionScoringConfig() {
        // Guard against reflection-based instantiation
        if (Holder.INSTANCE != null) {
            throw new IllegalStateException("DecisionScoringConfig instance already exists");
        }
    }

    private static final class Holder {
        private static final DecisionScoringConfig INSTANCE = new DecisionScoringConfig();
    }

    /**
     * Returns the single shared instance of {@link DecisionScoringConfig}.
     */
    public static DecisionScoringConfig getInstance() {
        return Holder.INSTANCE;
    }

    public double getOverlapWeight() {
        return overlapWeight;
    }

    public double getNeverUsedWeight() {
        return neverUsedWeight;
    }

    public double getInefficientWeight() {
        return inefficientWeight;
    }

    public double getUnderutilizedWeight() {
        return underutilizedWeight;
    }

    public double getHighRiskWeight() {
        return highRiskWeight;
    }

    public double getMediumRiskWeight() {
        return mediumRiskWeight;
    }

    public double getMaxScore() {
        return maxScore;
    }

    public double getHighTierThreshold() {
        return highTierThreshold;
    }

    public double getMediumTierThreshold() {
        return mediumTierThreshold;
    }

    public OptimizationTier resolveTier(double score) {
        if (score >= highTierThreshold) {
            return OptimizationTier.HIGH;
        }
        if (score >= mediumTierThreshold) {
            return OptimizationTier.MEDIUM;
        }
        return OptimizationTier.LOW;
    }
}
