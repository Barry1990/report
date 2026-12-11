package com.baoqi.report.core.formula;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 类 Excel 公式计算引擎。
 * 支持单元格引用（A1）、区域引用（A1:C10）、算术/比较运算及 SUM、SUMIFS、VLOOKUP、IF、AVERAGE、COUNT 等常用函数。
 */
public class FormulaEngine {

    private static final Pattern CELL_REF_PATTERN = Pattern.compile("^\\$?([A-Z]+)\\$?(\\d+)$");

    /**
     * 单元格取值回调：(rowIndexZeroBased, colIndexZeroBased) -> value
     */
    @FunctionalInterface
    public interface CellValueResolver {
        Object resolve(int row, int col);
    }

    public Object evaluate(String formula, CellValueResolver resolver) {
        if (formula == null) {
            return null;
        }
        String trimmed = formula.trim();
        if (!trimmed.startsWith("=")) {
            return formula;
        }
        String expr = trimmed.substring(1).trim();
        if (expr.isEmpty()) {
            return "";
        }
        try {
            Parser parser = new Parser(expr, resolver);
            Object result = parser.parseExpression();
            if (result instanceof Double d && !Double.isNaN(d) && !Double.isInfinite(d) && d == Math.rint(d) && Math.abs(d) < 1e15) {
                return (long) d.doubleValue();
            }
            return result;
        } catch (Exception e) {
            return "#ERR: " + e.getMessage();
        }
    }

    public static int[] parseCellRef(String ref) {
        Matcher m = CELL_REF_PATTERN.matcher(ref.trim().toUpperCase(Locale.ROOT));
        if (!m.matches()) {
            return null;
        }
        String colStr = m.group(1);
        int row = Integer.parseInt(m.group(2)) - 1;
        int col = 0;
        for (int i = 0; i < colStr.length(); i++) {
            col = col * 26 + (colStr.charAt(i) - 'A' + 1);
        }
        return new int[]{row, col - 1};
    }

    public static String toCellRef(int row, int col) {
        StringBuilder sb = new StringBuilder();
        int c = col + 1;
        while (c > 0) {
            int rem = (c - 1) % 26;
            sb.insert(0, (char) ('A' + rem));
            c = (c - 1) / 26;
        }
        sb.append(row + 1);
        return sb.toString();
    }

    private static class Parser {
        private final String input;
        private final CellValueResolver resolver;
        private int pos = 0;

        Parser(String input, CellValueResolver resolver) {
            this.input = input;
            this.resolver = resolver;
        }

        void skipWhitespace() {
            while (pos < input.length() && Character.isWhitespace(input.charAt(pos))) {
                pos++;
            }
        }

        Object parseExpression() {
            return parseComparison();
        }

        Object parseComparison() {
            Object left = parseAddSub();
            skipWhitespace();
            while (pos < input.length()) {
                String op = null;
                if (input.startsWith(">=", pos) || input.startsWith("<=", pos) || input.startsWith("<>", pos) || input.startsWith("!=", pos)) {
                    op = input.substring(pos, pos + 2);
                    pos += 2;
                } else if (input.charAt(pos) == '=' || input.charAt(pos) == '>' || input.charAt(pos) == '<') {
                    op = String.valueOf(input.charAt(pos));
                    pos++;
                } else {
                    break;
                }
                Object right = parseAddSub();
                left = compare(left, right, op);
                skipWhitespace();
            }
            return left;
        }

        Object parseAddSub() {
            Object left = parseMulDiv();
            skipWhitespace();
            while (pos < input.length()) {
                char c = input.charAt(pos);
                if (c == '+' || c == '-') {
                    pos++;
                    Object right = parseMulDiv();
                    double l = toDouble(left);
                    double r = toDouble(right);
                    left = (c == '+') ? (l + r) : (l - r);
                    skipWhitespace();
                } else if (c == '&') {
                    pos++;
                    Object right = parseMulDiv();
                    left = toStr(left) + toStr(right);
                    skipWhitespace();
                } else {
                    break;
                }
            }
            return left;
        }

        Object parseMulDiv() {
            Object left = parseUnary();
            skipWhitespace();
            while (pos < input.length()) {
                char c = input.charAt(pos);
                if (c == '*' || c == '/') {
                    pos++;
                    Object right = parseUnary();
                    double l = toDouble(left);
                    double r = toDouble(right);
                    if (c == '/') {
                        left = (r == 0.0) ? Double.NaN : (l / r);
                    } else {
                        left = l * r;
                    }
                    skipWhitespace();
                } else {
                    break;
                }
            }
            return left;
        }

