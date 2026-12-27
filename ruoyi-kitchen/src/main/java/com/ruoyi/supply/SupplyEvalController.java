package com.ruoyi.supply;

import com.fasterxml.jackson.databind.JsonNode;
import com.ruoyi.common.core.domain.AjaxResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import static com.ruoyi.supply.SupplyActor.current;
import static com.ruoyi.supply.SupplyEvalService.*;

@RestController
@RequestMapping("/supply/evaluation/center")
@RequiredArgsConstructor
public class SupplyEvalController {
    private final SupplyEvalService service;
    private final EvalRepository repo;
    private final EvalDocument documents;

    @PostMapping("/document/preview")
    public AjaxResult document(@RequestParam("file") MultipartFile file,
                               @RequestParam(defaultValue="false") boolean lines) {
        current();
        return AjaxResult.success(documents.extract(file, lines));
    }

    @GetMapping(value="/document/template", produces="application/vnd.openxmlformats-officedocument.wordprocessingml.document")
    public byte[] template() throws IOException {
        current();
        return EvalDocument.template();
    }

    @GetMapping public AjaxResult center() { return AjaxResult.success(service.center(current())); }
    @GetMapping("/books/{id}") public AjaxResult book(@PathVariable String id) {
        return AjaxResult.success(service.get(current(), id));
    }
    @PostMapping("/books") public AjaxResult save(@RequestBody Edit edit) {
        return AjaxResult.success(service.save(current(), edit));
    }
    @PostMapping("/books/{id}/lock") public AjaxResult lock(@PathVariable String id, @RequestParam int version) {
        return AjaxResult.success(service.lock(current(), id, version));
    }
    @PostMapping("/proposals") public AjaxResult propose(@RequestBody Proposal p) {
        return AjaxResult.success(service.propose(current(), p));
    }
    @PostMapping("/excel/import") public AjaxResult upload(@RequestParam("file") MultipartFile file) throws IOException {
        current();
        EvalCase.require(file.getSize()<=2097152, "请选择 2 MB 以内的工作簿");
        return AjaxResult.success(service.parse(EvalExcel.parse(file.getBytes())));
    }
    @PostMapping(value="/excel/export", produces="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public byte[] export(@RequestBody JsonNode input) {
        current();
        return EvalExcel.export(service.parse(input));
    }
    @PostMapping("/preview") public AjaxResult preview(@RequestBody Request request) {
        return AjaxResult.success(service.preview(current(), request));
    }
    @PostMapping("/tasks") public AjaxResult start(@RequestBody Request request) {
        return AjaxResult.success(service.start(current(), request));
    }
    @GetMapping("/tasks/{id}") public AjaxResult report(@PathVariable String id) {
        return AjaxResult.success(repo.report(current(),id));
    }
    @PostMapping("/tasks/{id}/next") public AjaxResult next(@PathVariable String id, @RequestParam int offset) {
        return AjaxResult.success(service.next(current(),id,offset));
    }
    @PostMapping("/tasks/{id}/stop") public AjaxResult stop(@PathVariable String id) {
        var u = current();
        repo.stop(u,id);
        return AjaxResult.success(repo.report(u,id));
    }
    @ExceptionHandler(IllegalArgumentException.class)
    public AjaxResult invalid(IllegalArgumentException e) { return AjaxResult.error(e.getMessage()); }
}
