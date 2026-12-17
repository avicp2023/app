package com.avicp2023.budgetmanager;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BudgetDb extends SQLiteOpenHelper {
    private static final String DB_NAME = "budget_manager.db";
    private static final int DB_VERSION = 2;

    public BudgetDb(Context context) { super(context, DB_NAME, null, DB_VERSION); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE categories (_id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, icon TEXT NOT NULL, type TEXT NOT NULL, monthly_budget INTEGER NOT NULL DEFAULT 0, yearly_budget INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE transactions (_id INTEGER PRIMARY KEY AUTOINCREMENT, type TEXT NOT NULL, amount INTEGER NOT NULL, category_id INTEGER, category_name TEXT NOT NULL, category_icon TEXT NOT NULL, note TEXT, date TEXT NOT NULL, payment TEXT, recurring_id INTEGER NOT NULL DEFAULT 0, recurring_due TEXT)");
        db.execSQL("CREATE UNIQUE INDEX idx_recurring_once ON transactions(recurring_id, recurring_due)");
        db.execSQL("CREATE TABLE recurring (_id INTEGER PRIMARY KEY AUTOINCREMENT, type TEXT NOT NULL, amount INTEGER NOT NULL, category_id INTEGER, category_name TEXT NOT NULL, category_icon TEXT NOT NULL, note TEXT, frequency TEXT NOT NULL, next_due TEXT NOT NULL, end_date TEXT, active INTEGER NOT NULL DEFAULT 1)");
        db.execSQL("CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
        seed(db);
        putSetting(db, "opening_balance", "0");
        putSetting(db, "monthly_budget", "0");
        putSetting(db, "yearly_budget", "0");
    }

    private void seed(SQLiteDatabase db) {
        addSeed(db, "משכורת", "💼", "INCOME");
        addSeed(db, "הכנסה נוספת", "💰", "INCOME");
        addSeed(db, "מתנות", "🎁", "INCOME");
        addSeed(db, "רווחי השקעות", "💹", "INCOME");
        addSeed(db, "מזון וקניות", "🛒", "EXPENSE");
        addSeed(db, "דיור", "🏠", "EXPENSE");
        addSeed(db, "חשבונות", "💡", "EXPENSE");
        addSeed(db, "תחבורה", "🚗", "EXPENSE");
        addSeed(db, "בריאות", "🩺", "EXPENSE");
        addSeed(db, "ביגוד", "👕", "EXPENSE");
        addSeed(db, "בילויים", "🎬", "EXPENSE");
        addSeed(db, "חינוך", "📚", "EXPENSE");
        addSeed(db, "השקעות", "📈", "EXPENSE");
        addSeed(db, "אחר", "📦", "EXPENSE");
    }

    private void addSeed(SQLiteDatabase db, String name, String icon, String type) {
        ContentValues v = new ContentValues();
        v.put("name", name); v.put("icon", icon); v.put("type", type);
        db.insert("categories", null, v);
    }

    private void putSetting(SQLiteDatabase db, String key, String value) {
        ContentValues v = new ContentValues(); v.put("key", key); v.put("value", value);
        db.insertWithOnConflict("settings", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            ensureSeed(db, "השקעות", "📈", "EXPENSE");
            ensureSeed(db, "רווחי השקעות", "💹", "INCOME");
        }
    }

    private void ensureSeed(SQLiteDatabase db, String name, String icon, String type) {
        try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM categories WHERE name=? AND type=?", new String[]{name, type})) {
            if (c.moveToFirst() && c.getInt(0) == 0) addSeed(db, name, icon, type);
        }
    }

    public String getSetting(String key, String fallback) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT value FROM settings WHERE key=?", new String[]{key})) {
            return c.moveToFirst() ? c.getString(0) : fallback;
        }
    }

    public void setSetting(String key, String value) { putSetting(getWritableDatabase(), key, value); }

    /**
     * The first transaction ever entered defines the beginning of this user's data.
     * Persist it so edits/deletions and future recurring processing cannot move the baseline.
     */
    public String dataStartDate() {
        String saved = getSetting("data_start_date", "");
        if (saved != null && !saved.trim().isEmpty()) {
            try { LocalDate.parse(saved); return saved; } catch (Exception ignored) { }
        }
        String first = null;
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT date FROM transactions ORDER BY _id ASC LIMIT 1", null)) {
            if (c.moveToFirst()) first = c.getString(0);
        }
        if (first != null && !first.trim().isEmpty()) {
            try {
                LocalDate.parse(first);
                setSetting("data_start_date", first);
                return first;
            } catch (Exception ignored) { }
        }
        return LocalDate.now().toString();
    }

    private String clampToDataStart(String start) {
        String first=dataStartDate();
        return start==null || start.compareTo(first)<0 ? first : start;
    }

    public List<Category> categories(String type) {
        List<Category> out = new ArrayList<>();
        String sql = "ALL".equals(type) ? "SELECT * FROM categories ORDER BY type, name" : "SELECT * FROM categories WHERE type=? ORDER BY name";
        try (Cursor c = "ALL".equals(type) ? getReadableDatabase().rawQuery(sql, null) : getReadableDatabase().rawQuery(sql, new String[]{type})) {
            while (c.moveToNext()) out.add(new Category(c.getLong(c.getColumnIndexOrThrow("_id")), c.getString(c.getColumnIndexOrThrow("name")), c.getString(c.getColumnIndexOrThrow("icon")), c.getString(c.getColumnIndexOrThrow("type")), c.getLong(c.getColumnIndexOrThrow("monthly_budget")), c.getLong(c.getColumnIndexOrThrow("yearly_budget"))));
        }
        return out;
    }

    public long addCategory(String name, String icon, String type, long monthly, long yearly) {
        ContentValues v = new ContentValues(); v.put("name", name); v.put("icon", icon); v.put("type", type); v.put("monthly_budget", monthly); v.put("yearly_budget", yearly);
        return getWritableDatabase().insert("categories", null, v);
    }

    public void updateCategory(long id, String name, String icon, String type, long monthly, long yearly) {
        ContentValues v = new ContentValues(); v.put("name", name); v.put("icon", icon); v.put("type", type); v.put("monthly_budget", monthly); v.put("yearly_budget", yearly);
        getWritableDatabase().update("categories", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void deleteCategory(long id) { getWritableDatabase().delete("categories", "_id=?", new String[]{String.valueOf(id)}); }

    public long addTransaction(String type, long amount, Category category, String note, String date, String payment) {
        return addTransaction(type, amount, category.id, category.name, category.icon, note, date, payment, 0, null);
    }

    public long addTransactionWithRecurring(String type, long amount, Category category, String note,
                                            String date, String payment, String frequency, String endDate) {
        SQLiteDatabase database = getWritableDatabase();
        database.beginTransaction();
        try {
            LocalDate firstDate = LocalDate.parse(date);
            LocalDate nextDue = nextDate(firstDate, frequency);
            ContentValues rule = new ContentValues();
            rule.put("type", type);
            rule.put("amount", amount);
            rule.put("category_id", category.id);
            rule.put("category_name", category.name);
            rule.put("category_icon", category.icon);
            rule.put("note", note);
            rule.put("frequency", frequency);
            rule.put("next_due", nextDue.toString());
            rule.put("end_date", endDate);
            rule.put("active", 1);
            long ruleId = database.insertOrThrow("recurring", null, rule);
            long transactionId = addTransaction(type, amount, category.id, category.name, category.icon,
                    note, date, payment, ruleId, date);
            if (transactionId <= 0) throw new IllegalStateException("לא ניתן לשמור את התנועה");
            database.setTransactionSuccessful();
            return transactionId;
        } finally {
            database.endTransaction();
        }
    }

    public long updateTransactionWithRecurring(long id, String type, long amount, Category category,
                                               String note, String date, String payment,
                                               String frequency, String endDate) {
        SQLiteDatabase database = getWritableDatabase();
        database.beginTransaction();
        try {
            LocalDate nextDue = nextDate(LocalDate.parse(date), frequency);
            ContentValues rule = new ContentValues();
            rule.put("type", type);
            rule.put("amount", amount);
            rule.put("category_id", category.id);
            rule.put("category_name", category.name);
            rule.put("category_icon", category.icon);
            rule.put("note", note);
            rule.put("frequency", frequency);
            rule.put("next_due", nextDue.toString());
            rule.put("end_date", endDate);
            rule.put("active", 1);
            long ruleId = database.insertOrThrow("recurring", null, rule);
            ContentValues transaction = new ContentValues();
            transaction.put("type", type);
            transaction.put("amount", amount);
            transaction.put("category_id", category.id);
            transaction.put("category_name", category.name);
            transaction.put("category_icon", category.icon);
            transaction.put("note", note);
            transaction.put("date", date);
            transaction.put("payment", payment);
            transaction.put("recurring_id", ruleId);
            transaction.put("recurring_due", date);
            database.update("transactions", transaction, "_id=?", new String[]{String.valueOf(id)});
            database.setTransactionSuccessful();
            return ruleId;
        } finally {
            database.endTransaction();
        }
    }

    private long addTransaction(String type, long amount, long categoryId, String categoryName, String categoryIcon, String note, String date, String payment, long recurringId, String recurringDue) {
        ContentValues v = new ContentValues();
        v.put("type", type); v.put("amount", amount); v.put("category_id", categoryId);
        v.put("category_name", categoryName); v.put("category_icon", categoryIcon);
        v.put("note", note); v.put("date", date); v.put("payment", payment);
        v.put("recurring_id", recurringId); v.put("recurring_due", recurringDue);
        long inserted = getWritableDatabase().insertWithOnConflict("transactions", null, v, SQLiteDatabase.CONFLICT_IGNORE);
        if (inserted > 0 && getSetting("data_start_date", "").trim().isEmpty()) {
            setSetting("data_start_date", date);
        }
        return inserted;
    }

    public void updateTransaction(long id, String type, long amount, Category category, String note, String date, String payment) {
        ContentValues v = new ContentValues(); v.put("type", type); v.put("amount", amount); v.put("category_id", category.id);
        v.put("category_name", category.name); v.put("category_icon", category.icon); v.put("note", note); v.put("date", date); v.put("payment", payment);
        getWritableDatabase().update("transactions", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void deleteTransaction(long id) {
        getWritableDatabase().delete("transactions", "_id=?", new String[]{String.valueOf(id)});
    }

    /** Remove a recurring rule and every transaction occurrence it generated, atomically. */
    public void deleteRecurringAndTransactions(long recurringId) {
        SQLiteDatabase database=getWritableDatabase();
        database.beginTransaction();
        try {
            database.delete("transactions","recurring_id=?",new String[]{String.valueOf(recurringId)});
            database.delete("recurring","_id=?",new String[]{String.valueOf(recurringId)});
            database.setTransactionSuccessful();
        } finally {
            database.endTransaction();
        }
    }

    public List<TransactionRecord> transactions(String query,String filter) {
        return transactions(query,filter,null,null);
    }

    public List<TransactionRecord> transactions(String query,String filter,String start,String end) {
        if(start!=null)start=clampToDataStart(start);
        List<TransactionRecord> out = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM transactions WHERE 1=1");
        List<String> args = new ArrayList<>();
        if (!"ALL".equals(filter)) { sql.append(" AND type=?"); args.add(filter); }
        if (query != null && !query.trim().isEmpty()) {
            String value=query.trim();
            String q="%"+value+"%";
            String exactDate=DateFormats.toIso(value);
            Long cents=parseAmountSearch(value);
            if(exactDate!=null){
                // Date parsing comes first: dotted dates such as DD.MM must not be read as amounts.
                // DateFormats accepts slash, dot, hyphen, mixed separators and an omitted year.
                sql.append(" AND (date=? OR note LIKE ? OR category_name LIKE ?)");
                args.add(exactDate);args.add(q);args.add(q);
            }else if(cents!=null){
                sql.append(" AND (note LIKE ? OR category_name LIKE ? OR date LIKE ? OR amount=?)");
                args.add(q);args.add(q);args.add(q);args.add(String.valueOf(cents));
            }else{
                sql.append(" AND (note LIKE ? OR category_name LIKE ? OR date LIKE ?)");
                args.add(q);args.add(q);args.add(q);
            }
        }
        if(start!=null&&!start.trim().isEmpty()){
            sql.append(" AND date>=?");
            args.add(start);
        }
        if(end!=null&&!end.trim().isEmpty()){
            sql.append(" AND date<=?");
            args.add(end);
        }
        sql.append(" ORDER BY date DESC, _id DESC");
        try (Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]))) {
            while (c.moveToNext()) out.add(readTransaction(c));
        }
        return out;
    }

    public List<TransactionRecord> paymentTransactions(String payment,String type,String start,String end) {
        start=clampToDataStart(start);
        List<TransactionRecord> out=new ArrayList<>();
        String sql="SELECT * FROM transactions WHERE type=? AND " +
                "COALESCE(NULLIF(TRIM(payment),''),'לא צוין')=? AND date>=? AND date<=? " +
                "ORDER BY date DESC,_id DESC";
        try(Cursor c=getReadableDatabase().rawQuery(sql,new String[]{type,payment,start,end})){
            while(c.moveToNext())out.add(readTransaction(c));
        }
        return out;
    }

    private Long parseAmountSearch(String input) {
        String value=input.replace("₪","").replace(",","").replace(" ","");
        if(!value.matches("[0-9]+(\\.[0-9]{1,2})?")) return null;
        try{
            return new java.math.BigDecimal(value).setScale(2,java.math.RoundingMode.HALF_UP)
                    .movePointRight(2).longValueExact();
        }catch(Exception ignored){return null;}
    }

    public List<TransactionRecord> potentialDuplicateExpenses(String since,int limit) {
        List<TransactionRecord> out=new ArrayList<>();
        String sql="SELECT t.* FROM transactions t WHERE t.type='EXPENSE' AND t.recurring_id=0 AND t.date>=? " +
                "AND EXISTS (SELECT 1 FROM transactions x WHERE x._id<t._id AND x.type=t.type " +
                "AND x.recurring_id=0 AND x.category_id=t.category_id AND x.amount=t.amount " +
                "AND x.date=t.date AND COALESCE(x.payment,'')=COALESCE(t.payment,'')) " +
                "ORDER BY t.date DESC,t._id DESC LIMIT ?";
        try(Cursor c=getReadableDatabase().rawQuery(sql,new String[]{since,String.valueOf(limit)})){
            while(c.moveToNext())out.add(readTransaction(c));
        }
        return out;
    }

    public List<TransactionRecord> unusualExpenses(String lookbackStart,int limit) {
        List<TransactionRecord> out=new ArrayList<>();
        String sql="SELECT * FROM transactions WHERE type='EXPENSE' AND recurring_id=0 AND date>=? " +
                "ORDER BY date DESC,_id DESC LIMIT 60";
        try(Cursor c=getReadableDatabase().rawQuery(sql,new String[]{lookbackStart})){
            while(c.moveToNext()){
                TransactionRecord tx=readTransaction(c);
                long count=0;
                double average=0;
                String historySql="SELECT COUNT(*),COALESCE(AVG(amount),0) FROM transactions " +
                        "WHERE type='EXPENSE' AND recurring_id=0 AND category_id=? AND date>=? AND date<? AND _id<>?";
                try(Cursor history=getReadableDatabase().rawQuery(historySql,new String[]{
                        String.valueOf(tx.categoryId),lookbackStart,tx.date,String.valueOf(tx.id)})){
                    if(history.moveToFirst()){count=history.getLong(0);average=history.getDouble(1);}
                }
                long threshold=count>=2?Math.max(25000L,(long)(average*2.5)):100000L;
                if(tx.amount>=threshold){
                    out.add(tx);
                    if(out.size()>=limit)break;
                }
            }
        }
        return out;
    }

    public List<TransactionRecord> categoryTransactions(long categoryId,String type,String start,String end) {
        start=clampToDataStart(start);
        List<TransactionRecord> out=new ArrayList<>();
        String sql="SELECT * FROM transactions WHERE category_id=? AND type=? AND date>=? AND date<=? ORDER BY date DESC, _id DESC";
        try(Cursor c=getReadableDatabase().rawQuery(sql,new String[]{
                String.valueOf(categoryId),type,start,end
        })){
            while(c.moveToNext()) out.add(readTransaction(c));
        }
        return out;
    }

    public List<TransactionRecord> recentTransactions(int limit) {
        List<TransactionRecord> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM transactions ORDER BY date DESC, _id DESC LIMIT ?", new String[]{String.valueOf(limit)})) {
            while (c.moveToNext()) out.add(readTransaction(c));
        }
        return out;
    }

    private TransactionRecord readTransaction(Cursor c) {
        return new TransactionRecord(c.getLong(c.getColumnIndexOrThrow("_id")), c.getString(c.getColumnIndexOrThrow("type")), c.getLong(c.getColumnIndexOrThrow("amount")), c.getLong(c.getColumnIndexOrThrow("category_id")), c.getString(c.getColumnIndexOrThrow("category_name")), c.getString(c.getColumnIndexOrThrow("category_icon")), c.getString(c.getColumnIndexOrThrow("note")), c.getString(c.getColumnIndexOrThrow("date")), c.getString(c.getColumnIndexOrThrow("payment")), c.getLong(c.getColumnIndexOrThrow("recurring_id")));
    }

    public long sum(String type, String start, String end) {
        start=clampToDataStart(start);
        StringBuilder sql = new StringBuilder("SELECT COALESCE(SUM(amount),0) FROM transactions WHERE type=?");
        List<String> args = new ArrayList<>(); args.add(type);
        if (start != null) { sql.append(" AND date>=?"); args.add(start); }
        if (end != null) { sql.append(" AND date<=?"); args.add(end); }
        try (Cursor c = getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]))) { return c.moveToFirst() ? c.getLong(0) : 0; }
    }

    public long sumNonRecurring(String type,String start,String end) {
        start=clampToDataStart(start);
        String sql="SELECT COALESCE(SUM(amount),0) FROM transactions WHERE type=? AND recurring_id=0 AND date>=? AND date<=?";
        try(Cursor c=getReadableDatabase().rawQuery(sql,new String[]{type,start,end})){
            return c.moveToFirst()?c.getLong(0):0;
        }
    }

    /** Posted transactions plus scheduled occurrences still due later in the selected range. */
    /** Returns only unposted future recurring occurrences of the requested type. */
    public long sumFutureRecurring(String type,String start,String end) {
        if(!"INCOME".equals(type)&&!"EXPENSE".equals(type))
            throw new IllegalArgumentException("type must be INCOME or EXPENSE");
        LocalDate from=LocalDate.parse(start);
        LocalDate until=LocalDate.parse(end);
        LocalDate dataStart=LocalDate.parse(dataStartDate());
        if(from.isBefore(dataStart))from=dataStart;
        LocalDate firstFuture=LocalDate.now().plusDays(1);
        if(from.isBefore(firstFuture))from=firstFuture;
        if(until.isBefore(from))return 0;

        long total=0;
        for(RecurringRule rule:recurringRules()) {
            if(!rule.active||!type.equals(rule.type))continue;
            LocalDate due=LocalDate.parse(rule.nextDue);
            LocalDate ruleEnd=(rule.endDate==null||rule.endDate.isEmpty())
                    ?until:LocalDate.parse(rule.endDate);
            LocalDate limit=ruleEnd.isBefore(until)?ruleEnd:until;
            while(due.isBefore(from))due=nextDate(due,rule.frequency);
            while(!due.isAfter(limit)) {
                if(!hasRecurringTransaction(rule.id,due.toString()))total+=rule.amount;
                due=nextDate(due,rule.frequency);
            }
        }
        return total;
    }

    public long sumIncludingRecurringForecast(String type,String start,String end) {
        long total=sum(type,start,end);
        LocalDate from=LocalDate.parse(start), until=LocalDate.parse(end);
        LocalDate dataStart=LocalDate.parse(dataStartDate());
        if(from.isBefore(dataStart))from=dataStart;
        for(RecurringRule rule:recurringRules()) {
            if(!rule.active || !type.equals(rule.type))continue;
            LocalDate due=LocalDate.parse(rule.nextDue);
            LocalDate ruleEnd=(rule.endDate==null||rule.endDate.isEmpty())?until:LocalDate.parse(rule.endDate);
            LocalDate limit=ruleEnd.isBefore(until)?ruleEnd:until;
            while(!due.isAfter(limit)) {
                if(!due.isBefore(from) && !hasRecurringTransaction(rule.id,due.toString())) total+=rule.amount;
                due=nextDate(due,rule.frequency);
            }
        }
        return total;
    }

    public List<CategoryTotal> categoryTotalsIncludingRecurringForecast(String start,String end,String type) {
        Map<String,CategoryTotal> totals=new LinkedHashMap<>();
        for(CategoryTotal item:categoryTotals(start,end,type))
            totals.put(CategoryIdentity.key(item.categoryId,item.name,item.icon),item);
        LocalDate from=LocalDate.parse(start), until=LocalDate.parse(end);
        LocalDate dataStart=LocalDate.parse(dataStartDate());
        if(from.isBefore(dataStart))from=dataStart;
        for(RecurringRule rule:recurringRules()) {
            if(!rule.active || !type.equals(rule.type))continue;
            LocalDate due=LocalDate.parse(rule.nextDue);
            LocalDate ruleEnd=(rule.endDate==null||rule.endDate.isEmpty())?until:LocalDate.parse(rule.endDate);
            LocalDate limit=ruleEnd.isBefore(until)?ruleEnd:until;
            while(!due.isAfter(limit)) {
                if(!due.isBefore(from) && !hasRecurringTransaction(rule.id,due.toString())) {
                    String key=CategoryIdentity.key(rule.categoryId,rule.categoryName,rule.categoryIcon);
                    CategoryTotal item=totals.get(key);
                    if(item==null){
                        item=new CategoryTotal(rule.categoryId,rule.categoryName,rule.categoryIcon,0);
                        totals.put(key,item);
                    }
                    item.total+=rule.amount;
                }
                due=nextDate(due,rule.frequency);
            }
        }
        List<CategoryTotal> result=new ArrayList<>(totals.values());
        result.sort((a,b)->Long.compare(b.total,a.total));
        return result;
    }

    private boolean hasRecurringTransaction(long recurringId,String dueDate) {
        try(Cursor c=getReadableDatabase().rawQuery(
                "SELECT 1 FROM transactions WHERE recurring_id=? AND recurring_due=? LIMIT 1",
                new String[]{String.valueOf(recurringId),dueDate})) {
            return c.moveToFirst();
        }
    }

    public long balance() {
        long opening = 0;
        try { opening = Long.parseLong(getSetting("opening_balance", "0")); } catch (Exception ignored) { }
        String start=dataStartDate();
        String throughToday=LocalDate.now().toString();
        return opening + sum("INCOME", start, throughToday) - sum("EXPENSE", start, throughToday);
    }

    public List<CategoryTotal> categoryTotals(String start, String end, String type) {
        start=clampToDataStart(start);
        List<CategoryTotal> out = new ArrayList<>();
        String sql = "SELECT category_id, category_name, category_icon, SUM(amount) AS total FROM transactions WHERE type=? AND date>=? AND date<=? GROUP BY category_id, category_name, category_icon ORDER BY total DESC";
        try (Cursor c = getReadableDatabase().rawQuery(sql, new String[]{type, start, end})) {
            while (c.moveToNext()) out.add(new CategoryTotal(c.getLong(0),c.getString(1),c.getString(2),c.getLong(3)));
        }
        return out;
    }

    public List<PaymentTotal> paymentTotals(String start,String end,String type) {
        List<PaymentTotal> out=new ArrayList<>();
        String sql="SELECT COALESCE(NULLIF(TRIM(payment),''),'לא צוין') AS payment_method, " +
                "COALESCE(SUM(amount),0) AS total FROM transactions " +
                "WHERE type=? AND date>=? AND date<=? GROUP BY payment_method ORDER BY total DESC";
        try(Cursor c=getReadableDatabase().rawQuery(sql,new String[]{type,start,end})){
            while(c.moveToNext()) out.add(new PaymentTotal(c.getString(0),c.getLong(1)));
        }
        return out;
    }

    public long addRecurring(String type, long amount, Category category, String note, String frequency, String nextDue, String endDate) {
        ContentValues v = new ContentValues(); v.put("type", type); v.put("amount", amount); v.put("category_id", category.id);
        v.put("category_name", category.name); v.put("category_icon", category.icon); v.put("note", note);
        v.put("frequency", frequency); v.put("next_due", nextDue); v.put("end_date", endDate); v.put("active", 1);
        return getWritableDatabase().insert("recurring", null, v);
    }

    public List<RecurringRule> recurringRules() {
        List<RecurringRule> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM recurring ORDER BY active DESC, next_due", null)) {
            while (c.moveToNext()) out.add(new RecurringRule(c.getLong(c.getColumnIndexOrThrow("_id")), c.getString(c.getColumnIndexOrThrow("type")), c.getLong(c.getColumnIndexOrThrow("amount")), c.getLong(c.getColumnIndexOrThrow("category_id")), c.getString(c.getColumnIndexOrThrow("category_name")), c.getString(c.getColumnIndexOrThrow("category_icon")), c.getString(c.getColumnIndexOrThrow("note")), c.getString(c.getColumnIndexOrThrow("frequency")), c.getString(c.getColumnIndexOrThrow("next_due")), c.getString(c.getColumnIndexOrThrow("end_date")), c.getInt(c.getColumnIndexOrThrow("active")) == 1));
        }
        return out;
    }

    public RecurringRule recurringRule(long id) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM recurring WHERE _id=?",
                new String[]{String.valueOf(id)})) {
            if (!c.moveToFirst()) return null;
            return new RecurringRule(
                    c.getLong(c.getColumnIndexOrThrow("_id")),
                    c.getString(c.getColumnIndexOrThrow("type")),
                    c.getLong(c.getColumnIndexOrThrow("amount")),
                    c.getLong(c.getColumnIndexOrThrow("category_id")),
                    c.getString(c.getColumnIndexOrThrow("category_name")),
                    c.getString(c.getColumnIndexOrThrow("category_icon")),
                    c.getString(c.getColumnIndexOrThrow("note")),
                    c.getString(c.getColumnIndexOrThrow("frequency")),
                    c.getString(c.getColumnIndexOrThrow("next_due")),
                    c.getString(c.getColumnIndexOrThrow("end_date")),
                    c.getInt(c.getColumnIndexOrThrow("active")) == 1);
        }
    }

    /** Update a recurring instruction without changing transactions already recorded. */
    public void updateRecurring(long id,String type,long amount,Category category,String note,
                                String frequency,String nextDue,String endDate) {
        ContentValues v=new ContentValues();
        v.put("type",type);v.put("amount",amount);v.put("category_id",category.id);
        v.put("category_name",category.name);v.put("category_icon",category.icon);
        v.put("note",note);v.put("frequency",frequency);v.put("next_due",nextDue);
        v.put("end_date",endDate);
        getWritableDatabase().update("recurring",v,"_id=?",new String[]{String.valueOf(id)});
    }

    /** Edit the selected occurrence and apply the updated terms to future occurrences. */
    public void updateRecurringFromTransaction(long recurringId,long transactionId,String type,
            long amount,Category category,String note,String date,String payment,
            String frequency,String endDate) {
        SQLiteDatabase database=getWritableDatabase();
        database.beginTransaction();
        try {
            LocalDate next=nextDate(LocalDate.parse(date),frequency);
            LocalDate today=LocalDate.now();
            while(!next.isAfter(today))next=nextDate(next,frequency);

            ContentValues rule=new ContentValues();
            rule.put("type",type);rule.put("amount",amount);rule.put("category_id",category.id);
            rule.put("category_name",category.name);rule.put("category_icon",category.icon);
            rule.put("note",note);rule.put("frequency",frequency);
            rule.put("next_due",next.toString());rule.put("end_date",endDate);
            database.update("recurring",rule,"_id=?",new String[]{String.valueOf(recurringId)});

            ContentValues transaction=new ContentValues();
            transaction.put("type",type);transaction.put("amount",amount);
            transaction.put("category_id",category.id);transaction.put("category_name",category.name);
            transaction.put("category_icon",category.icon);transaction.put("note",note);
            transaction.put("date",date);transaction.put("payment",payment);
            database.update("transactions",transaction,"_id=?",new String[]{String.valueOf(transactionId)});
            database.setTransactionSuccessful();
        } finally {
            database.endTransaction();
        }
    }

    public void toggleRecurring(long id, boolean active) {
        ContentValues v = new ContentValues(); v.put("active", active ? 1 : 0);
        getWritableDatabase().update("recurring", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void deleteRecurring(long id) { getWritableDatabase().delete("recurring", "_id=?", new String[]{String.valueOf(id)}); }

    public void processRecurring() {
        SQLiteDatabase db = getWritableDatabase();
        LocalDate today = LocalDate.now();
        db.beginTransaction();
        try (Cursor c = db.rawQuery("SELECT * FROM recurring WHERE active=1", null)) {
            LocalDate dataStart=LocalDate.parse(dataStartDate());
            // Remove only auto-generated recurring occurrences before the first entered record.
            // Manually entered transactions are never touched.
            db.delete("transactions", "recurring_id>0 AND date<?", new String[]{dataStart.toString()});
            while (c.moveToNext()) {
                long id = c.getLong(c.getColumnIndexOrThrow("_id"));
                String type = c.getString(c.getColumnIndexOrThrow("type"));
                long amount = c.getLong(c.getColumnIndexOrThrow("amount"));
                long categoryId = c.getLong(c.getColumnIndexOrThrow("category_id"));
                String categoryName = c.getString(c.getColumnIndexOrThrow("category_name"));
                String categoryIcon = c.getString(c.getColumnIndexOrThrow("category_icon"));
                String note = c.getString(c.getColumnIndexOrThrow("note"));
                String frequency = c.getString(c.getColumnIndexOrThrow("frequency"));
                String next = c.getString(c.getColumnIndexOrThrow("next_due"));
                String end = c.getString(c.getColumnIndexOrThrow("end_date"));
                LocalDate due = LocalDate.parse(next);
                while (due.isBefore(dataStart)) due=nextDate(due,frequency);
                while (!due.isAfter(today) && (end == null || end.isEmpty() || !due.isAfter(LocalDate.parse(end)))) {
                    addTransaction(type, amount, categoryId, categoryName, categoryIcon, note, due.toString(), "הוראה קבועה", id, due.toString());
                    due = nextDate(due, frequency);
                }
                ContentValues v = new ContentValues();
                v.put("next_due", due.toString());
                if (end != null && !end.isEmpty() && due.isAfter(LocalDate.parse(end))) v.put("active", 0);
                db.update("recurring", v, "_id=?", new String[]{String.valueOf(id)});
            }
            db.setTransactionSuccessful();
        } catch (Exception ignored) {
        } finally { db.endTransaction(); }
    }

    private LocalDate nextDate(LocalDate date, String frequency) {
        switch (frequency) {
            case "DAILY": return date.plusDays(1);
            case "WEEKLY": return date.plusWeeks(1);
            case "BIMONTHLY": return date.plusMonths(2);
            case "YEARLY": return date.plusYears(1);
            default: return date.plusMonths(1);
        }
    }

    public String exportJson() throws Exception {
        JSONObject root = new JSONObject(); root.put("format", "budget-manager-backup-v1");
        JSONArray cats = new JSONArray();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM categories", null)) {
            while (c.moveToNext()) { JSONObject o = new JSONObject(); o.put("id", c.getLong(0)); o.put("name", c.getString(1)); o.put("icon", c.getString(2)); o.put("type", c.getString(3)); o.put("monthly_budget", c.getLong(4)); o.put("yearly_budget", c.getLong(5)); cats.put(o); }
        }
        JSONArray txs = new JSONArray();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM transactions", null)) {
            while (c.moveToNext()) { JSONObject o = new JSONObject(); o.put("id", c.getLong(0)); o.put("type", c.getString(1)); o.put("amount", c.getLong(2)); o.put("category_id", c.getLong(3)); o.put("category_name", c.getString(4)); o.put("category_icon", c.getString(5)); o.put("note", c.getString(6)); o.put("date", c.getString(7)); o.put("payment", c.getString(8)); o.put("recurring_id", c.getLong(9)); o.put("recurring_due", c.isNull(10) ? JSONObject.NULL : c.getString(10)); txs.put(o); }
        }
        JSONArray rules = new JSONArray();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM recurring", null)) {
            while (c.moveToNext()) { JSONObject o = new JSONObject(); o.put("id", c.getLong(0)); o.put("type", c.getString(1)); o.put("amount", c.getLong(2)); o.put("category_id", c.getLong(3)); o.put("category_name", c.getString(4)); o.put("category_icon", c.getString(5)); o.put("note", c.getString(6)); o.put("frequency", c.getString(7)); o.put("next_due", c.getString(8)); o.put("end_date", c.isNull(9) ? JSONObject.NULL : c.getString(9)); o.put("active", c.getInt(10)); rules.put(o); }
        }
        JSONObject settings = new JSONObject();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT key,value FROM settings", null)) { while (c.moveToNext()) settings.put(c.getString(0), c.getString(1)); }
        root.put("categories", cats); root.put("transactions", txs); root.put("recurring", rules); root.put("settings", settings);
        return root.toString(2);
    }

    public void importJson(String json) throws Exception {
        JSONObject root = new JSONObject(json);
        if (!"budget-manager-backup-v1".equals(root.optString("format"))) throw new Exception("קובץ הגיבוי אינו מזוהה");
        SQLiteDatabase db = getWritableDatabase(); db.beginTransaction();
        try {
            db.delete("transactions", null, null); db.delete("categories", null, null); db.delete("recurring", null, null); db.delete("settings", null, null);
            JSONArray cats = root.getJSONArray("categories");
            for (int i=0;i<cats.length();i++) { JSONObject o=cats.getJSONObject(i); ContentValues v=new ContentValues(); v.put("_id",o.getLong("id")); v.put("name",o.getString("name")); v.put("icon",o.getString("icon")); v.put("type",o.getString("type")); v.put("monthly_budget",o.optLong("monthly_budget")); v.put("yearly_budget",o.optLong("yearly_budget")); db.insert("categories",null,v); }
            JSONArray txs = root.getJSONArray("transactions");
            for (int i=0;i<txs.length();i++) { JSONObject o=txs.getJSONObject(i); ContentValues v=new ContentValues(); v.put("_id",o.getLong("id")); v.put("type",o.getString("type")); v.put("amount",o.getLong("amount")); v.put("category_id",o.optLong("category_id")); v.put("category_name",o.getString("category_name")); v.put("category_icon",o.getString("category_icon")); v.put("note",o.optString("note")); v.put("date",o.getString("date")); v.put("payment",o.optString("payment")); v.put("recurring_id",o.optLong("recurring_id")); if (o.isNull("recurring_due")) v.putNull("recurring_due"); else v.put("recurring_due",o.getString("recurring_due")); db.insert("transactions",null,v); }
            JSONArray rules = root.optJSONArray("recurring");
            if (rules != null) for (int i=0;i<rules.length();i++) { JSONObject o=rules.getJSONObject(i); ContentValues v=new ContentValues(); v.put("_id",o.getLong("id")); v.put("type",o.getString("type")); v.put("amount",o.getLong("amount")); v.put("category_id",o.optLong("category_id")); v.put("category_name",o.getString("category_name")); v.put("category_icon",o.getString("category_icon")); v.put("note",o.optString("note")); v.put("frequency",o.getString("frequency")); v.put("next_due",o.getString("next_due")); if(o.isNull("end_date"))v.putNull("end_date");else v.put("end_date",o.getString("end_date")); v.put("active",o.optInt("active",1)); db.insert("recurring",null,v); }
            JSONObject settings = root.optJSONObject("settings");
            if (settings != null) { JSONArray keys = settings.names(); if (keys != null) for(int i=0;i<keys.length();i++){String k=keys.getString(i); putSetting(db,k,settings.getString(k));} }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public String exportCsv() {
        StringBuilder out = new StringBuilder("\uFEFFתאריך,סוג,סכום בשקלים,קטגוריה,תיאור,אמצעי תשלום\n");
        try (Cursor c = getReadableDatabase().rawQuery("SELECT date,type,amount,category_name,note,payment FROM transactions ORDER BY date,_id", null)) {
            while (c.moveToNext()) {
                out.append(csv(c.getString(0))).append(',').append(csv("INCOME".equals(c.getString(1)) ? "הכנסה" : "הוצאה")).append(',');
                out.append(String.format(java.util.Locale.US, "%.2f", c.getLong(2) / 100.0)).append(',');
                out.append(csv(c.getString(3))).append(',').append(csv(c.getString(4))).append(',').append(csv(c.getString(5))).append('\n');
            }
        }
        return out.toString();
    }

    private String csv(String s) { if (s == null) s = ""; return "\"" + s.replace("\"", "\"\"") + "\""; }

    public static class Category {
        public long id, monthlyBudget, yearlyBudget; public String name, icon, type;
        public Category(long id,String name,String icon,String type,long monthly,long yearly){this.id=id;this.name=name;this.icon=icon;this.type=type;this.monthlyBudget=monthly;this.yearlyBudget=yearly;}
        @Override public String toString(){return (icon!=null&&icon.startsWith("IMG:")?"🖼️":icon)+" "+name;}
    }
    public static class TransactionRecord {
        public long id, amount, categoryId, recurringId; public String type, categoryName, categoryIcon, note, date, payment;
        public TransactionRecord(long id,String type,long amount,long categoryId,String name,String icon,String note,String date,String payment,long recurringId){this.id=id;this.type=type;this.amount=amount;this.categoryId=categoryId;this.categoryName=name;this.categoryIcon=icon;this.note=note;this.date=date;this.payment=payment;this.recurringId=recurringId;}
    }
    public static class CategoryTotal {
        public long categoryId,total;
        public String name,icon;
        public CategoryTotal(String n,String i,long t){this(0,n,i,t);}
        public CategoryTotal(long id,String n,String i,long t){categoryId=id;name=n;icon=i;total=t;}
    }
    public static class PaymentTotal {
        public String method;
        public long total;
        public PaymentTotal(String method,long total){this.method=method;this.total=total;}
    }
    public static class RecurringRule {
        public long id,amount,categoryId; public String type,categoryName,categoryIcon,note,frequency,nextDue,endDate; public boolean active;
        public RecurringRule(long id,String type,long amount,long categoryId,String name,String icon,String note,String frequency,String nextDue,String endDate,boolean active){this.id=id;this.type=type;this.amount=amount;this.categoryId=categoryId;this.categoryName=name;this.categoryIcon=icon;this.note=note;this.frequency=frequency;this.nextDue=nextDue;this.endDate=endDate;this.active=active;}
    }
}
