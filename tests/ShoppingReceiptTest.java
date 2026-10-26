package cn.local.jiyibi;

/** 回放真实 ML Kit 原文和坐标；原始诊断报告存于 tests/fixtures/local-ocr。 */
public final class ShoppingReceiptTest {
    private static int checks;

    private ShoppingReceiptTest() { }

    public static void main(String[] args) {
        LedgerEntry image2 = ReceiptLayoutParser.parse(java.util.List.of(
                new ReceiptLine("记录时间", 134, 486, 306, 526),
                new ReceiptLine("來源", 136, 586, 220, 626),
                new ReceiptLine("备注", 133, 684, 219, 725),
                new ReceiptLine("购物>", 539, 100, 751, 146),
                new ReceiptLine("-49.00", 476, 258, 800, 338),
                new ReceiptLine("2026年10月24日20:10", 382, 486, 844, 526),
                new ReceiptLine("徵信支付账单同步", 380, 585, 731, 626),
                new ReceiptLine("Rigurgito家居用品", 382, 678, 746, 733)));
        RecognitionDrafts.prepare(image2, "local OCR replay", "2026-10-26T10:00:00", "");
        equal("49", image2.getAmount());
        equal("Rigurgito家居用品", image2.getShop());
        equal("", image2.getProduct());
        equal("2026-10-24", image2.getDate());
        equal("", image2.getCategory());
        equal("", image2.getNote());
        equal("draft", image2.getStatus());
        LedgerEntry image3 = ReceiptLayoutParser.parse(java.util.List.of(
                new ReceiptLine("天猫皮宝旗舰店 >", 55, 30, 507, 80),
                new ReceiptLine("peoples", 177, 160, 235, 173),
                new ReceiptLine("霜倍保湿特润 修护反复敏感肌", 62, 178, 353, 203),
                new ReceiptLine("20", 236, 346, 269, 372),
                new ReceiptLine("先入会再试用>确认收回购正装測立城20", 59, 416, 350, 434),
                new ReceiptLine("更多", 56, 761, 138, 804),
                new ReceiptLine("【U先派样皮宝舒缓修护特润霜... ¥3.73", 426, 139, 1222, 179),
                new ReceiptLine("5g", 400, 224, 444, 264),
                new ReceiptLine("|退货宝过敏包退假一赔四", 380, 288, 880, 332),
                new ReceiptLine("9小贴士 面霜使用全攻略", 408, 378, 882, 420),
                new ReceiptLine("0待取件包裹已送达GD汇景臺苑丰巢 【自堤柜】", 94, 510, 1046, 557),
                new ReceiptLine("延长收货", 438, 759, 601, 804),
                new ReceiptLine("已发货", 1094, 36, 1224, 78),
                new ReceiptLine("査着物流", 727, 764, 890, 802),
                new ReceiptLine("10.24 实付款 3.73", 835, 633, 1223, 682),
                new ReceiptLine("x1", 1182, 225, 1219, 254),
                new ReceiptLine("确认收货", 1013, 759, 1177, 803)));
        RecognitionDrafts.prepare(image3, "local OCR replay", "2026-10-26T10:00:00", "");
        equal("3.73", image3.getAmount());
        equal("皮宝旗舰店", image3.getShop());
        equal("【U先派样皮宝舒缓修护特润霜... 5g", image3.getProduct());
        equal("2026-10-24", image3.getDate());
        equal("", image3.getCategory());
        equal("", image3.getNote());
        equal("draft", image3.getStatus());
        LedgerEntry image4 = ReceiptLayoutParser.parse(java.util.List.of(
                new ReceiptLine("e琉光表带11.11", 57, 29, 418, 77),
                new ReceiptLine("适用小米手坏11表带NFC高颜值9Pro y6.9", 309, 121, 1112, 159),
                new ReceiptLine("双面同料华天格纹磁吸红米6表带", 309, 178, 900, 216),
                new ReceiptLine("x1", 1073, 176, 1106, 204),
                new ReceiptLine("|双面华夫格纹【粉色】磁吸扣-仅表带,表", 290, 240, 982, 282),
                new ReceiptLine("带适用:小米手环9/10/11 【标准/NFCv", 309, 298, 994, 334),
                new ReceiptLine("|7天无理由遇货>", 317, 362, 585, 401),
                new ReceiptLine("分亨商品 e联系商家 申靖退歉", 385, 456, 1093, 506),
                new ReceiptLine("订单号:261023-686235358852788 |复制", 38, 684, 798, 724),
                new ReceiptLine("商品快照:发生交易争议时,可作为判断依据>", 39, 752, 826, 788),
                new ReceiptLine("关联汀单:与此订单台并付款的所有订单》", 39, 816, 750, 852),
                new ReceiptLine("支付方式:多多支付>", 39, 881, 409, 917),
                new ReceiptLine("物流公司:极免速", 38, 945, 383, 981),
                new ReceiptLine("实付:¥6.9 (免运费)", 760, 594, 1124, 640),
                new ReceiptLine("快递单号:JT553901 85297001复制", 28, 1008, 694, 1048),
                new ReceiptLine("下单时间:2026-10-23 18:01:48", 26, 1073, 608, 1113),
                new ReceiptLine("拼单时间:2026-10-23 18:01:51", 23, 1138, 604, 1177),
                new ReceiptLine("|发货时间:2026-10-24 10:08:39", 22, 1200, 606, 1238)));
        RecognitionDrafts.prepare(image4, "local OCR replay", "2026-10-26T10:00:00", "");
        equal("6.9", image4.getAmount());
        equal("琉光表带", image4.getShop());
        equal("适用小米手坏11表带NFC高颜值9Pro 双面同料华天格纹磁吸红米6表带 双面华夫格纹【粉色】磁吸扣-仅表带,表 带适用:小米手环9/10/11 【标准/NFCv", image4.getProduct());
        equal("2026-10-23", image4.getDate());
        equal("", image4.getCategory());
        equal("", image4.getNote());
        equal("draft", image4.getStatus());
        verifyFlexibleLayouts();
        System.out.println("PASS: " + checks + " shopping receipt checks");
    }