        Object parseUnary() {
            skipWhitespace();
            if (pos < input.length() && input.charAt(pos) == '-') {
                pos++;
                return -toDouble(parsePrimary());
            }
            if (pos < input.length() && input.charAt(pos) == '+') {
                pos++;
            }
            return parsePrimary();
        }

        Object parsePrimary() {
            skipWhitespace();
            if (pos >= input.length()) {
                return "";
            }
            char c = input.charAt(pos);
            if (c == '(') {
                pos++;
                Object val = parseExpression();
                skipWhitespace();
                if (pos < input.length() && input.charAt(pos) == ')') {
                    pos++;
                }
                return val;
            }
            if (c == '"') {
                pos++;
                StringBuilder sb = new StringBuilder();
                while (pos < input.length()) {
                    char ch = input.charAt(pos++);
                    if (ch == '"') {
                        if (pos < input.length() && input.charAt(pos) == '"') {
                            sb.append('"');
                            pos++;
                        } else {
                            break;
                        }
                    } else {
                        sb.append(ch);
                    }
                }
                return sb.toString();
            }
            if (Character.isDigit(c) || c == '.') {
                int start = pos;
                while (pos < input.length() && (Character.isDigit(input.charAt(pos)) || input.charAt(pos) == '.')) {
                    pos++;
                }
                return Double.parseDouble(input.substring(start, pos));
            }
            if (Character.isLetter(c) || c == '$') {
                int start = pos;
                while (pos < input.length() && (Character.isLetterOrDigit(input.charAt(pos)) || input.charAt(pos) == '$' || input.charAt(pos) == '_')) {
                    pos++;
                }
                String ident = input.substring(start, pos);
                skipWhitespace();
                if (pos < input.length() && input.charAt(pos) == '(') {
                    pos++;
                    List<ArgNode> args = parseArgs();
                    return evalFunction(ident.toUpperCase(Locale.ROOT), args);
                }
                if (pos < input.length() && input.charAt(pos) == ':') {
                    pos++;
                    skipWhitespace();
                    int endStart = pos;
                    while (pos < input.length() && (Character.isLetterOrDigit(input.charAt(pos)) || input.charAt(pos) == '$')) {
                        pos++;
                    }
                    String endRef = input.substring(endStart, pos);
                    return new RangeRef(ident, endRef);
                }
                if ("TRUE".equalsIgnoreCase(ident)) return true;
                if ("FALSE".equalsIgnoreCase(ident)) return false;
                int[] coords = parseCellRef(ident);
                if (coords != null) {
                    return resolver.resolve(coords[0], coords[1]);
                }
                return ident;
            }
            pos++;
            return "";
        }

        List<ArgNode> parseArgs() {
            List<ArgNode> args = new ArrayList<>();
            skipWhitespace();
            if (pos < input.length() && input.charAt(pos) == ')') {
                pos++;
                return args;
            }
            while (pos < input.length()) {
                int argStart = pos;
                Object val = parseExpression();
                args.add(new ArgNode(val));
                skipWhitespace();
                if (pos < input.length() && input.charAt(pos) == ',') {
                    pos++;
                } else if (pos < input.length() && input.charAt(pos) == ')') {
                    pos++;
                    break;
                } else if (pos == argStart) {
                    break;
                }
            }
            return args;
        }

        private List<Object> flattenValues(List<ArgNode> args) {
            List<Object> values = new ArrayList<>();
            for (ArgNode arg : args) {
                if (arg.value instanceof RangeRef range) {
                    values.addAll(resolveRange(range));
                } else {
                    values.add(arg.value);
                }
            }
            return values;
        }

        private List<Object> resolveRange(RangeRef range) {
            int[] start = parseCellRef(range.startRef);
            int[] end = parseCellRef(range.endRef);
            List<Object> list = new ArrayList<>();
            if (start == null || end == null) {
                return list;
            }
            int r1 = Math.min(start[0], end[0]);
            int r2 = Math.max(start[0], end[0]);
            int c1 = Math.min(start[1], end[1]);
            int c2 = Math.max(start[1], end[1]);
            for (int r = r1; r <= r2; r++) {
                for (int c = c1; c <= c2; c++) {
                    list.add(resolver.resolve(r, c));
                }
            }
            return list;
        }

