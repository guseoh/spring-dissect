package dev.guseoh.difftest;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 시나리오가 끝난 뒤의 DB 행. 실행 중에 찍힌 시각은 {@code <now>}로 바꾼다. */
final class DbSnapshot {

    static final List<String> TABLES = List.of("customer", "product", "orders", "order_item");

    private DbSnapshot() {
    }

    static List<Map<String, String>> read(Target target, String table, Instant runStarted) {
        try (Connection connection = DriverManager.getConnection(target.jdbcUrl(), target.username(), target.password());
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("select * from " + table + " order by id")) {
            List<Map<String, String>> rows = new ArrayList<>();
            int columns = result.getMetaData().getColumnCount();
            while (result.next()) {
                Map<String, String> row = new LinkedHashMap<>();
                for (int i = 1; i <= columns; i++) {
                    Object value = result.getObject(i);
                    if (value instanceof Timestamp timestamp) {
                        value = timestamp.toInstant().isBefore(runStarted) ? timestamp.toInstant() : "<now>";
                    }
                    row.put(result.getMetaData().getColumnName(i), String.valueOf(value));
                }
                rows.add(row);
            }
            return rows;
        }
        catch (SQLException e) {
            throw new IllegalStateException("cannot read " + table + " of " + target.name(), e);
        }
    }

    static DiffReport.TableResult compare(String table, List<Map<String, String>> baseline,
            List<Map<String, String>> candidate) {
        Difference difference = null;
        for (int i = 0; difference == null && i < Math.min(baseline.size(), candidate.size()); i++) {
            for (var column : baseline.get(i).entrySet()) {
                String other = candidate.get(i).get(column.getKey());
                if (!Objects.equals(column.getValue(), other)) {
                    difference = new Difference(table + "[id=" + baseline.get(i).get("id") + "]." + column.getKey(),
                            column.getValue(), String.valueOf(other));
                    break;
                }
            }
        }
        if (difference == null && baseline.size() != candidate.size()) {
            difference = new Difference(table + " 행 수", "" + baseline.size(), "" + candidate.size());
        }
        return new DiffReport.TableResult(table, baseline.size(), candidate.size(), difference);
    }
}
