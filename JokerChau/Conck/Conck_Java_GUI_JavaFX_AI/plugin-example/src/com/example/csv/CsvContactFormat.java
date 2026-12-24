package com.example.csv;

import com.main.api.ContactFormat;
import com.main.model.Contact;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * CSV 联系人格式插件（完整版）。
 *
 * 一行一个联系人，固定导出列：
 * name, gender, numbers, addresses, emails, tags
 *
 * 多值字段（numbers / addresses / emails / tags）在单元格内用换行分隔；
 * 字段本身按 RFC 4180 用双引号转义。标签内的分号不会被当作分隔符。
 */
public class CsvContactFormat implements ContactFormat {
    private static final String HEADER = "name,gender,numbers,addresses,emails,tags";

    @Override
    public String id() {
        return "csv-demo";
    }

    @Override
    public String displayName() {
        return "CSV (.csv)";
    }

    @Override
    public List<String> extensions() {
        return List.of("csv");
    }

    @Override
    public byte[] exportContacts(List<Contact> contacts) {
        StringBuilder sb = new StringBuilder("\uFEFF"); // UTF-8 BOM，便于 Excel 正确显示中文
        appendRow(sb, List.of("name", "gender", "numbers", "addresses", "emails", "tags"));
        for (Contact c : contacts) {
            appendRow(sb, List.of(
                    c.name(),
                    c.gender(),
                    joinValues(c.numbers()),
                    joinValues(c.addresses()),
                    joinValues(c.emails()),
                    joinValues(c.tags())));
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public List<Contact> importContacts(byte[] content) {
        if (content == null) return null;
        List<List<String>> rows = parseCsv(new String(content, StandardCharsets.UTF_8));
        if (rows == null || rows.isEmpty()) return null;

        List<String> header = rows.get(0);
        int nameCol = findColumn(header, "name", "姓名");
        int genderCol = findColumn(header, "gender", "性别");
        int numberCol = findColumn(header, "numbers", "number", "phone", "phones", "电话", "电话号码", "手机");
        int addressCol = findColumn(header, "addresses", "address", "地址");
        int emailCol = findColumn(header, "emails", "email", "邮箱");
        int tagCol = findColumn(header, "tags", "tag", "标签");
        if (nameCol < 0) return null;

        List<Contact> result = new ArrayList<>();
        for (int r = 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            if (row.size() > header.size()) return null;
            String name = cell(row, nameCol).trim();
            if (name.isEmpty()) return null;
            String gender = cell(row, genderCol).trim();
            List<String> numbers = parseValues(cell(row, numberCol));
            List<String> addresses = parseValues(cell(row, addressCol));
            List<String> emails = parseValues(cell(row, emailCol));
            List<String> tags = parseValues(cell(row, tagCol));
            result.add(new Contact(name, gender, numbers, addresses, emails, tags));
        }
        return result;
    }

    private static int findColumn(List<String> header, String... aliases) {
        for (int i = 0; i < header.size(); i++) {
            String h = header.get(i).replace("\uFEFF", "").trim().toLowerCase(Locale.ROOT);
            for (String alias : aliases) {
                if (h.equals(alias)) return i;
            }
        }
        return -1;
    }

    private static String cell(List<String> row, int index) {
        return index >= 0 && index < row.size() ? row.get(index) : "";
    }

    private static void appendRow(StringBuilder sb, List<String> fields) {
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(csvField(fields.get(i)));
        }
        sb.append("\r\n");
    }

    private static String csvField(String value) {
        if (value == null) return "";
        boolean quote = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r")
                || (!value.isEmpty() && (Character.isWhitespace(value.charAt(0))
                || Character.isWhitespace(value.charAt(value.length() - 1))));
        if (!quote) return value;
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    /** 多值字段用换行分隔；值内的反斜杠和换行分别转义成 \\ 和 \n。 */
    private static String joinValues(List<String> values) {
        StringBuilder sb = new StringBuilder();
        for (String value : values) {
            if (value == null || value.isBlank()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(escapeItem(value));
        }
        return sb.toString();
    }

    private static List<String> parseValues(String cell) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        if (cell != null && !cell.isEmpty()) {
            for (String line : cell.split("\\R", -1)) {
                if (line.isBlank()) continue;
                values.add(unescapeItem(line));
            }
        }
        return new ArrayList<>(values);
    }

    private static String escapeItem(String value) {
        return value.replace("\\", "\\\\")
                .replace("\r", "\\r")
                .replace("\n", "\\n");
    }

    private static String unescapeItem(String value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                if (next == 'n') out.append('\n');
                else if (next == 'r') out.append('\r');
                else out.append(next);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** 标准 CSV 解析：支持带逗号/引号/换行的双引号字段，以及 CRLF/LF 行结束。 */
    private static List<List<String>> parseCsv(String text) {
        if (text == null) return null;
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(c);
                }
                continue;
            }

            if (c == '"') {
                if (field.length() != 0) return null; // 引号只能出现在字段开头
                inQuotes = true;
            } else if (c == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (c == '\r' || c == '\n') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                row.add(field.toString());
                field.setLength(0);
                if (!(row.size() == 1 && row.get(0).isEmpty())) rows.add(row);
                row = new ArrayList<>();
            } else {
                field.append(c);
            }
        }
        if (inQuotes) return null; // 引号没有闭合
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            if (!(row.size() == 1 && row.get(0).isEmpty())) rows.add(row);
        }
        return rows;
    }
}
