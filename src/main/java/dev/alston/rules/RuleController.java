package dev.alston.rules;

import dev.alston.rules.PricingRule.Loan;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/rules")
public class RuleController {

    private final RuleService service;

    public RuleController(RuleService service) {
        this.service = service;
    }

    @GetMapping("/champion")
    public List<PricingRule> champion() { return service.champion(); }

    @GetMapping("/challenger")
    public List<PricingRule> challenger() { return service.challenger(); }

    @PostMapping("/challenger")
    @ResponseStatus(HttpStatus.CREATED)
    public void add(@Valid @RequestBody PricingRule rule) { service.addToChallenger(rule); }

    @DeleteMapping("/challenger/{name}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable String name) { service.removeFromChallenger(name); }

    @PostMapping("/compare")
    public RuleService.Comparison compare(@RequestBody List<Loan> loans) { return service.compare(loans); }

    @PostMapping("/promote")
    public void promote(@RequestBody List<Loan> sampleLoans) { service.promote(sampleLoans); }

    /** Guardrail violations come back as 400 with the reason, not a 500. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRule(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
    }
}
