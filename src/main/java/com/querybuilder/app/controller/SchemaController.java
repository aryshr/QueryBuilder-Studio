package com.querybuilder.app.controller;

import com.querybuilder.app.models.sql.TableSchema;
import com.querybuilder.app.service.SchemaService;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("v1/schema")
@CrossOrigin(origins = "*")
public class SchemaController {

    private final SchemaService schemaService;

    public SchemaController(SchemaService schemaService) {
        this.schemaService = schemaService;
    }

    @GetMapping("tables")
    public List<TableSchema> getAllTables() {
        return schemaService.getAllSchemas();
    }

    @GetMapping("tables/{tableName}")
    public TableSchema getTable(@PathVariable String tableName) {
        return schemaService.findRelevantTables(List.of(tableName)).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown table: " + tableName));
    }
}
