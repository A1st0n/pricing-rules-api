package dev.alston.rules;

import dev.alston.rules.PricingRule.Loan;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Holds two rule sets: the live "champion" and a draft "challenger" that business
 * users edit. Challenger changes are evaluated against the champion on real loans
 * before an admin promotes them.
 */
@Service
public class RuleService {

    // ponytail: in-memory lists behind one lock; swap for a database (and per-set locks) when rules must survive restarts.
    private List<PricingRule> champion = new ArrayList<>(List.of(
            new PricingRule("prime-low-ltv", 740, 851, 0, 80, 20),
            new PricingRule("prime-high-ltv", 740, 851, 80, 98, 45),
            new PricingRule("near-prime-low-ltv", 620, 740, 0, 80, 60),
            new PricingRule("near-prime-high-ltv", 620, 740, 80, 98, 110)
    ));
    private List<PricingRule> challenger = new ArrayList<>(champion);

    public synchronized List<PricingRule> champion() { return List.copyOf(champion); }

    public synchronized List<PricingRule> challenger() { return List.copyOf(challenger); }

    /** Guardrails: bands must be non-empty and must not overlap an existing challenger rule. */
    public synchronized void addToChallenger(PricingRule rule) {
        if (rule.minScore() >= rule.maxScore()) throw new IllegalArgumentException("minScore must be below maxScore");
        if (rule.minLtv() >= rule.maxLtv()) throw new IllegalArgumentException("minLtv must be below maxLtv");
        for (PricingRule existing : challenger) {
            if (existing.name().equals(rule.name())) throw new IllegalArgumentException("duplicate rule name: " + rule.name());
            if (existing.overlaps(rule)) throw new IllegalArgumentException("overlaps rule: " + existing.name());
        }
        challenger.add(rule);
    }

    public synchronized void removeFromChallenger(String name) {
        if (!challenger.removeIf(r -> r.name().equals(name))) throw new IllegalArgumentException("no rule named " + name);
    }

    /** Admin-only. Refuses to promote a challenger that would leave a champion-priced loan unpriced. */
    public synchronized void promote(List<Loan> sampleLoans) {
        for (Loan loan : sampleLoans) {
            if (price(champion, loan) != null && price(challenger, loan) == null) {
                throw new IllegalArgumentException("challenger leaves loan " + loan.id() + " unpriced");
            }
        }
        champion = new ArrayList<>(challenger);
    }

    /** Premium in basis points, or null when no rule matches (an unpriced loan). */
    static Integer price(List<PricingRule> rules, Loan loan) {
        for (PricingRule rule : rules) {
            if (rule.matches(loan)) return rule.rateBps();
        }
        return null;
    }

    /** Prices every loan under both rule sets and reports what would change. */
    public Comparison compare(List<Loan> loans) {
        List<PricingRule> champ = champion();
        List<PricingRule> chall = challenger();

        long t0 = System.nanoTime();
        List<Integer> champRates = loans.stream().map(l -> price(champ, l)).toList();
        long t1 = System.nanoTime();
        List<Integer> challRates = loans.stream().map(l -> price(chall, l)).toList();
        long t2 = System.nanoTime();

        List<Diff> diffs = new ArrayList<>();
        for (int i = 0; i < loans.size(); i++) {
            if (!Objects.equals(champRates.get(i), challRates.get(i))) {
                diffs.add(new Diff(loans.get(i).id(), champRates.get(i), challRates.get(i)));
            }
        }
        long unpricedChamp = champRates.stream().filter(Objects::isNull).count();
        long unpricedChall = challRates.stream().filter(Objects::isNull).count();
        return new Comparison(loans.size(), diffs.size(), unpricedChamp, unpricedChall,
                (t1 - t0) / 1_000, (t2 - t1) / 1_000, diffs);
    }

    public record Diff(String loanId, Integer championBps, Integer challengerBps) {}

    public record Comparison(int loans, int changed, long unpricedChampion, long unpricedChallenger,
                             long championMicros, long challengerMicros, List<Diff> diffs) {}
}
