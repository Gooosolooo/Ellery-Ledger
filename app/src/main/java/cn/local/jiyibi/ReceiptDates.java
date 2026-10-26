package cn.local.jiyibi;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 账单日期优先级与本次读取日期回退；不从订单号、促销或物流日期推断消费日期。 */
final class ReceiptDates {
    private static final Pattern FULL = Pattern.compile("(?<!\\d)(20\\d{2})\\s*[年/.-]\\s*(\\d{1,2})\\s*[月/.-]\\s*(\\d{1,2})\\s*日?(?!\\d)");
    private static final Pattern SHORT = Pattern.compile("(?<![\\d/.-])(\\d{1,2})\\s*[月/.-]\\s*(\\d{1,2})日?(?![\\d/.-])");
    private static final String[] PRIORITIES = {
        "支付时间|付款时间|交易时间|付款时问|支付时问",
        "下单时间|拼单时间|创建时间|成交时间",
        "记录时间"
    };
    private static final String LOGISTICS = ".*(?:发货|签收|物流|送达|取件|快递).*";

    private ReceiptDates() { }

    static String fullDate(String text) {
        for (String keys : PRIORITIES) {
            String values = labelValues(text, keys);
            Set<String> dates = fullDates(values);
            if (!dates.isEmpty()) { return unique(dates); }
            if (!shortDates(values, 2000).isEmpty()) { return ""; }
        }
        StringBuilder eligible = new StringBuilder();
        for (String line : text.split("\\n")) {
            if (!line.matches(LOGISTICS)) { eligible.append(line).append('\n'); }
        }
        return unique(fullDates(eligible.toString()));
    }

    static String resolve(String text, LocalDate readDate) {
        for (String keys : PRIORITIES) {
            String values = labelValues(text, keys);
            Set<String> full = fullDates(values);
            if (!full.isEmpty()) { return full.size() == 1 ? unique(full) : readDate.toString(); }
            Set<String> dates = shortDates(values, readDate.getYear());
            if (!dates.isEmpty()) { return dates.size() == 1 ? unique(dates) : readDate.toString(); }
        }
        String full = fullDate(text);
        if (!full.isEmpty()) { return full; }
        // 无标签的月日仅允许出现在实付金额前，防止把 11.11 促销或型号 9/10/11 当日期。
        Set<String> dates = new LinkedHashSet<>();
        for (String line : text.split("\\n")) {
            Matcher paid = Pattern.compile("^\\s*(\\d{1,2}\\s*[月./-]\\s*\\d{1,2}日?)\\s+实付").matcher(line);
            if (paid.find()) { dates.addAll(shortDates(paid.group(1), readDate.getYear())); }
        }
        return dates.size() == 1 ? unique(dates) : readDate.toString();
    }

    private static String labelValues(String text, String keys) {
        StringBuilder result = new StringBuilder();
        String[] lines = text.split("\\n");
        Pattern label = Pattern.compile("^\\s*(?:" + keys + ")\\s*[:：]?\\s*(.*)$");
        for (int index = 0; index < lines.length; index++) {
            Matcher matcher = label.matcher(lines[index]);
            if (matcher.matches()) {
                String value = matcher.group(1);
                result.append(value.isBlank() && index + 1 < lines.length ? lines[index + 1] : value).append('\n');
            }
        }
        return result.toString();
    }

    private static Set<String> fullDates(String text) {
        Set<String> dates = new LinkedHashSet<>();
        Matcher matcher = FULL.matcher(text);
        while (matcher.find()) {
            add(dates, matcher.group(1), matcher.group(2), matcher.group(3));
        }
        return dates;
    }

    private static Set<String> shortDates(String text, int year) {
        Set<String> dates = new LinkedHashSet<>();
        Matcher matcher = SHORT.matcher(text);
        while (matcher.find()) { add(dates, String.valueOf(year), matcher.group(1), matcher.group(2)); }
        return dates;
    }

    private static void add(Set<String> dates, String year, String month, String day) {
        try {
            dates.add(LocalDate.of(Integer.parseInt(year), Integer.parseInt(month), Integer.parseInt(day)).toString());
        } catch (RuntimeException exception) {
            // OCR 日期不合法时交给读取日期回退，不修正为其他月份或天数。
        }
    }

    private static String unique(Set<String> dates) {
        return dates.size() == 1 ? dates.iterator().next() : "";
    }
}