        private Object evalFunction(String fn, List<ArgNode> args) {
            return switch (fn) {
                case "SUM" -> {
                    double sum = 0;
                    for (Object v : flattenValues(args)) {
                        if (isNumeric(v)) sum += toDouble(v);
                    }
                    yield sum;
                }
                case "AVERAGE", "AVG" -> {
                    double sum = 0;
                    int count = 0;
                    for (Object v : flattenValues(args)) {
                        if (isNumeric(v)) {
                            sum += toDouble(v);
                            count++;
                        }
                    }
                    yield count == 0 ? 0.0 : sum / count;
                }
                case "COUNT" -> {
                    int count = 0;
                    for (Object v : flattenValues(args)) {
                        if (isNumeric(v)) count++;
                    }
                    yield (double) count;
                }
                case "COUNTA" -> {
                    int count = 0;
                    for (Object v : flattenValues(args)) {
                        if (v != null && !String.valueOf(v).isEmpty()) count++;
                    }
                    yield (double) count;
                }
                case "MAX" -> {
                    double max = Double.NEGATIVE_INFINITY;
                    boolean found = false;
                    for (Object v : flattenValues(args)) {
                        if (isNumeric(v)) {
                            max = Math.max(max, toDouble(v));
                            found = true;
                        }
                    }
                    yield found ? max : 0.0;
                }
                case "MIN" -> {
                    double min = Double.POSITIVE_INFINITY;
                    boolean found = false;
                    for (Object v : flattenValues(args)) {
                        if (isNumeric(v)) {
                            min = Math.min(min, toDouble(v));
                            found = true;
                        }
                    }
                    yield found ? min : 0.0;
                }
                case "ROUND" -> {
                    double val = args.isEmpty() ? 0 : toDouble(args.get(0).value);
                    int scale = args.size() > 1 ? (int) toDouble(args.get(1).value) : 0;
                    yield BigDecimal.valueOf(val).setScale(Math.max(0, scale), RoundingMode.HALF_UP).doubleValue();
                }
                case "ABS" -> args.isEmpty() ? 0.0 : Math.abs(toDouble(args.get(0).value));
                case "IF" -> {
                    if (args.size() < 2) yield "";
                    boolean cond = toBoolean(args.get(0).value);
                    yield cond ? args.get(1).value : (args.size() > 2 ? args.get(2).value : false);
                }
                case "IFS" -> {
                    for (int i = 0; i + 1 < args.size(); i += 2) {
                        if (toBoolean(args.get(i).value)) {
                            yield args.get(i + 1).value;
                        }
                    }
                    yield "#N/A";
                }
                case "AND" -> {
                    boolean all = true;
                    for (Object v : flattenValues(args)) {
                        if (!toBoolean(v)) { all = false; break; }
                    }
                    yield all;
                }
                case "OR" -> {
                    boolean any = false;
                    for (Object v : flattenValues(args)) {
                        if (toBoolean(v)) { any = true; break; }
                    }
                    yield any;
                }
                case "CONCAT", "CONCATENATE" -> {
                    StringBuilder sb = new StringBuilder();
                    for (Object v : flattenValues(args)) {
                        sb.append(toStr(v));
                    }
                    yield sb.toString();
                }
                case "LEN" -> args.isEmpty() ? 0.0 : (double) toStr(args.get(0).value).length();
                case "SUMIF" -> evalSumIf(args);
                case "SUMIFS" -> evalSumIfs(args);
                case "VLOOKUP" -> evalVlookup(args);
                default -> "#NAME?";
            };
        }

        private double evalSumIf(List<ArgNode> args) {
            if (args.size() < 2) return 0.0;
            List<Object> range = args.get(0).value instanceof RangeRef r ? resolveRange(r) : List.of(args.get(0).value);
            Object criteria = args.get(1).value;
            List<Object> sumRange = args.size() >= 3
                    ? (args.get(2).value instanceof RangeRef r2 ? resolveRange(r2) : List.of(args.get(2).value))
                    : range;
            double sum = 0.0;
            int len = Math.min(range.size(), sumRange.size());
            for (int i = 0; i < len; i++) {
                if (matchesCriteria(range.get(i), criteria) && isNumeric(sumRange.get(i))) {
                    sum += toDouble(sumRange.get(i));
                }
            }
            return sum;
        }

