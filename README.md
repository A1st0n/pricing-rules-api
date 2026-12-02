# Pricing Rules API

A small Spring Boot service for mortgage-insurance pricing rules. Business users edit a
draft ("challenger") rule set, compare it against the live ("champion") set on real loans,
and an admin promotes it only if it passes guardrails.

**Java 21 · Spring Boot 3.3 · Spring Security · Bean Validation · JUnit 5 / MockMvc · Maven**

## What it does

| Feature | Where |
|---|---|
| Rules map a credit-score band and an LTV band to a premium in basis points | `PricingRule.java` |
| Role-based access: VIEWER reads, AUTHOR edits the challenger, ADMIN promotes | `SecurityConfig.java` |
| Guardrails: field ranges, non-empty bands, no overlapping rules, no duplicate names | `PricingRule.java`, `RuleService.addToChallenger` |
| Champion/challenger comparison: which loans change price, unpriced counts, timing | `RuleService.compare` |
| Promotion refuses a challenger that would leave a currently priced loan unpriced | `RuleService.promote` |
| 9 tests covering access, guardrails, comparison, and promotion | `RulesApiTest.java` |

## Run it

```bash
mvn test                # 9 tests
mvn spring-boot:run     # serves on http://localhost:8080
```

Demo users (username = password): `viewer`, `author`, `admin`.

```bash
# Read the live rules
curl -u viewer:viewer localhost:8080/rules/champion

# Add a subprime rule to the draft
curl -u author:author -H 'Content-Type: application/json' localhost:8080/rules/challenger \
  -d '{"name":"subprime","minScore":300,"maxScore":620,"minLtv":0,"maxLtv":98,"rateBps":150}'

# See what would change
curl -u author:author -H 'Content-Type: application/json' localhost:8080/rules/compare \
  -d '[{"id":"a","score":760,"ltv":70},{"id":"c","score":580,"ltv":85}]'

# Ship it (admin only)
curl -u admin:admin -H 'Content-Type: application/json' localhost:8080/rules/promote \
  -d '[{"id":"a","score":760,"ltv":70},{"id":"c","score":580,"ltv":85}]'
```

## Design trade-offs

- **In-memory rule sets behind one lock.** Simple and correct for a demo; a real system
  needs a database so rules survive restarts, plus an audit log of who promoted what.
- **First matching rule wins, and overlaps are rejected on write.** Rejecting overlaps
  keeps pricing unambiguous, so rule order never changes a price.
- **HTTP Basic with in-memory users.** Stands in for an identity provider. With Okta
  (OIDC), the three roles would map to Okta groups and the filter chain stays the same.
- **Promotion checks coverage, not price changes.** A challenger may change prices (that
  is the point), but it may not silently stop pricing a loan the champion priced.
