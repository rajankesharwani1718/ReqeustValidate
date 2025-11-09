package com.f4f.reqeustvalidate.controller;

import com.f4f.reqeustvalidate.repository.ValidationRuleRepository;
import com.f4f.reqeustvalidate.dto.FieldViolation;
import com.f4f.reqeustvalidate.entity.ValidationRule;
import com.f4f.reqeustvalidate.service.DynamicValidationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/{resource}")
public class GenericValidationController {

    private final DynamicValidationService validationService;
    private final ValidationRuleRepository ruleRepo;
    private final ObjectMapper mapper = new ObjectMapper();

    public GenericValidationController(DynamicValidationService validationService,
                                       ValidationRuleRepository ruleRepo) {
        this.validationService = validationService;
        this.ruleRepo = ruleRepo;
    }

    @PostMapping
    public ResponseEntity<?> accept(@PathVariable String resource, @RequestBody JsonNode payload) {
        List<ValidationRule> rules = ruleRepo.findByResourceIgnoreCase(resource);
        List<FieldViolation> vio = validationService.validate(resource, payload, rules);
        if (!vio.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("errors", vio));
        }
        // proceed: map payload to DTO or persist
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message", "ok"));
    }
}