    /** 构造排版变化的边界测试；不将这些文字视为模型识别结果。 */
    private static void verifyFlexibleLayouts() {
        LedgerEntry splitArrow = ReceiptLayoutParser.parse(java.util.List.of(
                new ReceiptLine("小蓝生活", 20, 20, 180, 50),
                new ReceiptLine("品牌认证", 200, 20, 330, 50),
                new ReceiptLine("›", 350, 28, 360, 44),
                new ReceiptLine("家用玻璃收纳盒 ¥28.00", 20, 360, 500, 400),
                new ReceiptLine("透明 500ml", 20, 700, 300, 740),
                new ReceiptLine("7天无理由退货 >", 20, 800, 400, 840),
                new ReceiptLine("实付款 ¥26.00", 20, 900, 400, 940)));
        equal("小蓝生活 品牌认证", splitArrow.getShop());
        equal("家用玻璃收纳盒 透明 500ml", splitArrow.getProduct());
        equal("26", splitArrow.getAmount());
        equal("", splitArrow.getCategory());
        equal("", splitArrow.getNote());

        LedgerEntry noProduct = ReceiptLayoutParser.parse(java.util.List.of(
                new ReceiptLine("小蓝生活 ＞", 20, 20, 260, 60),
                new ReceiptLine("查看物流 >", 20, 100, 300, 140),
                new ReceiptLine("实付金额 18.00", 20, 200, 350, 240)));
        equal("小蓝生活", noProduct.getShop());
        equal("", noProduct.getProduct());
        equal("18", noProduct.getAmount());

        LedgerEntry noAmount = ReceiptLayoutParser.parse(java.util.List.of(
                new ReceiptLine("家居小铺 >", 20, 20, 260, 60),
                new ReceiptLine("迷你玻璃收纳盒", 20, 200, 400, 240),
                new ReceiptLine("下单时间 2026-10-25", 20, 400, 450, 440)));
        equal("家居小铺", noAmount.getShop());
        equal("迷你玻璃收纳盒", noAmount.getProduct());
        equal("", noAmount.getAmount());

        LedgerEntry onlyServices = ReceiptLayoutParser.parse(java.util.List.of(
                new ReceiptLine("查看物流 >", 20, 20, 260, 60),
                new ReceiptLine("联系商家 >", 20, 100, 260, 140),
                new ReceiptLine("订单信息 >", 20, 180, 260, 220),
                new ReceiptLine("实付款 26.00", 20, 300, 350, 340)));
        equal("", onlyServices.getShop());
        equal("", onlyServices.getProduct());
        equal("26", onlyServices.getAmount());

        LedgerEntry ambiguous = ReceiptLayoutParser.parse(java.util.List.of(
                new ReceiptLine("小蓝生活 >", 20, 20, 260, 60),
                new ReceiptLine("家用玻璃收纳盒", 200, 120, 600, 160),
                new ReceiptLine("小绿生活 >", 20, 220, 260, 260),
                new ReceiptLine("家用塑料收纳盒", 200, 320, 600, 360),
                new ReceiptLine("实付款 26.00", 20, 500, 350, 540)));
        equal("", ambiguous.getShop());
        equal("", ambiguous.getProduct());
        equal("26", ambiguous.getAmount());

        LedgerEntry shortBrand = ReceiptLayoutParser.parse(java.util.List.of(
                new ReceiptLine("e家 回头客好店 >", 20, 20, 400, 60),
                new ReceiptLine("实付款 26.00", 20, 300, 350, 340)));
        equal("e家 回头客好店", shortBrand.getShop());

        LedgerEntry existing = ReceiptLayoutParser.parse(java.util.List.of(
                new ReceiptLine("商户名称 小蓝咖啡", 20, 20, 450, 60),
                new ReceiptLine("商品名称 冰拿铁", 20, 100, 450, 140),
                new ReceiptLine("实付金额 26.00", 20, 200, 450, 240)));
        equal("小蓝咖啡", existing.getShop());
        equal("冰拿铁", existing.getProduct());
    }

    private static void equal(String expected, String actual) {
        checks++;
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected [" + expected + "] but got [" + actual + "]");
        }
    }
}
