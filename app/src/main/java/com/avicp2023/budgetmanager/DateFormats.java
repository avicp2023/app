package com.avicp2023.budgetmanager;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Converts the short DD/MM/YY UI format to the ISO format stored in SQLite. */
public final class DateFormats {
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd/MM/yy");

    private DateFormats() { }

    public static String toIso(String input) {
        return toIso(input,LocalDate.now().getYear());
    }

    /** Parses DD/MM, DD/MM/YY, DD/MM/YYYY and ISO dates. */
    public static String toIso(String input,int defaultYear) {
        if(input==null) return null;
        String value=input.trim();
        if(value.isEmpty()) return null;
        try {
            return LocalDate.parse(value).toString();
        } catch(Exception ignored) { }
        String[] parts=value.split("[/.-]",-1);
        if(parts.length!=2&&parts.length!=3) return null;
        try {
            int day=Integer.parseInt(parts[0]);
            int month=Integer.parseInt(parts[1]);
            int year=defaultYear;
            if(parts.length==3){
                if(parts[2].length()!=2&&parts[2].length()!=4)return null;
                year=Integer.parseInt(parts[2]);
                if(parts[2].length()==2)year+=2000;
            }
            return LocalDate.of(year,month,day).toString();
        } catch(Exception ignored) {
            return null;
        }
    }

    public static String display(String isoOrDisplay) {
        String iso=toIso(isoOrDisplay);
        if(iso==null) return isoOrDisplay==null?"":isoOrDisplay;
        return LocalDate.parse(iso).format(DISPLAY);
    }
}
