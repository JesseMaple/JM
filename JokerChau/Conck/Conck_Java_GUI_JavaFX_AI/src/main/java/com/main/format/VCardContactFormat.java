package com.main.format;

import com.main.api.ContactFormat;
import com.main.model.Contact;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** 内置 vCard（.vcf）格式插件。 */
public class VCardContactFormat implements ContactFormat {
    @Override
    public String id() {
        return "vcard";
    }

    @Override
    public String displayName() {
        return "vCard (.vcf)";
    }

    @Override
    public List<String> extensions() {
        return List.of("vcf");
    }

    @Override
    public byte[] exportContacts(List<Contact> contacts) {
        StringBuilder sb = new StringBuilder();
        for (Contact contact : contacts) appendVCard(sb, contact);
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public List<Contact> importContacts(byte[] content) {
        if (content == null) return null;
        return parseVCard(new String(content, StandardCharsets.UTF_8));
    }

    /* ---------- vCard 导出 ---------- */

    private static void appendVCard(StringBuilder sb, Contact contact) {
        String name = contact.name() == null ? "" : contact.name();
        sb.append("BEGIN:VCARD\r\n");
        sb.append("VERSION:3.0\r\n");
        appendVCardLine(sb, "FN:" + escapeVCard(name));
        appendVCardLine(sb, "N:;" + escapeVCard(name) + ";;;");
        if (!contact.gender().isBlank()) {
            appendVCardLine(sb, "X-GENDER:" + escapeVCard(contact.gender()));
        }
        for (String number : contact.numbers()) {
            if (!number.isBlank()) appendVCardLine(sb, "TEL;TYPE=CELL:" + escapeVCard(number));
        }
        for (String email : contact.emails()) {
            if (!email.isBlank()) appendVCardLine(sb, "EMAIL;TYPE=INTERNET:" + escapeVCard(email));
        }
        for (String address : contact.addresses()) {
            if (!address.isBlank()) {
                appendVCardLine(sb, "ADR;TYPE=HOME:;;" + escapeVCard(address) + ";;;;");
            }
        }
        if (!contact.tags().isEmpty()) {
            List<String> escapedTags = new ArrayList<>();
            for (String tag : contact.tags()) {
                if (!tag.isBlank()) escapedTags.add(escapeVCard(tag));
            }
            if (!escapedTags.isEmpty()) {
                appendVCardLine(sb, "CATEGORIES:" + String.join(",", escapedTags));
            }
        }
        sb.append("END:VCARD\r\n");
    }

    private static String escapeVCard(String value) {
        if (value == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\': out.append("\\\\"); break;
                case ',': out.append("\\,"); break;
                case ';': out.append("\\;"); break;
                case '\n': out.append("\\n"); break;
                case '\r': break;
                default: out.append(c);
            }
        }
        return out.toString();
    }

    private static void appendVCardLine(StringBuilder sb, String line) {
        final int limit = 75;
        if (line.length() <= limit) {
            sb.append(line).append("\r\n");
            return;
        }
        sb.append(line, 0, limit).append("\r\n");
        int i = limit;
        while (i < line.length()) {
            int end = Math.min(i + limit - 1, line.length());
            sb.append(' ').append(line, i, end).append("\r\n");
            i = end;
        }
    }

    /* ---------- vCard 解析 ---------- */

