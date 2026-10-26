package cn.local.jiyibi;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** 结合店铺入口、文字顺序和商品区域提取字段；坐标只用于区分同一行与图片文字。 */
final class ShoppingCardExtractor {
    private static final int MIN_SHOP_LENGTH = 2;
    private static final int MAX_SHOP_LENGTH = 120;
    private static final Pattern ARROW = Pattern.compile("[>›》〉＞❯»]");
    private static final Pattern SERVICE = Pattern.compile(".*(?:退货宝|过敏包退|假一赔|无理由|小贴士|全攻略|待取件|包裹|联系商家|联系卖家|联系客服|分享商品|申请退款|申请售后|商品总价|店铺优惠|平台优惠|查看物流|延长收货|确认收货|商品快照|订单保障).*");
    private static final Pattern HEADER_UI = Pattern.compile(".*(?:账单|订单|实付|付款|支付|物流|已发货|待发货|待收货|已签收|交易成功|购物|更多|返回|优惠|运费|保障|先入会|回购正装|立即|领券|猜你喜欢).*");
    private static final Pattern STORE_SUFFIX = Pattern.compile(".*(?:旗舰店|专卖店|专营店|官方店|企业店|自营店|食品店|零食店|家居店|数码店|百货店)(?:\\s.*)?$");
    private static final Pattern META = Pattern.compile(".*(?:好评率|客服满意度|回头客|直播中|品牌认证|粉丝数|进店逛逛).*");
    private static final Pattern PRICE_SUFFIX = Pattern.compile("\\s+[¥￥yY]\\s*\\d+(?:[.]\\d{1,2})?\\s*$");
    private static final Pattern QUANTITY_SUFFIX = Pattern.compile("\\s*[x×X]\\s*\\d+\\s*$");
    private static final Pattern LETTER = Pattern.compile(".*[\\p{IsHan}A-Za-z].*");
    private static final Pattern SHOPPING_CONTEXT = Pattern.compile("(?s).*(?:实付|订单号|订单信息|下单时间|商品总价|已发货|待发货|待收货|确认收货).*");

    private ShoppingCardExtractor() { }

    static void fill(List<ReceiptLine> input, LedgerEntry entry) {
        if (!SHOPPING_CONTEXT.matcher(entry.getSourceText()).matches()) {
            return;
        }
        List<ReceiptLine> lines = new ArrayList<>(input);
        lines.sort(Comparator.comparingInt(ReceiptLine::getTop).thenComparingInt(ReceiptLine::getLeft));
        List<ReceiptLine> headers = arrowHeaders(lines);
        if (headers.isEmpty()) {
            for (ReceiptLine line : lines) {
                if (validShop(line.getText()) && STORE_SUFFIX.matcher(cleanShop(line.getText())).matches()) {
                    headers.add(line);
                }
            }
        }
        // 多个不同店铺不合并成一笔；保留金额和已明确的标签字段供用户核对。
        Map<String, ReceiptLine> distinct = new LinkedHashMap<>();
        for (ReceiptLine header : headers) {
            distinct.putIfAbsent(cleanShop(header.getText()), header);
        }
        if (distinct.size() > 1) {
            return;
        }
        ReceiptLine header = distinct.isEmpty() ? legacyHeader(lines) : distinct.values().iterator().next();
        if (header == null) {
            return;
        }
        String shop = cleanShop(header.getText());
        if (entry.getShop().isBlank() || cleanShop(entry.getShop()).equals(shop)) {
            entry.setShop(shop);
        }
        ReceiptLine title = findTitle(lines, header, !distinct.isEmpty());
        if (title == null) {
            return;
        }
        List<String> product = new ArrayList<>();
        for (ReceiptLine line : lines) {
            if (line.getTop() < title.getTop()) {
                continue;
            }
            String text = line.getText().trim();
            if (boundary(text)) {
                break;
            }
            // 不再用“标题下方几倍字高”截断规格；由服务、金额或订单信息结束商品区域。
            if (line.getLeft() < title.getLeft() - title.height() * 1.5 || META.matcher(text).matches()) {
                continue;
            }
            String value = cleanProduct(text);
            if (!value.isEmpty() && LETTER.matcher(value).matches()) {
                product.add(value);
            }
        }
        if (!product.isEmpty()) {
            entry.setProduct(String.join(" ", product));
        }
    }

