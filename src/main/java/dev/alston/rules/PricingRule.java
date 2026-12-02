package dev.alston.rules;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * One pricing rule: loans whose credit score and loan-to-value (LTV) fall inside
 * both bands are charged {@code rateBps} basis points of premium.
 * Bands are inclusive on the low end and exclusive on the high end: [min, max).
 *
 * Field-level guardrails (ranges) are checked by Bean Validation; cross-field and
 * cross-rule guardrails (min &lt; max, no overlaps) live in {@link RuleService}.
 */
public record PricingRule(
        @NotBlank String name,
        @Min(300) @Max(850) int minScore,
        @Min(300) @Max(851) int maxScore,
        @Min(0) @Max(97) int minLtv,
        @Min(1) @Max(98) int maxLtv,
        @Min(0) @Max(500) int rateBps
) {
    boolean matches(Loan loan) {
        return loan.score() >= minScore && loan.score() < maxScore
            && loan.ltv() >= minLtv && loan.ltv() < maxLtv;
    }

    boolean overlaps(PricingRule other) {
        return minScore < other.maxScore && other.minScore < maxScore
            && minLtv < other.maxLtv && other.minLtv < maxLtv;
    }

    /** A loan to price. */
    public record Loan(String id, int score, int ltv) {}
}
