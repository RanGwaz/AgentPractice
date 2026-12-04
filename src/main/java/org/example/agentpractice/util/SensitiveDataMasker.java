package org.example.agentpractice.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SensitiveDataMasker {
    /**
     * 对普通文本中的常见敏感值做模式脱敏。
     * @param text 待处理文本
     * @return 脱敏后的文本
     */
    public static String maskText(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String masked = text.replaceAll("(?i)(\\\"?(?:tsp[_-]?account[_-]?id|tsp[_-]?token|huawei[_-]?token|access[_-]?token|refresh[_-]?token|token|authorization|api[_-]?key|secret|password)\\\"?\\s*[:=]\\s*\\\")(.*?)(\\\")", "$1[已脱敏]$3");
        masked = masked.replaceAll("(?i)(authorization\\s*[:=]\\s*)bearer\\s+[^\\s,;\\]}]+", "$1[已脱敏]");
        masked = masked.replaceAll("(?i)((?:tsp[_-]?account[_-]?id|tsp[_-]?token|huawei[_-]?token|access[_-]?token|refresh[_-]?token|token|authorization|api[_-]?key|secret|password)\\s*[:=]\\s*)([^\\s,;\\]}]+)", "$1[已脱敏]");
        masked = maskMatches(masked, "(?i)(?<![A-Za-z0-9])(?=[A-HJ-NPR-Z0-9]{0,16}[0-9])[A-HJ-NPR-Z0-9]{17}(?![A-Za-z0-9])", 3, 3);
        masked = maskMatches(masked, "(?<!\\d)1[3-9]\\d{9}(?!\\d)", 3, 3);
        return maskMatches(masked, "(?i)(?<![\\p{L}\\p{N}])[\\p{IsHan}][A-HJ-NPR-Z0-9][A-HJ-NPR-Z0-9]{5,6}(?![A-HJ-NPR-Z0-9])", 2, 2);
    }
    /**
     * 递归脱敏事件属性中的敏感字段和值。
     * @param properties 原始事件属性
     * @return 脱敏后的事件属性副本
     */
    public static Map<String, Object> maskProperties(Map<String, Object> properties) {
        Object masked = maskValue(properties, "");
        if (masked instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                result.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            return result;
        }
        return new LinkedHashMap<>();
    }
    /**
     * 按字段名递归转换对象、列表和文本值。
     * @param value 当前字段值
     * @param fieldName 当前字段名
     * @return 转换后的字段值
     */
    private static Object maskValue(Object value, String fieldName) {
        String normalizedName = fieldName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = String.valueOf(entry.getKey());
                result.put(key, maskValue(entry.getValue(), key));
            }
            return result;
        }
        if (value instanceof List<?> list) {
            List<Object> result = new ArrayList<>();
            for (Object item : list) {
                result.add(maskValue(item, fieldName));
            }
            return result;
        }
        if (value == null) {
            return value;
        }
        String text = String.valueOf(value);
        if (normalizedName.contains("token") || normalizedName.contains("secret") || normalizedName.equals("authorization") || normalizedName.contains("apikey")) {
            return text.isBlank() ? text : "[已脱敏]";
        }
        if (normalizedName.contains("accountid")) {
            return text.isBlank() ? text : "[已脱敏]";
        }
        if (normalizedName.contains("vin") || normalizedName.contains("vehicleidentificationnumber") || normalizedName.contains("phone") || normalizedName.contains("mobile")) {
            return maskEdge(text, 3, 3);
        }
        if (normalizedName.contains("plate") || normalizedName.contains("license")) {
            return maskEdge(text, 2, 2);
        }
        return value instanceof String ? maskText(text) : value;
    }
    /**
     * 对正则匹配到的每个值保留首尾字符并遮蔽中间部分。
     * @param text 原始文本
     * @param regex 敏感值匹配规则
     * @param prefixLength 保留的前缀长度
     * @param suffixLength 保留的后缀长度
     * @return 替换后的文本
     */
    private static String maskMatches(String text, String regex, int prefixLength, int suffixLength) {
        Matcher matcher = Pattern.compile(regex).matcher(text);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(result, Matcher.quoteReplacement(maskEdge(matcher.group(), prefixLength, suffixLength)));
        }
        matcher.appendTail(result);
        return result.toString();
    }
    /**
     * 对单个值保留指定首尾字符。
     * @param value 原始值
     * @param prefixLength 保留的前缀长度
     * @param suffixLength 保留的后缀长度
     * @return 脱敏后的值
     */
    private static String maskEdge(String value, int prefixLength, int suffixLength) {
        if (value.length() <= prefixLength + suffixLength) {
            return "*".repeat(value.length());
        }
        return value.substring(0, prefixLength) + "*".repeat(value.length() - prefixLength - suffixLength) + value.substring(value.length() - suffixLength);
    }
}