        private double evalSumIfs(List<ArgNode> args) {
            if (args.size() < 3) return 0.0;
            List<Object> sumRange = args.get(0).value instanceof RangeRef r ? resolveRange(r) : List.of(args.get(0).value);
            List<List<Object>> criteriaRanges = new ArrayList<>();
            List<Object> criteriaValues = new ArrayList<>();
            for (int i = 1; i + 1 < args.size(); i += 2) {
                List<Object> cr = args.get(i).value instanceof RangeRef rr ? resolveRange(rr) : List.of(args.get(i).value);
                criteriaRanges.add(cr);
                criteriaValues.add(args.get(i + 1).value);
            }
            double sum = 0.0;
            for (int i = 0; i < sumRange.size(); i++) {
                boolean match = true;
                for (int c = 0; c < criteriaRanges.size(); c++) {
                    List<Object> cr = criteriaRanges.get(c);
                    Object val = i < cr.size() ? cr.get(i) : null;
                    if (!matchesCriteria(val, criteriaValues.get(c))) {
                        match = false;
                        break;
                    }
                }
                if (match && isNumeric(sumRange.get(i))) {
                    sum += toDouble(sumRange.get(i));
                }
            }
            return sum;
        }

        private Object evalVlookup(List<ArgNode> args) {
            if (args.size() < 3 || !(args.get(1).value instanceof RangeRef range)) {
                return "#N/A";
            }
            Object lookupKey = args.get(0).value;
            int colIndex = (int) toDouble(args.get(2).value);
            int[] start = parseCellRef(range.startRef);
            int[] end = parseCellRef(range.endRef);
            if (start == null || end == null || colIndex < 1) {
                return "#REF!";
            }
            int r1 = Math.min(start[0], end[0]);
            int r2 = Math.max(start[0], end[0]);
            int c1 = Math.min(start[1], end[1]);
            int targetCol = c1 + colIndex - 1;
            for (int r = r1; r <= r2; r++) {
                Object cellVal = resolver.resolve(r, c1);
                if (Objects.equals(toStr(cellVal), toStr(lookupKey))) {
                    return resolver.resolve(r, targetCol);
                }
            }
            return "#N/A";
        }

        private boolean matchesCriteria(Object val, Object criteria) {
            String crit = toStr(criteria).trim();
            if (crit.startsWith(">=")) return isNumeric(val) && toDouble(val) >= Double.parseDouble(crit.substring(2).trim());
            if (crit.startsWith("<=")) return isNumeric(val) && toDouble(val) <= Double.parseDouble(crit.substring(2).trim());
            if (crit.startsWith("<>") || crit.startsWith("!=")) return !Objects.equals(toStr(val), crit.substring(2).trim());
            if (crit.startsWith(">")) return isNumeric(val) && toDouble(val) > Double.parseDouble(crit.substring(1).trim());
            if (crit.startsWith("<")) return isNumeric(val) && toDouble(val) < Double.parseDouble(crit.substring(1).trim());
            if (crit.startsWith("=")) crit = crit.substring(1).trim();
            return Objects.equals(toStr(val), crit);
        }

        private boolean compare(Object left, Object right, String op) {
            if (isNumeric(left) && isNumeric(right)) {
                double l = toDouble(left);
                double r = toDouble(right);
                return switch (op) {
                    case "=" -> Double.compare(l, r) == 0;
                    case "<>", "!=" -> Double.compare(l, r) != 0;
                    case ">" -> l > r;
                    case "<" -> l < r;
                    case ">=" -> l >= r;
                    case "<=" -> l <= r;
                    default -> false;
                };
            }
            int cmp = toStr(left).compareTo(toStr(right));
            return switch (op) {
                case "=" -> cmp == 0;
                case "<>", "!=" -> cmp != 0;
                case ">" -> cmp > 0;
                case "<" -> cmp < 0;
                case ">=" -> cmp >= 0;
                case "<=" -> cmp <= 0;
                default -> false;
            };
        }

        private static boolean isNumeric(Object v) {
            if (v instanceof Number) return true;
            if (v == null) return false;
            String s = v.toString().trim();
            if (s.isEmpty()) return false;
            try {
                Double.parseDouble(s);
                return true;
            } catch (NumberFormatException e) {
                return false;
            }
        }

        private static double toDouble(Object v) {
            if (v instanceof Number n) return n.doubleValue();
            if (v == null) return 0.0;
            String s = v.toString().trim();
            if (s.isEmpty()) return 0.0;
            try {
                return Double.parseDouble(s);
            } catch (NumberFormatException e) {
                return 0.0;
            }
        }

        private static String toStr(Object v) {
            return v == null ? "" : String.valueOf(v);
        }

        private static boolean toBoolean(Object v) {
            if (v instanceof Boolean b) return b;
            if (v instanceof Number n) return n.doubleValue() != 0.0;
            if (v == null) return false;
            return Boolean.parseBoolean(v.toString()) || (!v.toString().isEmpty() && !"0".equals(v.toString()));
        }
    }

    private record ArgNode(Object value) {}

    private record RangeRef(String startRef, String endRef) {}
}
