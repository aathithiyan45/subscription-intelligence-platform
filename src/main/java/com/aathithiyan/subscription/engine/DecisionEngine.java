package com.aathithiyan.subscription.engine;

import com.aathithiyan.subscription.entity.Subscription;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class DecisionEngine {

    private final OverlapDetector overlapDetector = OverlapDetector.getInstance();
    private final PriceHikeRiskEvaluator riskEvaluator = PriceHikeRiskEvaluator.getInstance();
    private final UsageEfficiencyEvaluator efficiencyEvaluator = UsageEfficiencyEvaluator.getInstance();

    private DecisionEngine() {
    }

    private static final class Holder {
        private static final DecisionEngine INSTANCE = new DecisionEngine();
    }

    public static DecisionEngine getInstance() {
        return Holder.INSTANCE;
    }
    private final DecisionScoringConfig scoringConfig = DecisionScoringConfig.getInstance();

    public record OpportunityResult(
            Subscription subscription,
            OptimizationTier opportunityTier,
            double score,
            BigDecimal estimatedAnnualSavings,
            List<String> reasons,
            String suggestedAction
    ) {}

    public List<OpportunityResult> evaluateOpportunities(
            List<Subscription> subscriptions,
            List<PriceHikeRiskEvaluator.RiskResult> riskResults,
            LocalDateTime currentTime) {

        if (subscriptions == null || subscriptions.isEmpty()) {
            return Collections.emptyList();
        }

        List<OverlapDetector.OverlapResult> overlapResults = overlapDetector.detectOverlaps(subscriptions);
        List<OpportunityResult> opportunities = new ArrayList<>();

        for (Subscription sub : subscriptions) {
            boolean hasOverlap = overlapResults.stream()
                    .anyMatch(o -> o.category() == sub.getCategory());

            PriceHikeRiskEvaluator.RiskResult riskRes = riskResults.stream()
                    .filter(r -> r.subscription().getId().equals(sub.getId()))
                    .findFirst()
                    .orElseGet(() -> riskEvaluator.evaluateRisk(sub, Collections.emptyList()));

            UsageEfficiencyEvaluator.EfficiencyResult effRes = efficiencyEvaluator.evaluateEfficiency(sub, currentTime);

            double score = 0.0;
            List<String> reasons = new ArrayList<>();

            // Signal 1: Overlap
            if (hasOverlap) {
                score += scoringConfig.getOverlapWeight();
                reasons.add("Category '" + sub.getCategory() + "' has multiple redundant active subscriptions.");
            }

            // Signal 2: Usage Efficiency
            if (effRes.efficiencyTier() == EfficiencyTier.NEVER_USED) {
                score += scoringConfig.getNeverUsedWeight();
                reasons.add("Subscription has never been used.");
            } else if (effRes.efficiencyTier() == EfficiencyTier.INEFFICIENT) {
                score += scoringConfig.getInefficientWeight();
                reasons.add("Subscription has not been used for over 60 days.");
            } else if (effRes.efficiencyTier() == EfficiencyTier.UNDERUTILIZED) {
                score += scoringConfig.getUnderutilizedWeight();
                reasons.add("Subscription has not been used for over 30 days.");
            }

            // Signal 3: Price Hike Risk
            if (riskRes.riskTier() == RiskTier.HIGH) {
                score += scoringConfig.getHighRiskWeight();
                reasons.add("Price hike risk is HIGH (escalated >20% or multiple price increases).");
            } else if (riskRes.riskTier() == RiskTier.MEDIUM) {
                score += scoringConfig.getMediumRiskWeight();
                reasons.add("Price hike risk is MEDIUM (price increases detected).");
            }

            score = Math.min(scoringConfig.getMaxScore(), score);

            OptimizationTier tier = scoringConfig.resolveTier(score);

            BigDecimal monthlyPrice = overlapDetector.normalizeMonthlyPrice(sub);
            BigDecimal estimatedAnnualSavings = BigDecimal.ZERO;

            if (tier == OptimizationTier.HIGH) {
                estimatedAnnualSavings = monthlyPrice.multiply(new BigDecimal("12")).setScale(2, RoundingMode.HALF_UP);
            }

            String action;
            if (tier == OptimizationTier.HIGH) {
                action = "Cancel or downgrade subscription to save $" + estimatedAnnualSavings + "/year.";
            } else if (tier == OptimizationTier.MEDIUM) {
                action = "Review usage and evaluate lower-tier alternative plans.";
            } else {
                action = "Keep subscription — current utilization and price risk are optimal.";
            }

            opportunities.add(new OpportunityResult(sub, tier, score, estimatedAnnualSavings, reasons, action));
        }

        // Sort highest opportunity score first
        opportunities.sort((a, b) -> Double.compare(b.score(), a.score()));
        return opportunities;
    }
}
