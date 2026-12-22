package com.querybuilder.app.controller;

import com.querybuilder.app.models.QueryGenerationRequest;
import com.querybuilder.app.models.QueryGenerationResponse;
import com.querybuilder.app.service.QueryService;
import com.querybuilder.app.service.SchemaService;
import com.querybuilder.app.service.helper.QueryServiceHelper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("v1/query")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class QueryController {

    private final QueryService queryService;
    private final QueryServiceHelper helper;
    private final SchemaService schemaService;

    @PostMapping(value = "generate", consumes = MediaType.TEXT_PLAIN_VALUE)
    public QueryGenerationResponse generateQueryFromText(@RequestBody(required = false) String message) {
        return queryService.generateSql(message, true);
    }

    @PostMapping(value = "generate", consumes = MediaType.APPLICATION_JSON_VALUE)
    public QueryGenerationResponse generateQueryFromJson(@Valid @RequestBody QueryGenerationRequest request) {
        return queryService.generateSql(request.query(), request.shouldExecute());
    }

    @GetMapping("status")
    public Map<String, Object> getStatus() {
        return Map.of(
                "status", "UP",
                "liveOpenAiConfigured", helper.isLiveAiConfigured(),
                "activeMode", helper.isLiveAiConfigured() ? "OPENAI_WITH_FALLBACK" : "OFFLINE_FALLBACK",
                "tablesAvailable", schemaService.getAllSchemas().size()
        );
    }
}
