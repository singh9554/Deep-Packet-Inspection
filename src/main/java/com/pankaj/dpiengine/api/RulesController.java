package com.pankaj.dpiengine.api;

import com.pankaj.dpiengine.rule.RuleService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rules")
public class RulesController {

    private final RuleService ruleService;

    public RulesController(RuleService ruleService) {
        this.ruleService = ruleService;
    }

    @GetMapping
    public List<RuleResponse> listRules() {
        return ruleService.getAllRules().stream().map(RuleResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RuleResponse createRule(@RequestBody CreateRuleRequest request) {
        return RuleResponse.from(ruleService.createRule(request.type(), request.value(), request.description()));
    }

    @PatchMapping("/{ruleId}")
    public RuleResponse updateRule(@PathVariable UUID ruleId, @RequestBody UpdateRuleRequest request) {
        return RuleResponse.from(ruleService.updateRule(ruleId, request.value(), request.enabled(), request.description()));
    }

    @DeleteMapping("/{ruleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRule(@PathVariable UUID ruleId) {
        ruleService.deleteRule(ruleId);
    }
}
