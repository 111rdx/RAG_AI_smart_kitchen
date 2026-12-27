package com.ruoyi.supply;

import com.ruoyi.common.core.domain.AjaxResult;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

import static com.ruoyi.supply.SupplyActor.current;
import static com.ruoyi.supply.SupplyTypes.*;

@RestController
@RequestMapping("/supply")
@RequiredArgsConstructor
public class SupplyController {
    private final SupplyService service;
    private final SupplyCatalogs catalogs;
    private final SupplyAgent agent;
    private final SupplyBindings bindings;
    private final SupplySafety safety;

    @GetMapping("/safety/config")
    public AjaxResult safetyConfig() {
        current();
        return AjaxResult.success(safety.config());
    }

    public record PublicLookup(String sourceCode, String targetCode) {}

    @PostMapping("/safety/preview")
    public AjaxResult preview(@RequestBody PublicLookup body) {
        var user = current();
        var result = SupplyAnalyzer.analyze(service.workspace(user).catalog(), body.sourceCode(), body.targetCode());
        return AjaxResult.success(safety.preview(result, user.id()));
    }

    @PostMapping("/agent")
    public AjaxResult agent(@RequestBody Question body) {
        return AjaxResult.success(agent.ask(current(), body.question()));
    }

    @GetMapping("/bindings")
    public AjaxResult bindings() {
        return AjaxResult.success(bindings.list(current()));
    }

    @PutMapping("/bindings")
    public AjaxResult bind(@RequestBody SupplyBindings.Selection input) {
        bindings.bind(current(), input, false);
        return AjaxResult.success();
    }

    @DeleteMapping("/bindings")
    public AjaxResult unbind(@RequestBody SupplyBindings.Selection input) {
        bindings.bind(current(), input, true);
        return AjaxResult.success();
    }

    public record Edit(long revision, Catalog catalog) {}
    public record Submit(String ticket, String comment, boolean safetyAcknowledged) {}
    public record Question(String question) {}

    @PostMapping("/ask")
    public AjaxResult ask(@RequestBody Question body) {
        return AjaxResult.success(SupplyAssistant.ask(service.workspace(current()).catalog(), body.question()));
    }

    @GetMapping("/candidates")
    public AjaxResult candidates(@RequestParam String sourceCode) {
        return AjaxResult.success(SupplyAnalyzer.candidates(service.workspace(current()).catalog(), sourceCode));
    }

    @GetMapping("/evaluation/demo")
    public AjaxResult benchmark() {
        current();
        var cases = SupplyEvaluation.demoCases();
        return AjaxResult.success(Map.of("cases", cases, "result", SupplyEvaluation.evaluate(catalogs.sample(), cases)));
    }

    @PostMapping("/evaluation")
    public AjaxResult evaluate(@RequestBody List<SupplyEvaluation.Case> cases) {
        return AjaxResult.success(SupplyEvaluation.evaluate(service.workspace(current()).catalog(), cases));
    }

    @GetMapping("/workspace")
    public AjaxResult workspace() {
        return AjaxResult.success(service.workspace(current()));
    }

    @PostMapping("/demo")
    public AjaxResult startDemo() {
        return AjaxResult.success(service.demo(current(), true));
    }

    @PostMapping("/exit-demo")
    public AjaxResult stopDemo() {
        return AjaxResult.success(service.demo(current(), false));
    }

    @PutMapping("/catalog")
    public AjaxResult save(@RequestBody JsonNode input) {
        var actor = current();
        actor.require("EDIT");
        Edit body = catalogs.readEdit(input);
        return AjaxResult.success(service.edit(actor, body.revision(), body.catalog()));
    }

    @PostMapping("/analyze")
    public AjaxResult analyze(@RequestBody AnalyzeRequest query) {
        return AjaxResult.success(service.analyze(current(), query));
    }

    @PostMapping("/changes")
    public AjaxResult submit(@RequestBody Submit body) {
        return AjaxResult.success(service.apply(current(), body.ticket(), body.comment(), body.safetyAcknowledged()));
    }

    @GetMapping("/changes")
    public AjaxResult changes() {
        return AjaxResult.success(service.list(current()));
    }

    @PostMapping("/changes/{id}/decision")
    public AjaxResult decide(@PathVariable long id, @RequestBody Decision body) {
        return AjaxResult.success(service.decide(current(), id, body));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public AjaxResult invalid(IllegalArgumentException error) {
        return AjaxResult.error(error.getMessage());
    }
}
