package com.example.app.controller;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.hibernate.resource.jdbc.spi.StatementInspector;

public class CapturedSql implements StatementInspector {

    private static final Queue<String> STATEMENTS = new ConcurrentLinkedQueue<>();

    @Override
    public String inspect(String sql) {
        STATEMENTS.add(sql);
        return sql;
    }

    public static void clear() {
        STATEMENTS.clear();
    }

    public static List<String> against(String table) {
        return STATEMENTS.stream().filter(sql -> sql.contains("from " + table + " ") && sql.contains(" where ")).toList();
    }
}
