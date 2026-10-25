package cn.local.jiyibi;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** 执行生产方法，验证五列事项格式、冒号拆分、六列兼容与稳定导入标识。 */
public final class ExcelTransferTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        LedgerEntry full = entry("Coffee & Co", "Tea <milk>\nlarge");
        full.setNote("taste <good> & useful\nsecond line");
        LedgerEntry onlyShop = entry("Only Brand", "");
        LedgerEntry onlyProduct = entry("", "Only Product");
        LedgerEntry draft = new LedgerEntry();
        byte[] workbook = ExcelTransfer.write(List.of(full, onlyShop, onlyProduct, draft));
        String sheet = sheetXml(workbook);
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document document = factory.newDocumentBuilder().parse(new ByteArrayInputStream(sheet.getBytes(StandardCharsets.UTF_8)));
        NodeList rows = document.getElementsByTagNameNS("*", "row");
        equal("4", String.valueOf(rows.getLength()));
        List<String> headers = new ArrayList<>();
        NodeList headerCells = ((Element) rows.item(0)).getElementsByTagNameNS("*", "c");
        for (int index = 0; index < headerCells.getLength(); index++) {
            headers.add(headerCells.item(index).getTextContent());
        }
        equal("日期|事项|类别|金额|备注", String.join("|", headers));
        equal("A1:E4", ((Element) document.getElementsByTagNameNS("*", "autoFilter").item(0)).getAttribute("ref"));
        NodeList firstCells = ((Element) rows.item(1)).getElementsByTagNameNS("*", "c");
        equal("5", String.valueOf(firstCells.getLength()));
        equal("Coffee & Co: Tea <milk>\nlarge", firstCells.item(1).getTextContent());
        equal("Only Brand: ", ((Element) rows.item(2)).getElementsByTagNameNS("*", "c").item(1).getTextContent());
        equal("Only Product", ((Element) rows.item(3)).getElementsByTagNameNS("*", "c").item(1).getTextContent());
        Element dateCell = (Element) firstCells.item(0);
        equal("A2", dateCell.getAttribute("r"));
        equal("1", dateCell.getAttribute("s"));
        equal("", dateCell.getAttribute("t"));
        Element amountCell = (Element) firstCells.item(3);
        equal("D2", amountCell.getAttribute("r"));
        equal("2", amountCell.getAttribute("s"));
        equal("", amountCell.getAttribute("t"));
        equal("28.00", amountCell.getTextContent());
        ExcelTransfer.ImportResult parsed = ExcelTransfer.read(workbook);
        equal("3", String.valueOf(parsed.getEntries().size()));
        equal("0", String.valueOf(parsed.getSkippedRows().size()));
        equal(full.getShop(), parsed.getEntries().get(0).getShop());
        equal(full.getProduct(), parsed.getEntries().get(0).getProduct());
        equal(full.getNote(), parsed.getEntries().get(0).getNote());
        equal(full.getDate(), parsed.getEntries().get(0).getDate());
        equal("日用", parsed.getEntries().get(0).getCategory());
        equal("28", parsed.getEntries().get(0).getAmount());
        equal("Only Brand", parsed.getEntries().get(1).getShop());
        equal("", parsed.getEntries().get(1).getProduct());
        equal("", parsed.getEntries().get(2).getShop());
        equal("Only Product", parsed.getEntries().get(2).getProduct());
        equal("Only Brand", onlyShop.getShop());
        equal("", onlyShop.getProduct());
        equal("", onlyShop.validationError());
        equal("", onlyProduct.validationError());
        LedgerEntry missing = entry("   ", " ");
        truth(!missing.validationError().isEmpty());
        try {
            ExcelTransfer.write(List.of(missing));
            throw new AssertionError("empty confirmed item must not be exported");
        } catch (IOException expected) {
            truth(expected.getMessage().contains("事项"));
        }
        String legacy = "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>"
                + row(1, new String[]{"日期", "事项", "类别", "金额", "备注"})
                + row(2, new String[]{"2026-10-23", "Legacy combined item", "日用", "12.30", "old note"})
                + "</sheetData></worksheet>";
        List<LedgerEntry> old = ExcelTransfer.read(replaceSheet(workbook, legacy)).getEntries();
        equal("1", String.valueOf(old.size()));
        equal("", old.get(0).getShop());
        equal("Legacy combined item", old.get(0).getProduct());
        equal("12.3", old.get(0).getAmount());
        equal("old note", old.get(0).getNote());
        String split = "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>"
                + row(1, new String[]{"日期", "店铺/品牌", "商品名称", "类别", "金额", "备注"})
                + row(2, new String[]{"2026-10-23", "Only shop on import", "", "日用", "15.00", ""})
                + row(3, new String[]{"2026-10-23", "Brand: Branch", "Tea：Large", "日用", "15.00", "six columns"})
                + row(4, new String[]{"2026-10-23", "", "", "日用", "15.00", ""})
                + "</sheetData></worksheet>";
        ExcelTransfer.ImportResult splitResult = ExcelTransfer.read(replaceSheet(workbook, split));
        equal("2", String.valueOf(splitResult.getEntries().size()));
        equal("", splitResult.getEntries().get(0).getShop());
        equal("Only shop on import", splitResult.getEntries().get(0).getProduct());
        equal("Brand: Branch", splitResult.getEntries().get(1).getShop());
        equal("Tea：Large", splitResult.getEntries().get(1).getProduct());
        equal("six columns", splitResult.getEntries().get(1).getNote());
        equal("4", splitResult.getSkippedRows().get(0));
        verifySeparators(workbook);
        verifySharedString(workbook);
        byte[] draftWorkbook = ExcelTransfer.write(List.of(draft));
        truth(ExcelTransfer.read(draftWorkbook).getEntries().isEmpty());
        truth(sheetXml(draftWorkbook).contains("A1:E1"));
        equal("Coffee & Co", full.getShop());
        equal("Tea <milk>\nlarge", full.getProduct());
        System.out.println("PASS: " + checks + " Excel format and item splitting checks");
    }

    private static void verifySeparators(byte[] workbook) throws Exception {
        String[][] cases = {
                {"星巴克: 拿铁", "星巴克", "拿铁"},
                {"星巴克:拿铁", "星巴克", "拿铁"},
                {"星巴克：拿铁", "星巴克", "拿铁"},
                {"星巴克： 拿铁", "星巴克", "拿铁"},
                {"  星巴克 :   拿铁  ", "星巴克", "拿铁"},
                {"拿铁", "", "拿铁"},
                {" 店铺：套餐: 拿铁：蛋糕 ", "店铺", "套餐: 拿铁：蛋糕"},
                {"店铺: 套餐：拿铁: 蛋糕", "店铺", "套餐：拿铁: 蛋糕"},
                {": 拿铁", "", "拿铁"},
                {"：拿铁", "", "拿铁"},
                {"星巴克: ", "星巴克", ""},
                {"星巴克：", "星巴克", ""},
                {"星巴克: 商品一\n商品二", "星巴克", "商品一\n商品二"},
                {"A & B: Tea <milk>", "A & B", "Tea <milk>"},
                {" coffee no colon ", "", "coffee no colon"}
        };
        StringBuilder sheet = new StringBuilder("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>")
                .append(row(1, new String[]{"日期", "事项", "类别", "金额", "备注"}));
        for (int index = 0; index < cases.length; index++) {
            sheet.append(row(index + 2, new String[]{"2026-10-23", cases[index][0], "日用", "12.30", "note " + index}));
        }
        int invalidRow = cases.length + 2;
        sheet.append(row(invalidRow, new String[]{"2026-10-23", ": ", "日用", "12.30", "invalid"}));
        sheet.append("</sheetData></worksheet>");
        byte[] fixture = replaceSheet(workbook, sheet.toString());
        ExcelTransfer.ImportResult result = ExcelTransfer.read(fixture);
        equal(String.valueOf(cases.length), String.valueOf(result.getEntries().size()));
        equal("1", String.valueOf(result.getSkippedRows().size()));
        equal(String.valueOf(invalidRow), result.getSkippedRows().get(0));
        ExcelTransfer.ImportResult repeated = ExcelTransfer.read(fixture);
        for (int index = 0; index < cases.length; index++) {
            LedgerEntry entry = result.getEntries().get(index);
            equal(cases[index][1], entry.getShop());
            equal(cases[index][2], entry.getProduct());
            equal("note " + index, entry.getNote());
            equal("12.3", entry.getAmount());
            equal(LedgerEntry.CONFIRMED, entry.getStatus());
            // 旧版本按原事项生成标识，改变拆分方式不能改变同一原文件行的标识。
            String key = "2026-10-23\u0000" + cases[index][0].trim() + "\u0000日用\u000012.3\u0000note "
                    + index + "\u0000" + (index + 2);
            equal(UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString(), entry.getId());
            equal(entry.getId(), repeated.getEntries().get(index).getId());
        }
        List<LedgerEntry> roundTrip = ExcelTransfer.read(ExcelTransfer.write(result.getEntries())).getEntries();
        equal(String.valueOf(cases.length), String.valueOf(roundTrip.size()));
        for (int index = 0; index < cases.length; index++) {
            equal(cases[index][1], roundTrip.get(index).getShop());
            equal(cases[index][2], roundTrip.get(index).getProduct());
            equal("note " + index, roundTrip.get(index).getNote());
        }
    }

    private static void verifySharedString(byte[] workbook) throws Exception {
        String header = row(1, new String[]{"日期", "事项", "类别", "金额", "备注"});
        String data = "<row r=\"2\"><c r=\"A2\" t=\"inlineStr\"><is><t>2026-10-23</t></is></c>"
                + "<c r=\"B2\" t=\"s\"><v>0</v></c><c r=\"C2\" t=\"inlineStr\"><is><t>餐饮</t></is></c>"
                + "<c r=\"D2\"><f>20+8</f><v>28.00</v></c>"
                + "<c r=\"E2\" t=\"inlineStr\"><is><t>shared string</t></is></c></row>";
        String sheet = "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>"
                + header + data + "</sheetData></worksheet>";
        byte[] fixture = replacePart(replaceSheet(workbook, sheet), "xl/sharedStrings.xml",
                "<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><si><t>星巴克: 拿铁</t></si></sst>");
        ExcelTransfer.ImportResult result = ExcelTransfer.read(fixture);
        equal("1", String.valueOf(result.getEntries().size()));
        equal("星巴克", result.getEntries().get(0).getShop());
        equal("拿铁", result.getEntries().get(0).getProduct());
        equal("28", result.getEntries().get(0).getAmount());
        equal("shared string", result.getEntries().get(0).getNote());
        truth(result.getSkippedRows().isEmpty());
    }

    private static LedgerEntry entry(String shop, String product) {
        LedgerEntry entry = new LedgerEntry();
        entry.setShop(shop);
        entry.setProduct(product);
        entry.setDate("2026-10-23");
        entry.setCategory("日用");
        entry.setAmount("28.00");
        entry.setStatus(LedgerEntry.CONFIRMED);
        return entry;
    }

    private static String row(int row, String[] values) {
        StringBuilder xml = new StringBuilder("<row r=\"").append(row).append("\">");
        for (int index = 0; index < values.length; index++) {
            xml.append("<c r=\"").append((char) ('A' + index)).append(row)
                    .append("\" t=\"inlineStr\"><is><t>")
                    .append(values[index].replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"))
                    .append("</t></is></c>");
        }
        return xml.append("</row>").toString();
    }

    private static String sheetXml(byte[] workbook) throws IOException {
        try (ZipInputStream input = new ZipInputStream(new ByteArrayInputStream(workbook))) {
            ZipEntry entry;
            while ((entry = input.getNextEntry()) != null) {
                if ("xl/worksheets/sheet1.xml".equals(entry.getName())) {
                    return new String(input.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        throw new IOException("sheet missing");
    }

    private static byte[] replaceSheet(byte[] workbook, String sheet) throws IOException {
        return replacePart(workbook, "xl/worksheets/sheet1.xml", sheet);
    }

    private static byte[] replacePart(byte[] workbook, String partName, String replacement) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        boolean found = false;
        try (ZipInputStream input = new ZipInputStream(new ByteArrayInputStream(workbook));
                ZipOutputStream output = new ZipOutputStream(bytes)) {
            ZipEntry entry;
            while ((entry = input.getNextEntry()) != null) {
                output.putNextEntry(new ZipEntry(entry.getName()));
                if (partName.equals(entry.getName())) {
                    found = true;
                    output.write(replacement.getBytes(StandardCharsets.UTF_8));
                } else {
                    output.write(input.readAllBytes());
                }
                output.closeEntry();
            }
            if (!found) {
                output.putNextEntry(new ZipEntry(partName));
                output.write(replacement.getBytes(StandardCharsets.UTF_8));
                output.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private static void equal(String expected, String actual) {
        checks++;
        if (!expected.equals(actual)) {
            throw new AssertionError("expected [" + expected + "] got [" + actual + "]");
        }
    }

    private static void truth(boolean condition) {
        checks++;
        if (!condition) {
            throw new AssertionError("condition failed");
        }
    }
}
