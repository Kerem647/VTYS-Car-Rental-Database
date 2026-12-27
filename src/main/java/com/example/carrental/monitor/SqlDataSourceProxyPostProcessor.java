package com.example.carrental.monitor;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Spring DataSource bileşenini dinamik JDBC proxy ile sararak
 * hem NamedParameterJdbcTemplate hem JPA/Hibernate hem de Stored Procedure (CALL)
 * sorgularını parametreleri ve çalışma süreleriyle birlikte SqlLogStore'a aktarır.
 */
@Component
public class SqlDataSourceProxyPostProcessor implements BeanPostProcessor {

    private final SqlLogStore logStore;

    public SqlDataSourceProxyPostProcessor(SqlLogStore logStore) {
        this.logStore = logStore;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (bean instanceof DataSource ds && !Proxy.isProxyClass(bean.getClass())) {
            return wrapDataSource(ds);
        }
        return bean;
    }

    private DataSource wrapDataSource(DataSource delegate) {
        return (DataSource) Proxy.newProxyInstance(
                DataSource.class.getClassLoader(),
                new Class<?>[]{DataSource.class, AutoCloseable.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("unwrap".equals(name) && args != null && args.length == 1 && args[0] instanceof Class<?> iface) {
                        if (iface.isInstance(proxy)) return proxy;
                        if (iface.isInstance(delegate)) return delegate;
                    }
                    if ("isWrapperFor".equals(name) && args != null && args.length == 1 && args[0] instanceof Class<?> iface) {
                        if (iface.isInstance(proxy) || iface.isInstance(delegate)) return true;
                    }
                    try {
                        Object result = method.invoke(delegate, args);
                        if ("getConnection".equals(name) && result instanceof Connection conn) {
                            return wrapConnection(conn);
                        }
                        return result;
                    } catch (InvocationTargetException e) {
                        throw e.getTargetException();
                    }
                }
        );
    }

    private Connection wrapConnection(Connection delegate) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    try {
                        Object result = method.invoke(delegate, args);
                        if (("prepareStatement".equals(name) || "prepareCall".equals(name))
                                && args != null && args.length > 0 && args[0] instanceof String sql
                                && result instanceof PreparedStatement ps) {
                            return wrapPreparedStatement(ps, sql);
                        }
                        if ("createStatement".equals(name) && result instanceof Statement st) {
                            return wrapPlainStatement(st);
                        }
                        return result;
                    } catch (InvocationTargetException e) {
                        throw e.getTargetException();
                    }
                }
        );
    }

    private PreparedStatement wrapPreparedStatement(PreparedStatement delegate, String sql) {
        Class<?>[] ifaces = (delegate instanceof CallableStatement)
                ? new Class<?>[]{CallableStatement.class}
                : new Class<?>[]{PreparedStatement.class};
        Map<Integer, String> boundParams = new TreeMap<>();
        boolean touchesUserPassword = isUserPasswordSql(sql);

        return (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(),
                ifaces,
                (proxy, method, args) -> {
                    String name = method.getName();

                    if ("clearParameters".equals(name)) {
                        boundParams.clear();
                    } else if (name.startsWith("set") && args != null && args.length >= 2 && args[0] instanceof Integer idx) {
                        if ("setNull".equals(name)) {
                            boundParams.put(idx, "NULL");
                        } else {
                            boundParams.put(idx, formatParam(idx, args[1], touchesUserPassword));
                        }
                    }

                    if (isExecuteMethod(name)) {
                        String effectiveSql = (args != null && args.length > 0 && args[0] instanceof String s) ? s : sql;
                        List<String> snapshotParams = snapshotParams(boundParams);
                        long start = System.nanoTime();
                        try {
                            Object res = method.invoke(delegate, args);
                            long elapsed = System.nanoTime() - start;
                            Integer affected = extractAffectedRows(name, res);
                            logStore.record(effectiveSql, snapshotParams, elapsed, affected, true, null);
                            return res;
                        } catch (InvocationTargetException e) {
                            long elapsed = System.nanoTime() - start;
                            Throwable target = e.getTargetException();
                            logStore.record(effectiveSql, snapshotParams, elapsed, null, false, target.getMessage());
                            throw target;
                        }
                    }

                    try {
                        return method.invoke(delegate, args);
                    } catch (InvocationTargetException e) {
                        throw e.getTargetException();
                    }
                }
        );
    }

    private Statement wrapPlainStatement(Statement delegate) {
        return (Statement) Proxy.newProxyInstance(
                Statement.class.getClassLoader(),
                new Class<?>[]{Statement.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if (isExecuteMethod(name) && args != null && args.length > 0 && args[0] instanceof String sql) {
                        long start = System.nanoTime();
                        try {
                            Object res = method.invoke(delegate, args);
                            long elapsed = System.nanoTime() - start;
                            Integer affected = extractAffectedRows(name, res);
                            logStore.record(sql, List.of(), elapsed, affected, true, null);
                            return res;
                        } catch (InvocationTargetException e) {
                            long elapsed = System.nanoTime() - start;
                            Throwable target = e.getTargetException();
                            logStore.record(sql, List.of(), elapsed, null, false, target.getMessage());
                            throw target;
                        }
                    }
                    try {
                        return method.invoke(delegate, args);
                    } catch (InvocationTargetException e) {
                        throw e.getTargetException();
                    }
                }
        );
    }

    private static boolean isExecuteMethod(String methodName) {
        return "execute".equals(methodName)
                || "executeQuery".equals(methodName)
                || "executeUpdate".equals(methodName)
                || "executeLargeUpdate".equals(methodName);
    }

    private static Integer extractAffectedRows(String methodName, Object result) {
        if (("executeUpdate".equals(methodName) || "executeLargeUpdate".equals(methodName))
                && result instanceof Number n) {
            return n.intValue();
        }
        return null;
    }

    private static boolean isUserPasswordSql(String sql) {
        if (sql == null) return false;
        String lower = sql.toLowerCase(Locale.ROOT);
        return lower.contains("users") && lower.contains("password");
    }

    private static String formatParam(int idx, Object val, boolean touchesUserPassword) {
        if (val == null) return "NULL";
        if (touchesUserPassword && idx >= 2) {
            return "'***'";
        }
        if (val instanceof Number || val instanceof Boolean) {
            return String.valueOf(val);
        }
        String str = String.valueOf(val);
        if (str.length() > 80) {
            str = str.substring(0, 77) + "...";
        }
        return "'" + str + "'";
    }

    private static List<String> snapshotParams(Map<Integer, String> boundParams) {
        if (boundParams.isEmpty()) return List.of();
        List<String> list = new ArrayList<>(boundParams.size());
        for (Map.Entry<Integer, String> e : boundParams.entrySet()) {
            list.add("#" + e.getKey() + "=" + e.getValue());
        }
        return list;
    }
}
