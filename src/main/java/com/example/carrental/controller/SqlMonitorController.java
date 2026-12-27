package com.example.carrental.controller;

import com.example.carrental.monitor.SqlLogStore;
import com.example.carrental.monitor.SqlLogStore.SqlLogSnapshot;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Canlı SQL Log Monitörü pop-up menüsü için bellek içi sorgu uç noktaları. */
@RestController
@RequestMapping("/api/sql-logs")
@CrossOrigin(origins = "*")
public class SqlMonitorController {

    private final SqlLogStore logStore;

    public SqlMonitorController(SqlLogStore logStore) {
        this.logStore = logStore;
    }

    @GetMapping
    public SqlLogSnapshot listLogs(@RequestParam(required = false) Long sinceId,
                                   @RequestParam(required = false) String sqlType,
                                   @RequestParam(defaultValue = "100") int limit) {
        return logStore.snapshot(sinceId, sqlType, limit);
    }

    @DeleteMapping
    public ResponseEntity<Void> clearLogs() {
        logStore.clear();
        return ResponseEntity.noContent().build();
    }
}
