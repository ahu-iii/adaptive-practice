package com.blaise.wrongbook.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * 读取配置。优先级：环境变量 > JVM 系统属性(-D) > classpath 下的 app.properties。
 * 密钥和数据库密码只放在环境变量（Tomcat bin/setenv.sh）或本地 app.properties，两者都不进 git。
 */
public final class Env {

    private static final Properties FILE_PROPS = loadFileProps();

    private Env() {
    }

    public static String get(String key) {
        String value = System.getenv(key);
        if (isBlank(value)) {
            value = System.getProperty(key);
        }
        if (isBlank(value)) {
            value = FILE_PROPS.getProperty(key);
        }
        return isBlank(value) ? null : value.trim();
    }

    public static String get(String key, String defaultValue) {
        String value = get(key);
        return value == null ? defaultValue : value;
    }

    public static String require(String key) {
        String value = get(key);
        if (value == null) {
            throw new IllegalStateException("缺少配置项 " + key + "，请在环境变量或 app.properties 中设置");
        }
        return value;
    }

    public static boolean getBoolean(String key, boolean defaultValue) {
        String value = get(key);
        return value == null ? defaultValue : Boolean.parseBoolean(value);
    }

    public static int getInt(String key, int defaultValue) {
        String value = get(key);
        return value == null ? defaultValue : Integer.parseInt(value);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static Properties loadFileProps() {
        Properties props = new Properties();
        try (InputStream in = Env.class.getClassLoader().getResourceAsStream("app.properties")) {
            if (in != null) {
                props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            throw new IllegalStateException("读取 app.properties 失败", e);
        }
        return props;
    }
}
