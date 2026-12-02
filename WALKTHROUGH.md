# Walkthrough (read this before any interview)

You need to be able to explain every line. Read the files in this order and answer the
questions out loud.

## 1. `PricingRule.java` (Java records + Bean Validation)
- A `record` is an immutable data class: the compiler generates the constructor,
  getters (`name()`, not `getName()`), `equals`, `hashCode`, `toString`.
- `@Min`, `@Max`, `@NotBlank` are **Bean Validation** annotations. They only run because
  the controller says `@Valid`. A failure returns 400 automatically.
- Bands are `[min, max)`: inclusive low, exclusive high. That is why `maxScore` allows 851.
- `overlaps`: two ranges overlap when each one starts before the other ends. Two bands
  overlap only if BOTH the score ranges and the LTV ranges overlap.
- **Q:** Why can't `@Min/@Max` catch `minScore >= maxScore`? (They check one field at a time.)

## 2. `RuleService.java` (business logic, OOP, concurrency)
- `@Service` makes Spring create one instance and inject it where needed (**dependency
  injection**). The controller never calls `new RuleService()`.
- `synchronized` methods share one lock, so two users editing the challenger at once
  can't corrupt the list. **Q:** Why does `compare` copy both lists first? (So it works on
  a consistent snapshot without holding the lock while pricing.)
- `List.copyOf` returns an unmodifiable copy so callers can't change internal state
  (**encapsulation**).
- `price` returns `Integer`, not `int`, so it can return `null` for "no rule matched".
- **Q:** What is champion/challenger? (Run the new version beside the live one on the
  same inputs, measure the difference, and promote only with evidence.)

## 3. `RuleController.java` (REST)
- `@RestController` + `@RequestMapping("/rules")`: every method is an HTTP endpoint that
  returns JSON. Jackson converts records to and from JSON.
- `@ExceptionHandler` turns guardrail failures (`IllegalArgumentException`) into a 400
  with a readable message instead of a 500.
- **Q:** Which status codes does this API use and why? (200, 201 Created, 204 No Content,
  400 bad rule, 401 not logged in, 403 wrong role.)

## 4. `SecurityConfig.java` (Spring Security, RBAC)
- The `SecurityFilterChain` runs before every request. Rules are checked **top to bottom**,
  so `/rules/promote` must come before the general `/rules/**` rule.
- `hasRole("ADMIN")` checks the authority `ROLE_ADMIN`; `.roles("ADMIN")` adds that prefix.
- CSRF is off because this is a stateless JSON API with no browser cookies.
- **Q:** How would this change with Okta? (Replace `httpBasic` + in-memory users with
  `oauth2ResourceServer().jwt()`, map Okta groups to roles. The `authorizeHttpRequests`
  rules stay the same.)

## 5. `RulesApiTest.java` (testing)
- `@SpringBootTest` + `MockMvc` start the real app and send fake HTTP requests, so the
  tests cover security, validation, and JSON together.
- `@DirtiesContext(AFTER_EACH_TEST_METHOD)` gives every test fresh seeded rules, since the
  service holds state. The cost is slower tests. **Q:** How would you make this faster?
  (Add a `reset()` method or move state into a repository you can clear.)

## Practice tasks (do these yourself, ~1 hour)
1. Add `GET /rules/challenger/{name}` that returns 404 when the rule doesn't exist.
2. Add a guardrail: `rateBps` may not change more than 50 bps from the champion rule with
   the same name. Write the test first.
3. Add an `averageDeltaBps` field to `Comparison`.

Doing these yourself is what makes "built a Java/Spring Boot service" true in an interview.
