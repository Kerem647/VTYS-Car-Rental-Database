package com.example.carrental.monitor;

import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Uygulama genelinde çalışan tüm SQL ve Stored Procedure sorgularını
 * bellekte halka tamponda (ring buffer) tutar. Veritabanına ekstra sorgu atmaz.
 */
@Component
public class SqlLogStore {

    private static final int MAX_ENTRIES = 250;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    public record SqlLogEntry(
            long id,
            String timestamp,
            String sqlType,
            String sql,
            List<String> params,
            double durationMs,
            Integer affectedRows,
            boolean success,
            String errorMessage
    ) {}

    public record SqlLogSnapshot(
            long latestId,
            long totalCaptured,
            List<SqlLogEntry> entries
    ) {}

    private final Deque<SqlLogEntry> entries = new ConcurrentLinkedDeque<>();
    private final AtomicLong idGenerator = new AtomicLong(0);
    private final AtomicBoolean active = new AtomicBoolean(false);

    @EventListener(ContextRefreshedEvent.class)
    public void onContextReady() {
        active.set(true);
    }

    public void setActive(boolean enabled) {
        active.set(enabled);
    }

    public void record(String rawSql,
                       List<String> params,
                       long durationNanos,
                       Integer affectedRows,
                       boolean success,
                       String errorMessage) {
        if (!active.get() || rawSql == null) {
            return;
        }
        String cleaned = rawSql.trim();
        if (cleaned.isEmpty() || isNoiseQuery(cleaned)) {
            return;
        }

        String sqlType = detectSqlType(cleaned);
        double durationMs = Math.round((durationNanos / 1_000_000.0) * 100.0) / 100.0;
        long id = idGenerator.incrementAndGet();

        SqlLogEntry entry = new SqlLogEntry(
                id,
                LocalTime.now().format(TIME_FMT),
                sqlType,
                cleaned,
                params == null ? List.of() : List.copyOf(params),
                durationMs,
                affectedRows,
                success,
                errorMessage
        );

        entries.addFirst(entry);
        while (entries.size() > MAX_ENTRIES) {
            entries.pollLast();
        }
    }

    public SqlLogSnapshot snapshot(Long sinceId, String sqlTypeFilter, int limit) {
        int clampedLimit = Math.max(1, Math.min(limit, MAX_ENTRIES));
        long minId = sinceId != null ? sinceId : 0L;
        String normalizedType = (sqlTypeFilter == null || sqlTypeFilter.isBlank())
                ? null
                : sqlTypeFilter.trim().toUpperCase(Locale.ROOT);

        List<SqlLogEntry> result = new ArrayList<>();
        for (SqlLogEntry e : entries) {
            if (e.id() <= minId) {
                break;
            }
            if (normalizedType != null && !normalizedType.equals(e.sqlType())) {
                continue;
            }
            result.add(e);
            if (result.size() >= clampedLimit) {
                break;
            }
        }
        return new SqlLogSnapshot(idGenerator.get(), idGenerator.get(), result);
    }

    public void clear() {
        entries.clear();
    }

    private static boolean isNoiseQuery(String sql) {
        String lower = sql.toLowerCase(Locale.ROOT);
        return lower.equals("select 1")
                || lower.startsWith("set ")
                || lower.startsWith("select @@")
                || lower.startsWith("show ")
                || lower.contains("information_schema.")
                || lower.contains("performance_schema.");
    }

    public static String detectSqlType(String sql) {
        String s = sql.trim();
        if (s.startsWith("{")) {
            s = s.substring(1).trim();
        }
        String upper = s.toUpperCase(Locale.ROOT);
        if (upper.startsWith("CALL ")) return "CALL";
        if (upper.startsWith("SELECT ") || upper.startsWith("WITH ")) return "SELECT";
        if (upper.startsWith("INSERT ")) return "INSERT";
        if (upper.startsWith("UPDATE ")) return "UPDATE";
        if (upper.startsWith("DELETE ")) return "DELETE";
        return "OTHER";
    }
}
