package com.avicp2023.budgetmanager;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Creates a self-contained XLSX report without external libraries.
 * The workbook contains a formatted period summary, a native Excel pie chart,
 * category breakdowns and every recorded transaction in the selected period.
 */
public final class ExcelReportWriter {
    private static final String BLUE = "122D56";
    private static final String[] CHART_COLORS = {
            "2563EB","35A184","E06B7B","F59E0B","8B5CF6","06A6A6",
            "DB6B24","4776C8","A85572","669933","C18A20","64748B",
            "0E7490","9333EA","B45309","15803D","BE123C","4F46E5"
    };

    private ExcelReportWriter() { }

    public static void write(OutputStream output, String periodLabel, String start, String end,
                             long incomeForecast, long expenseForecast,
                             long actualIncome, long actualExpense,
                             List<BudgetDb.CategoryTotal> expenseCategories,
                             List<BudgetDb.CategoryTotal> incomeCategories,
                             List<BudgetDb.TransactionRecord> transactions) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(output, StandardCharsets.UTF_8);
        int chartCount = expenseCategories == null ? 0 : expenseCategories.size();
        add(zip, "[Content_Types].xml", contentTypes(chartCount > 0));
        add(zip, "_rels/.rels", rootRelationships());
        add(zip, "xl/workbook.xml", workbook());
        add(zip, "xl/_rels/workbook.xml.rels", workbookRelationships());
        add(zip, "xl/styles.xml", styles());
        add(zip, "xl/worksheets/sheet1.xml",
                summarySheet(periodLabel, start, end, incomeForecast, expenseForecast,
                        actualIncome, actualExpense, expenseCategories, incomeCategories, chartCount > 0));
        add(zip, "xl/worksheets/sheet2.xml",
                transactionsSheet(periodLabel, start, end, transactions,
                        actualIncome, actualExpense));
        if (chartCount > 0) {
            add(zip, "xl/worksheets/_rels/sheet1.xml.rels", sheetRelationships());
            add(zip, "xl/drawings/drawing1.xml", drawing());
            add(zip, "xl/drawings/_rels/drawing1.xml.rels", drawingRelationships());
            add(zip, "xl/charts/chart1.xml", pieChart(expenseCategories));
        }
        zip.finish();
        zip.flush();
    }

    private static void add(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String contentTypes(boolean withChart) {
        StringBuilder s = new StringBuilder();
        s.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
         .append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
         .append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
         .append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
         .append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
         .append("<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>")
         .append("<Override PartName=\"/xl/worksheets/sheet2.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>")
         .append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
        if (withChart) {
            s.append("<Override PartName=\"/xl/drawings/drawing1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.drawing+xml\"/>")
             .append("<Override PartName=\"/xl/charts/chart1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.drawingml.chart+xml\"/>");
        }
        return s.append("</Types>").toString();
    }

    private static String rootRelationships() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
                "</Relationships>";
    }

    private static String workbook() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
                "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
                "<bookViews><workbookView activeTab=\"0\"/></bookViews><sheets>" +
                "<sheet name=\"סיכום\" sheetId=\"1\" r:id=\"rId1\"/>" +
                "<sheet name=\"תנועות\" sheetId=\"2\" r:id=\"rId2\"/>" +
                "</sheets><calcPr calcId=\"191029\"/></workbook>";
    }

    private static String workbookRelationships() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
                "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet2.xml\"/>" +
                "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
                "</Relationships>";
    }

    private static String sheetRelationships() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing\" Target=\"../drawings/drawing1.xml\"/>" +
                "</Relationships>";
    }

    private static String drawingRelationships() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/chart\" Target=\"../charts/chart1.xml\"/>" +
                "</Relationships>";
    }

    private static String styles() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
                "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"#,##0.00 &quot;₪&quot;\"/></numFmts>" +
                "<fonts count=\"5\">" +
                "<font><sz val=\"10\"/><name val=\"Arial\"/><family val=\"2\"/></font>" +
                "<font><b/><sz val=\"16\"/><color rgb=\"FFFFFFFF\"/><name val=\"Arial\"/></font>" +
                "<font><b/><sz val=\"11\"/><color rgb=\"FF122D56\"/><name val=\"Arial\"/></font>" +
                "<font><b/><sz val=\"11\"/><color rgb=\"FF238F70\"/><name val=\"Arial\"/></font>" +
                "<font><b/><sz val=\"11\"/><color rgb=\"FFBE4A5B\"/><name val=\"Arial\"/></font>" +
                "</fonts>" +
                "<fills count=\"7\">" +
                "<fill><patternFill patternType=\"none\"/></fill>" +
                "<fill><patternFill patternType=\"gray125\"/></fill>" +
                "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF122D56\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
                "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF2563EB\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
                "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFEAF2FF\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
                "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFEAF7F1\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
                "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFFBEDEF\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
                "</fills>" +
                "<borders count=\"2\">" +
                "<border><left/><right/><top/><bottom/><diagonal/></border>" +
                "<border><left style=\"thin\"><color rgb=\"FFD7E4F5\"/></left><right style=\"thin\"><color rgb=\"FFD7E4F5\"/></right><top style=\"thin\"><color rgb=\"FFD7E4F5\"/></top><bottom style=\"thin\"><color rgb=\"FFD7E4F5\"/></bottom><diagonal/></border>" +
                "</borders>" +
                "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
                "<cellXfs count=\"15\">" +
                "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
                "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\"/></xf>" +
                "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"4\" borderId=\"0\" xfId=\"0\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf>" +
                "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf>" +
                "<xf numFmtId=\"164\" fontId=\"3\" fillId=\"5\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\"/></xf>" +
                "<xf numFmtId=\"164\" fontId=\"4\" fillId=\"6\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\"/></xf>" +
                "<xf numFmtId=\"164\" fontId=\"2\" fillId=\"4\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\"/></xf>" +
                "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyAlignment=\"1\"><alignment horizontal=\"right\" vertical=\"center\"/></xf>" +
                "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf>" +
                "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyAlignment=\"1\"><alignment vertical=\"center\" wrapText=\"1\"/></xf>" +
                "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"4\" borderId=\"1\" xfId=\"0\" applyAlignment=\"1\"><alignment vertical=\"center\" wrapText=\"1\"/></xf>" +
                "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\"/></xf>" +
                "<xf numFmtId=\"10\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\"/></xf>" +
                "<xf numFmtId=\"164\" fontId=\"3\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\"/></xf>" +
                "<xf numFmtId=\"164\" fontId=\"4\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyNumberFormat=\"1\" applyAlignment=\"1\"><alignment horizontal=\"center\" vertical=\"center\"/></xf>" +
                "</cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
                "</styleSheet>";
    }

    private static String summarySheet(String periodLabel, String start, String end,
                                       long income, long expense, long actualIncome, long actualExpense,
                                       List<BudgetDb.CategoryTotal> expenseCategories,
                                       List<BudgetDb.CategoryTotal> incomeCategories,
                                       boolean withChart) {
        int expenses = expenseCategories == null ? 0 : expenseCategories.size();
        int incomes = incomeCategories == null ? 0 : incomeCategories.size();
        int last = Math.max(10, 9 + Math.max(expenses, incomes));
        StringBuilder s = new StringBuilder();
        s.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
         .append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">")
         .append("<sheetPr><pageSetUpPr fitToPage=\"1\"/></sheetPr>")
         .append("<dimension ref=\"A1:U").append(last).append("\"/>")
         .append("<sheetViews><sheetView workbookViewId=\"0\" rightToLeft=\"1\" showGridLines=\"0\"><pane ySplit=\"7\" topLeftCell=\"A8\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>")
         .append("<sheetFormatPr defaultRowHeight=\"22\"/>")
         .append("<cols>")
         .append("<col min=\"1\" max=\"1\" width=\"28\" customWidth=\"1\"/>")
         .append("<col min=\"2\" max=\"2\" width=\"17\" customWidth=\"1\"/>")
         .append("<col min=\"3\" max=\"3\" width=\"13\" customWidth=\"1\"/>")
         .append("<col min=\"4\" max=\"4\" width=\"3\" customWidth=\"1\"/>")
         .append("<col min=\"5\" max=\"5\" width=\"28\" customWidth=\"1\"/>")
         .append("<col min=\"6\" max=\"6\" width=\"17\" customWidth=\"1\"/>")
         .append("<col min=\"7\" max=\"7\" width=\"13\" customWidth=\"1\"/>")
         .append("<col min=\"8\" max=\"8\" width=\"3\" customWidth=\"1\"/>")
         .append("<col min=\"9\" max=\"21\" width=\"12\" customWidth=\"1\"/>")
         .append("</cols><sheetData>");

        s.append("<row r=\"1\" ht=\"36\" customHeight=\"1\">")
         .append(inline("A1","דוח ניהול תקציב",1)).append("</row>")
         .append("<row r=\"2\" ht=\"28\" customHeight=\"1\">")
         .append(inline("A2",periodLabel+" · "+displayDate(start)+" – "+displayDate(end),2)).append("</row>");

        s.append("<row r=\"4\" ht=\"26\" customHeight=\"1\">")
         .append(inline("A4","הכנסות כולל הוראות",3)).append(number("B4",income,4))
         .append(inline("C4","הוצאות כולל הוראות",3)).append(number("D4",expense,5))
         .append(inline("E4","מאזן התקופה",3)).append(number("F4",income-expense,6))
         .append(inline("G4","הכנסות בפועל",3)).append(number("H4",actualIncome,4))
         .append(inline("I4","הוצאות בפועל",3)).append(number("J4",actualExpense,5))
         .append("</row>");

        s.append("<row r=\"5\" ht=\"25\" customHeight=\"1\">")
         .append(inline("A5","כולל תנועות והוראות צפויות",2))
         .append(inline("C5","הוצאה צפויה: "+money(expense-actualExpense),2))
         .append(inline("E5","הכנסה צפויה: "+money(income-actualIncome),2))
         .append(inline("G5","התנועות המפורטות בגיליון השני הן תנועות שנרשמו בפועל.",2))
         .append("</row>");

        s.append("<row r=\"7\" ht=\"27\" customHeight=\"1\">")
         .append(inline("A7","חלוקת הוצאות לפי קטגוריה",7))
         .append(inline("E7","חלוקת הכנסות לפי קטגוריה",7))
         .append("</row>");
        s.append("<row r=\"8\" ht=\"25\" customHeight=\"1\">")
         .append(inline("A8","קטגוריה",8)).append(inline("B8","סכום",8)).append(inline("C8","חלק יחסי",8))
         .append(inline("E8","קטגוריה",8)).append(inline("F8","סכום",8)).append(inline("G8","חלק יחסי",8))
         .append("</row>");

        for (int i=0;i<Math.max(expenses,incomes);i++) {
            int row=9+i;
            int style=(i%2==0)?9:10;
            s.append("<row r=\"").append(row).append("\">");
            if(i<expenses) {
                BudgetDb.CategoryTotal item=expenseCategories.get(i);
                s.append(inline("A"+row,categoryLabel(item),style))
                 .append(number("B"+row,item.total,11))
                 .append(decimal("C"+row,expense<=0?0:item.total/(double)expense,12));
            }
            if(i<incomes) {
                BudgetDb.CategoryTotal item=incomeCategories.get(i);
                s.append(inline("E"+row,categoryLabel(item),style))
                 .append(number("F"+row,item.total,11))
                 .append(decimal("G"+row,income<=0?0:item.total/(double)income,12));
            }
            s.append("</row>");
        }
        s.append("</sheetData>")
         .append("<mergeCells count=\"2\"><mergeCell ref=\"A1:U1\"/><mergeCell ref=\"A2:U2\"/></mergeCells>");
        if (withChart) s.append("<drawing r:id=\"rId1\"/>");
        s.append("</worksheet>");
        return s.toString();
    }

    private static String transactionsSheet(String periodLabel, String start, String end,
                                            List<BudgetDb.TransactionRecord> transactions,
                                            long actualIncome, long actualExpense) {
        int count=transactions==null?0:transactions.size();
        int finalRow=5+count+4;
        StringBuilder s=new StringBuilder();
        s.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
         .append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
         .append("<dimension ref=\"A1:H").append(finalRow).append("\"/>")
         .append("<sheetViews><sheetView workbookViewId=\"0\" rightToLeft=\"1\" showGridLines=\"0\"><pane ySplit=\"4\" topLeftCell=\"A5\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>")
         .append("<sheetFormatPr defaultRowHeight=\"22\"/>")
         .append("<cols>")
         .append("<col min=\"1\" max=\"1\" width=\"15\" customWidth=\"1\"/>")
         .append("<col min=\"2\" max=\"2\" width=\"14\" customWidth=\"1\"/>")
         .append("<col min=\"3\" max=\"3\" width=\"24\" customWidth=\"1\"/>")
         .append("<col min=\"4\" max=\"4\" width=\"34\" customWidth=\"1\"/>")
         .append("<col min=\"5\" max=\"5\" width=\"20\" customWidth=\"1\"/>")
         .append("<col min=\"6\" max=\"6\" width=\"17\" customWidth=\"1\"/>")
         .append("<col min=\"7\" max=\"7\" width=\"14\" customWidth=\"1\"/>")
         .append("<col min=\"8\" max=\"8\" width=\"20\" customWidth=\"1\"/>")
         .append("</cols><sheetData>")
         .append("<row r=\"1\" ht=\"36\" customHeight=\"1\">").append(inline("A1","פירוט התנועות",1)).append("</row>")
         .append("<row r=\"2\" ht=\"27\" customHeight=\"1\">").append(inline("A2",periodLabel+" · "+displayDate(start)+" – "+displayDate(end),2)).append("</row>")
         .append("<row r=\"4\" ht=\"26\" customHeight=\"1\">")
         .append(inline("A4","תאריך",8)).append(inline("B4","סוג",8)).append(inline("C4","קטגוריה",8))
         .append(inline("D4","תיאור",8)).append(inline("E4","אמצעי תשלום",8)).append(inline("F4","סכום",8))
         .append(inline("G4","מספר תנועה",8)).append(inline("H4","מקור",8)).append("</row>");
        if(transactions!=null) {
            for(int i=0;i<transactions.size();i++) {
                BudgetDb.TransactionRecord t=transactions.get(i);
                int row=5+i, base=(i%2==0)?9:10;
                boolean income="INCOME".equals(t.type);
                s.append("<row r=\"").append(row).append("\">")
                 .append(inline("A"+row,displayDate(t.date),base))
                 .append(inline("B"+row,income?"הכנסה":"הוצאה",base))
                 .append(inline("C"+row,categoryLabel(t.categoryName,t.categoryIcon),base))
                 .append(inline("D"+row,t.note==null?"":t.note,base))
                 .append(inline("E"+row,t.payment==null?"לא צוין":t.payment,base))
                 .append(number("F"+row,t.amount,income?13:14))
                 .append(integer("G"+row,t.id,base))
                 .append(inline("H"+row,t.recurringId>0?"תנועה מחזורית":"תנועה רגילה",base))
                 .append("</row>");
            }
        }
        int totalRow=5+count+1;
        s.append("<row r=\"").append(totalRow).append("\" ht=\"26\" customHeight=\"1\">")
         .append(inline("A"+totalRow,"סיכום תנועות שנרשמו",7))
         .append(inline("C"+totalRow,"הכנסות בפועל",3)).append(number("D"+totalRow,actualIncome,4))
         .append(inline("E"+totalRow,"הוצאות בפועל",3)).append(number("F"+totalRow,actualExpense,5))
         .append("</row>");
        int netRow=totalRow+1;
        s.append("<row r=\"").append(netRow).append("\">")
         .append(inline("A"+netRow,"מאזן בפועל",7))
         .append(number("B"+netRow,actualIncome-actualExpense,6)).append("</row>")
         .append("</sheetData>");
        if(count>0)s.append("<autoFilter ref=\"A4:H").append(4+count).append("\"/>");
        s.append("</worksheet>");
        return s.toString();
    }

    private static String pieChart(List<BudgetDb.CategoryTotal> categories) {
        int count=categories==null?0:categories.size();
        int last=8+count;
        StringBuilder s=new StringBuilder();
        s.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
         .append("<c:chartSpace xmlns:c=\"http://schemas.openxmlformats.org/drawingml/2006/chart\" xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">")
         .append("<c:lang val=\"he-IL\"/><c:chart><c:autoTitleDeleted val=\"1\"/>")
         .append("<c:plotArea><c:layout/><c:pieChart><c:varyColors val=\"1\"/>")
         .append("<c:ser><c:idx val=\"0\"/><c:order val=\"0\"/>");
        for(int i=0;i<count;i++) {
            String color=chartColor(i);
            s.append("<c:dPt><c:idx val=\"").append(i).append("\"/><c:spPr><a:solidFill><a:srgbClr val=\"")
             .append(color).append("\"/></a:solidFill><a:ln><a:solidFill><a:srgbClr val=\"FFFFFFFF\"/></a:solidFill></a:ln></c:spPr></c:dPt>");
        }
        s.append("<c:cat><c:strRef><c:f>'סיכום'!$A$9:$A$").append(last)
         .append("</c:f><c:strCache><c:ptCount val=\"").append(count).append("\"/>");
        for(int i=0;i<count;i++)
            s.append("<c:pt idx=\"").append(i).append("\"><c:v>")
             .append(xml(categoryLabel(categories.get(i)))).append("</c:v></c:pt>");
        s.append("</c:strCache></c:strRef></c:cat>")
         .append("<c:val><c:numRef><c:f>'סיכום'!$B$9:$B$").append(last)
         .append("</c:f><c:numCache><c:formatCode>#,##0.00</c:formatCode><c:ptCount val=\"")
         .append(count).append("\"/>");
        for(int i=0;i<count;i++)
            s.append("<c:pt idx=\"").append(i).append("\"><c:v>")
             .append(String.format(Locale.US,"%.2f",categories.get(i).total/100.0))
             .append("</c:v></c:pt>");
        s.append("</c:numCache></c:numRef></c:val></c:ser>")
         .append("<c:dLbls><c:showLegendKey val=\"0\"/><c:showVal val=\"0\"/><c:showCatName val=\"1\"/><c:showPercent val=\"1\"/><c:showLeaderLines val=\"1\"/></c:dLbls>")
         .append("<c:firstSliceAng val=\"270\"/></c:pieChart>")
         .append("</c:plotArea><c:legend><c:legendPos val=\"r\"/><c:layout/><c:overlay val=\"0\"/></c:legend>")
         .append("<c:plotVisOnly val=\"1\"/><c:dispBlanksAs val=\"gap\"/>")
         .append("</c:chart></c:chartSpace>");
        return s.toString();
    }

    private static String drawing() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<xdr:wsDr xmlns:xdr=\"http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing\" xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:c=\"http://schemas.openxmlformats.org/drawingml/2006/chart\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
                "<xdr:twoCellAnchor><xdr:from><xdr:col>10</xdr:col><xdr:colOff>0</xdr:colOff><xdr:row>6</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:from>" +
                "<xdr:to><xdr:col>20</xdr:col><xdr:colOff>0</xdr:colOff><xdr:row>24</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:to>" +
                "<xdr:graphicFrame macro=\"\"><xdr:nvGraphicFramePr><xdr:cNvPr id=\"2\" name=\"תרשים עוגה - חלוקת הוצאות\"/><xdr:cNvGraphicFramePr/></xdr:nvGraphicFramePr>" +
                "<xdr:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/></xdr:xfrm>" +
                "<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/chart\"><c:chart r:id=\"rId1\"/></a:graphicData></a:graphic>" +
                "</xdr:graphicFrame><xdr:clientData/></xdr:twoCellAnchor></xdr:wsDr>";
    }

    private static String inline(String ref, String value, int style) {
        return "<c r=\"" + ref + "\" s=\"" + style + "\" t=\"inlineStr\"><is><t xml:space=\"preserve\">" +
                xml(value) + "</t></is></c>";
    }

    private static String number(String ref, long cents, int style) {
        return "<c r=\"" + ref + "\" s=\"" + style + "\"><v>" +
                String.format(Locale.US,"%.2f",cents/100.0) + "</v></c>";
    }

    private static String decimal(String ref, double value, int style) {
        return "<c r=\"" + ref + "\" s=\"" + style + "\"><v>" +
                String.format(Locale.US,"%.4f",value) + "</v></c>";
    }

    private static String integer(String ref, long value, int style) {
        return "<c r=\"" + ref + "\" s=\"" + style + "\"><v>" + value + "</v></c>";
    }

    private static String chartColor(int index) {
        double hue=(Math.max(0,index)*137.50776405003785d)%360.0d;
        double saturation=0.72d+(Math.max(0,index)%3)*0.08d;
        double value=0.86d+(Math.max(0,index)%2)*0.10d;
        double chroma=value*saturation,sector=hue/60.0d;
        double x=chroma*(1.0d-Math.abs((sector%2.0d)-1.0d));
        double red=0,green=0,blue=0;
        if(sector<1){red=chroma;green=x;}
        else if(sector<2){red=x;green=chroma;}
        else if(sector<3){green=chroma;blue=x;}
        else if(sector<4){green=x;blue=chroma;}
        else if(sector<5){red=x;blue=chroma;}
        else {red=chroma;blue=x;}
        double match=value-chroma;
        int r=(int)Math.round((red+match)*255.0d);
        int g=(int)Math.round((green+match)*255.0d);
        int b=(int)Math.round((blue+match)*255.0d);
        return String.format(Locale.US,"%02X%02X%02X",r,g,b);
    }


    private static String money(long cents) {
        return String.format(Locale.US,"%,.2f ₪",cents/100.0);
    }

    private static String displayDate(String iso) {
        try { return DateFormats.display(iso); }
        catch (Exception ignored) { return iso==null?"":iso; }
    }

    private static String categoryLabel(BudgetDb.CategoryTotal item) {
        return categoryLabel(item.name,item.icon);
    }

    private static String categoryLabel(String name,String icon) {
        if(name==null)name="";
        if(icon==null||icon.isEmpty()||icon.startsWith("IMG:"))return name;
        return icon+" "+name;
    }

    private static String xml(String value) {
        if(value==null)return "";
        StringBuilder b=new StringBuilder();
        for(int i=0;i<value.length();i++) {
            char ch=value.charAt(i);
            if(ch=='&')b.append("&amp;");
            else if(ch=='<')b.append("&lt;");
            else if(ch=='>')b.append("&gt;");
            else if(ch=='\"')b.append("&quot;");
            else if(ch=='\'')b.append("&apos;");
            else if(ch=='\t'||ch=='\n'||ch=='\r'||ch>=0x20)b.append(ch);
        }
        return b.toString();
    }
}