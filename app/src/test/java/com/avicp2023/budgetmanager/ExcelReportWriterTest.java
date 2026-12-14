package com.avicp2023.budgetmanager;

import org.junit.Test;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.*;

public class ExcelReportWriterTest {
    @Test
    public void writesMonthlyAndYearlySheetsWithValidEditableCharts() throws Exception {
        List<BudgetDb.CategoryTotal> expenses=new ArrayList<>();
        expenses.add(new BudgetDb.CategoryTotal(1L,"מזון","🛒",50000L));
        expenses.add(new BudgetDb.CategoryTotal(2L,"חשבונות","💡",25000L));
        List<BudgetDb.CategoryTotal> incomes=new ArrayList<>();
        incomes.add(new BudgetDb.CategoryTotal(3L,"משכורת","💼",900000L));
        List<BudgetDb.TransactionRecord> transactions=new ArrayList<>();
        transactions.add(new BudgetDb.TransactionRecord(10L,"EXPENSE",12500L,1L,
                "מזון","🛒","קניות","2026-12-03","כרטיס אשראי",0L));

        ExcelReportWriter.ReportData monthly=new ExcelReportWriter.ReportData(
                "חודשי","2026-12-15","2027-01-14",900000L,75000L,
                900000L,62500L,expenses,incomes,transactions);
        ExcelReportWriter.ReportData yearly=new ExcelReportWriter.ReportData(
                "שנתי","2026-01-01","2026-12-31",1200000L,300000L,
                1100000L,280000L,expenses,incomes,transactions);

        ByteArrayOutputStream output=new ByteArrayOutputStream();
        ExcelReportWriter.write(output,monthly,yearly);

        Map<String,String> files=readZip(output.toByteArray());
        assertTrue(files.containsKey("xl/worksheets/sheet1.xml"));
        assertTrue(files.containsKey("xl/worksheets/sheet2.xml"));
        assertTrue(files.containsKey("xl/worksheets/sheet3.xml"));
        assertTrue(files.containsKey("xl/worksheets/sheet4.xml"));
        assertTrue(files.containsKey("xl/drawings/charts/chart1.xml"));
        assertTrue(files.containsKey("xl/drawings/charts/chart2.xml"));
        assertTrue(files.containsKey("xl/drawings/drawing1.xml"));
        assertTrue(files.containsKey("xl/drawings/drawing2.xml"));

        String workbook=files.get("xl/workbook.xml");
        assertTrue(workbook.contains("name=\"חודשי\""));
        assertTrue(workbook.contains("name=\"תנועות חודש\""));
        assertTrue(workbook.contains("name=\"שנתי\""));
        assertTrue(workbook.contains("name=\"תנועות שנה\""));

        assertTrue(files.get("xl/worksheets/sheet1.xml").contains("<drawing r:id=\"rId1\"/>"));
        assertTrue(files.get("xl/worksheets/sheet3.xml").contains("<drawing r:id=\"rId1\"/>"));
        assertTrue(files.get("xl/worksheets/_rels/sheet1.xml.rels").contains("/xl/drawings/drawing1.xml"));
        assertTrue(files.get("xl/worksheets/_rels/sheet3.xml.rels").contains("/xl/drawings/drawing2.xml"));
        assertTrue(files.get("xl/drawings/_rels/drawing1.xml.rels").contains("/xl/drawings/charts/chart1.xml"));
        assertTrue(files.get("xl/drawings/_rels/drawing2.xml.rels").contains("/xl/drawings/charts/chart2.xml"));
        assertTrue(files.get("[Content_Types].xml").contains("/xl/drawings/charts/chart1.xml"));
        assertTrue(files.get("[Content_Types].xml").contains("/xl/drawings/charts/chart2.xml"));

        for(Map.Entry<String,String> entry:files.entrySet()) {
            if(entry.getKey().endsWith(".xml")||entry.getKey().endsWith(".rels"))
                parseXml(entry.getValue());
        }

        for(String chartName:new String[]{"xl/drawings/charts/chart1.xml","xl/drawings/charts/chart2.xml"}) {
            String chart=files.get(chartName);
            assertTrue(chart.contains("<c:varyColors val=\"1\"/>"));
            assertTrue(chart.contains("<c:cat><c:strRef>"));
            assertTrue(chart.contains("<c:val><c:numRef>"));
            assertTrue(chart.contains("<c:legend>"));
            assertTrue(chart.contains("<c:ptCount val=\"2\"/>"));
            assertTrue(chart.contains("חלוקת הוצאות"));
        }
        assertTrue(files.get("xl/worksheets/sheet2.xml").contains("קניות"));
        assertTrue(files.get("xl/worksheets/sheet4.xml").contains("כרטיס אשראי"));
    }

    @Test
    public void omitsChartPartsWhenPeriodHasNoExpenses() throws Exception {
        ExcelReportWriter.ReportData empty=new ExcelReportWriter.ReportData(
                "חודשי","2026-12-01","2026-12-31",0L,0L,0L,0L,
                new ArrayList<>(),new ArrayList<>(),new ArrayList<>());
        ByteArrayOutputStream output=new ByteArrayOutputStream();
        ExcelReportWriter.write(output,empty,empty);
        Map<String,String> files=readZip(output.toByteArray());
        assertFalse(files.containsKey("xl/charts/chart1.xml"));
        assertFalse(files.containsKey("xl/charts/chart2.xml"));
        assertFalse(files.containsKey("xl/drawings/drawing1.xml"));
        assertFalse(files.containsKey("xl/worksheets/_rels/sheet1.xml.rels"));
    }

    private static Map<String,String> readZip(byte[] bytes) throws Exception {
        Map<String,String> files=new HashMap<>();
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes),StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while((entry=zip.getNextEntry())!=null) {
                files.put(entry.getName(),new String(zip.readAllBytes(),StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return files;
    }

    private static void parseXml(String xml) throws Exception {
        DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
        Document document=factory.newDocumentBuilder().parse(
                new InputSource(new StringReader(xml)));
        assertNotNull(document.getDocumentElement());
    }
}