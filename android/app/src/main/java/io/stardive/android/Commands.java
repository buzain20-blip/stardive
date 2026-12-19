// Stardive Android port: original Android implementation, not part of upstream iOS.
package io.stardive.android;

import java.math.BigDecimal;
import java.math.MathContext;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

final class Commands {
    record Plan(String action, String argument) {}
    private static final Pattern MATH = Pattern.compile("^([+-]?\\d{1,14}(?:\\.\\d{1,8})?)\\s*(\\+|-|\\*|/)\\s*([+-]?\\d{1,14}(?:\\.\\d{1,8})?)$");
    private static final Pattern ARABIC = Pattern.compile("[\\p{IsArabic}]");
    static boolean arabic(String x) { return ARABIC.matcher(x).find(); }
    static String clean(String input) { return input.strip().replaceAll("[\\p{Cntrl}\\u202A-\\u202E\\u2066-\\u2069]", " "); }
    static String label(String x) {
        return Normalizer.normalize(x, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
            .replaceAll("[\\p{M}]", "").replaceAll("[أإآ]", "ا").replaceAll("\\s+", " ").strip();
    }
    static Plan parse(String raw) {
        if (raw == null || raw.length() > 600) return null;
        String s = clean(raw);
        String l = s.toLowerCase(Locale.ROOT);
        if (l.matches("(stop|cancel|قف|بس|وقف|أوقف|الغ[يِ]|إلغاء)[.!؟]?" )) return new Plan("stop", "");
        if (l.matches("(settings|open (the )?settings|افتح الإعدادات|افتح الاعدادات|الإعدادات|الاعدادات)[.!؟]?")) return new Plan("settings", "");
        for (String p : new String[]{"search for ", "search ", "ابحث عن ", "دور على "})
            if (l.startsWith(p)) return create("search", s.substring(p.length()));
        for (String p : new String[]{"open maps for ", "directions to ", "الخريطة ", "خريطة ", "الاتجاهات إلى "})
            if (l.startsWith(p)) return create("maps", s.substring(p.length()));
        for (String p : new String[]{"draft ", "اكتب مسودة ", "اعمل مسودة "})
            if (l.startsWith(p)) return create("draft", s.substring(p.length()));
        for (String p : new String[]{"open ", "launch ", "افتح ", "شغل ", "شغّل "})
            if (l.startsWith(p)) return create("open", s.substring(p.length()));
        String m = l.replaceFirst("^(calculate|احسب)\\s+", "").replaceAll("\\s+(plus|زائد)\\s+", "+")
          .replaceAll("\\s+(minus|ناقص)\\s+", "-").replaceAll("\\s+(times|في|ضرب)\\s+", "*")
          .replaceAll("\\s+(divided by|على)\\s+", "/").replace('×', '*').replace('÷', '/')
          .replace('−','-').replace('٫','.');
        StringBuilder digits = new StringBuilder();
        for (char ch : m.toCharArray()) digits.append(Character.isDigit(ch) ? (char)('0'+Character.digit(ch,10)) : ch);
        return create("calculate", digits.toString());
    }
    static Plan create(String action, String raw) {
        String a = clean(raw);
        if ("settings".equals(action) && a.isEmpty()) return new Plan(action, a);
        if (a.isBlank() || a.length() > 500) return null;
        return switch (action) {
            case "calculate" -> MATH.matcher(a).matches() ? new Plan(action,a) : null;
            case "open", "search", "maps", "draft" -> new Plan(action,a);
            default -> null;
        };
    }
    static String calculate(String expression) {
        Matcher m = MATH.matcher(expression);
        if (!m.matches()) throw new IllegalArgumentException("Invalid expression");
        BigDecimal a = new BigDecimal(m.group(1)), b = new BigDecimal(m.group(3));
        return (switch (m.group(2)) {
            case "+" -> a.add(b);
            case "-" -> a.subtract(b);
            case "*" -> a.multiply(b);
            case "/" -> a.divide(b, MathContext.DECIMAL64);
            default -> throw new IllegalArgumentException("Invalid operator");
        }).stripTrailingZeros().toPlainString();
    }
}