    /** OCR 可能将店名、认证标签、箭头拆成多个文字块，按同行从左至右合并到箭头。 */
    private static List<ReceiptLine> arrowHeaders(List<ReceiptLine> lines) {
        List<ReceiptLine> headers = new ArrayList<>();
        for (ReceiptLine arrow : lines) {
            if (!ARROW.matcher(arrow.getText()).find()) {
                continue;
            }
            List<ReceiptLine> row = new ArrayList<>();
            for (ReceiptLine line : lines) {
                int overlap = Math.min(line.getBottom(), arrow.getBottom()) - Math.max(line.getTop(), arrow.getTop());
                if (line.getLeft() <= arrow.getLeft() && overlap >= Math.min(line.height(), arrow.height()) * 0.5) {
                    row.add(line);
                }
            }
            row.sort(Comparator.comparingInt(ReceiptLine::getLeft));
            StringBuilder text = new StringBuilder();
            int left = arrow.getLeft();
            int top = arrow.getTop();
            int bottom = arrow.getBottom();
            for (ReceiptLine cell : row) {
                if (text.length() > 0) {
                    text.append(' ');
                }
                text.append(cell.getText());
                left = Math.min(left, cell.getLeft());
                top = Math.min(top, cell.getTop());
                bottom = Math.max(bottom, cell.getBottom());
            }
            String candidate = ARROW.split(text.toString(), 2)[0].trim();
            if (validShop(candidate) && !candidate.matches("品牌认证|官方认证|认证商家|品牌|回头客好店|直播中")) {
                headers.add(new ReceiptLine(candidate, left, top, arrow.getRight(), bottom));
            }
        }
        return headers;
    }

    private static ReceiptLine legacyHeader(List<ReceiptLine> lines) {
        for (ReceiptLine candidate : lines) {
            if (validShop(candidate.getText()) && findTitle(lines, candidate, false) != null) {
                return candidate;
            }
        }
        return null;
    }

    private static ReceiptLine findTitle(List<ReceiptLine> lines, ReceiptLine header, boolean hasEntryEvidence) {
        ReceiptLine aligned = null;
        ReceiptLine fallback = null;
        for (ReceiptLine line : lines) {
            if (line.getTop() < header.getBottom()) {
                continue;
            }
            String text = line.getText().trim();
            if (boundary(text)) {
                break;
            }
            String value = cleanProduct(text);
            if (value.length() < 4 || !LETTER.matcher(value).matches() || META.matcher(text).matches()
                    || ARROW.matcher(text).find()) {
                continue;
            }
            boolean indented = line.getLeft() > header.getLeft() + header.height();
            if (PRICE_SUFFIX.matcher(text).find() && (indented || hasEntryEvidence)) {
                return line;
            }
            if (aligned == null && indented) {
                aligned = line;
            }
            if (fallback == null && hasEntryEvidence) {
                fallback = line;
            }
        }
        return aligned != null ? aligned : fallback;
    }

    private static boolean boundary(String text) {
        return SERVICE.matcher(text).matches() || ReceiptParser.hasAmountLabel(text) || ReceiptParser.isField(text);
    }

    private static boolean validShop(String text) {
        String shop = cleanShop(text);
        return shop.length() >= MIN_SHOP_LENGTH && shop.length() <= MAX_SHOP_LENGTH
                && LETTER.matcher(shop).matches() && !ReceiptParser.isField(shop)
                && !HEADER_UI.matcher(shop).matches() && !SERVICE.matcher(shop).matches();
    }

    private static String cleanProduct(String text) {
        return PRICE_SUFFIX.matcher(QUANTITY_SUFFIX.matcher(text).replaceFirst("")).replaceFirst("")
                .replaceFirst("^[|丨]", "").trim();
    }

    private static String cleanShop(String text) {
        String shop = text.trim().replaceFirst("^(?:天猫|淘宝)\\s*", "");
        // 仅保留旧促销卡片的图标兼容，普通入口中的单字母品牌前缀不删改。
        if (shop.endsWith("11.11")) {
            shop = shop.replaceFirst("^[A-Za-z](?=[\\p{IsHan}])", "");
        }
        return shop.replaceAll("\\s*11[.]11\\s*$", "")
                .replaceAll("[ >›》〉＞❯»]+$", "").trim();
    }
}