    private static List<Contact> parseVCard(String text) {
        if (text == null || text.isBlank()) return null;
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        // quoted-printable 软换行（行末 = 表示下一行继续）
        normalized = normalized.replaceAll("=\\n", "");

        List<String> lines = new ArrayList<>();
        for (String raw : normalized.split("\n", -1)) {
            if (raw.isEmpty()) continue;
            if ((raw.startsWith(" ") || raw.startsWith("\t")) && !lines.isEmpty()) {
                int last = lines.size() - 1;
                lines.set(last, lines.get(last) + raw.substring(1));
            } else {
                lines.add(raw);
            }
        }

        List<Contact> result = new ArrayList<>();
        boolean inCard = false;
        boolean sawCard = false;
        String fn = "";
        String nValue = "";
        String gender = "";
        LinkedHashSet<String> numbers = new LinkedHashSet<>();
        LinkedHashSet<String> addresses = new LinkedHashSet<>();
        LinkedHashSet<String> emails = new LinkedHashSet<>();
        LinkedHashSet<String> tags = new LinkedHashSet<>();

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;
            String upper = line.toUpperCase(Locale.ROOT);
            if (upper.equals("BEGIN:VCARD")) {
                if (inCard) return null;
                inCard = true;
                sawCard = true;
                fn = "";
                nValue = "";
                gender = "";
                numbers.clear();
                addresses.clear();
                emails.clear();
                tags.clear();
                continue;
            }
            if (upper.equals("END:VCARD")) {
                if (!inCard) return null;
                String name = !fn.isBlank() ? fn : nameFromN(nValue);
                if (name == null || name.isBlank()) return null;
                result.add(new Contact(name, gender,
                        new ArrayList<>(numbers),
                        new ArrayList<>(addresses),
                        new ArrayList<>(emails),
                        new ArrayList<>(tags)));
                inCard = false;
                continue;
            }
            if (!inCard) continue;

            int colon = line.indexOf(':');
            if (colon < 0) continue;
            String head = line.substring(0, colon);
            String rawValue = line.substring(colon + 1);
            String prop = head.split(";")[0].trim().toUpperCase(Locale.ROOT);
            int dot = prop.lastIndexOf('.');
            if (dot >= 0) prop = prop.substring(dot + 1);
            boolean quotedPrintable = head.toUpperCase(Locale.ROOT).contains("ENCODING=QUOTED-PRINTABLE");
            String value = quotedPrintable ? decodeQuotedPrintable(rawValue) : rawValue;

            switch (prop) {
                case "FN":
                    fn = unescapeVCard(value).trim();
                    break;
                case "N":
                    nValue = value;
                    break;
                case "TEL": {
                    String v = unescapeVCard(value).trim();
                    if (!v.isEmpty()) numbers.add(v);
                    break;
                }
                case "EMAIL": {
                    String v = unescapeVCard(value).trim();
                    if (!v.isEmpty()) emails.add(v);
                    break;
                }
                case "ADR": {
                    String v = parseVCardAddress(value);
                    if (!v.isEmpty()) addresses.add(v);
                    break;
                }
                case "CATEGORIES": {
                    for (String part : splitVCardEscaped(value, ',')) {
                        String t = unescapeVCard(part).trim();
                        if (!t.isEmpty()) tags.add(t);
                    }
                    break;
                }
                case "X-GENDER":
                case "GENDER": {
                    String g = unescapeVCard(value).trim();
                    if (!g.isEmpty()) {
                        if (g.equalsIgnoreCase("M")) g = "男";
                        else if (g.equalsIgnoreCase("F")) g = "女";
                        gender = g;
                    }
                    break;
                }
                default:
                    break;
            }
        }
        if (inCard || !sawCard || result.isEmpty()) return null;
        return result;
    }

    private static String nameFromN(String raw) {
        StringBuilder out = new StringBuilder();
        for (String part : splitVCardEscaped(raw == null ? "" : raw, ';')) {
            String value = unescapeVCard(part).trim();
            if (!value.isEmpty()) out.append(value);
        }
        return out.toString().trim();
    }

    private static String parseVCardAddress(String raw) {
        StringBuilder out = new StringBuilder();
        for (String part : splitVCardEscaped(raw == null ? "" : raw, ';')) {
            String value = unescapeVCard(part).trim();
            if (!value.isEmpty()) {
                if (out.length() > 0) out.append(' ');
                out.append(value);
            }
        }
        return out.toString().trim();
    }

    private static List<String> splitVCardEscaped(String s, char delimiter) {
        List<String> out = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean escaping = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (escaping) {
                current.append('\\').append(c);
                escaping = false;
            } else if (c == '\\') {
                escaping = true;
            } else if (c == delimiter) {
                out.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (escaping) current.append('\\');
        out.add(current.toString());
        return out;
    }

    private static String unescapeVCard(String value) {
        if (value == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                if (next == 'n' || next == 'N') out.append('\n');
                else out.append(next);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static String decodeQuotedPrintable(String value) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '=') {
                if (i + 2 < value.length() && isHex(value.charAt(i + 1)) && isHex(value.charAt(i + 2))) {
                    out.write((hexValue(value.charAt(i + 1)) << 4) | hexValue(value.charAt(i + 2)));
                    i += 2;
                } else if (i == value.length() - 1) {
                    // 行末软换行符，忽略
                } else {
                    out.write('=');
                }
            } else if (c < 0x80) {
                out.write(c);
            } else {
                byte[] bytes = String.valueOf(c).getBytes(StandardCharsets.UTF_8);
                out.write(bytes, 0, bytes.length);
            }
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static boolean isHex(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    private static int hexValue(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        return c - 'A' + 10;
    }
}
