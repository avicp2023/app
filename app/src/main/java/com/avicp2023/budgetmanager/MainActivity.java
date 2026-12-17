package com.avicp2023.budgetmanager;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.Window;
import android.util.Base64;
import android.widget.*;

import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.time.temporal.ChronoUnit;

public class MainActivity extends Activity {
    private BudgetDb db;
    private PinSecurity pinSecurity;
    private LinearLayout root, pageHost, bottomBar;
    private int currentTab = 0;
    private int statisticsPeriod = 2;
    private boolean activityReady = false;
    private boolean lockOnResume = false;
    private boolean locked = false;
    private boolean categoryTransactionsOpen = false;
    private long categoryDetailId = -1;
    private String categoryDetailName = "";
    private String categoryDetailIcon = "📦";
    private String categoryDetailType = "EXPENSE";
    private int categoryDetailPeriod = 2;
    private String detailPaymentMethod = null;
    private boolean detailAggregateTypeMode = false;
    private static final int REQ_BACKUP = 7101, REQ_CSV = 7102, REQ_RESTORE = 7103, REQ_CATEGORY_ICON = 7104, REQ_EXCEL = 7105;
    private LocalDate[] pendingExcelMonthRange;
    private LocalDate[] pendingExcelYearRange;
    private String[] pendingCategoryIcon;
    private FrameLayout pendingCategoryIconPreview;
    private final String[] emojiOptions = {"🛒","🧺","🍽️","🍎","🥦","🍞","🥩","☕","🏠","🏢","🛋️","🛏️","🚿","🚰","🧹","💡","🔌","🚗","🚕","🚌","🚆","⛽","🚲","🅿️","✈️","🏨","🧳","🩺","💊","🦷","🏥","👕","👟","🧸","🐶","🐱","🐾","📚","🎓","💼","📱","💻","🌐","📞","🎧","🎮","🎨","🎵","⚽","🏋️","🏊","🎬","🎁","💐","🏦","💳","💸","📈","🛡️","📦","🛠️","🧰","📶"};
    private final String[] paymentOptions = {"מזומן","כרטיס אשראי","העברה בנקאית","הוראת קבע","אחר"};
    private final String[] frequencyLabels = {"חודשי","שבועי","אחת לחודשיים","שנתי","יומי"};
    private final String[] frequencyCodes = {"MONTHLY","WEEKLY","BIMONTHLY","YEARLY","DAILY"};
    private interface FormSaveAction { boolean save(); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        getWindow().setStatusBarColor(Color.rgb(18,45,86));
        getWindow().setNavigationBarColor(Color.rgb(255,255,255));
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        db = new BudgetDb(this);
        pinSecurity = new PinSecurity(this);
        db.processRecurring();
        activityReady = true;
        if (pinSecurity.isEnabled() && pinSecurity.shouldLockNow(System.currentTimeMillis())) {
            showPinLockScreen();
        } else {
            openMainApp();
        }
    }

    @Override protected void onPause() {
        if (activityReady && pinSecurity != null && pinSecurity.isEnabled() && !locked) {
            lockOnResume = true;
            pinSecurity.recordBackgroundedAt(System.currentTimeMillis());
        }
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (activityReady && lockOnResume && pinSecurity != null && pinSecurity.isEnabled()) {
            lockOnResume = false;
            if (pinSecurity.shouldLockNow(System.currentTimeMillis())) {
                showPinLockScreen();
            } else {
                pinSecurity.clearBackgroundedAt();
            }
        }
        if(activityReady && !locked && root!=null) render();
    }

    @Override public void onBackPressed() {
        if (locked) return;
        if (categoryTransactionsOpen) {
            categoryTransactionsOpen = false;
            detailPaymentMethod=null;
            detailAggregateTypeMode=false;
            render();
            return;
        }
        super.onBackPressed();
    }

    private void openMainApp() {
        locked = false;
        if (pinSecurity != null) pinSecurity.clearBackgroundedAt();
        if (pinSecurity != null && pinSecurity.isEnabled()) {
            getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE,
                    android.view.WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        }
        buildShell();
        render();
    }

    private void showPinLockScreen() {
        locked = true;
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE |
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setBackgroundColor(Color.rgb(245,247,251));

        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setGravity(Gravity.CENTER_HORIZONTAL);
        screen.setPadding(dp(16),dp(12),dp(16),dp(16));
        screen.setClipToPadding(false);

        LinearLayout panel = card();
        int panelPadding = screenWidthDp() < 360 ? 16 : 22;
        panel.setPadding(dp(panelPadding),dp(panelPadding),dp(panelPadding),dp(panelPadding));
        panel.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView logo = text("₪",27,Color.WHITE,true);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(rounded(Color.rgb(37,99,235),18));
        panel.addView(logo,params(54,54,0,0,0,10));

        TextView title = text("האפליקציה נעולה",20,Color.rgb(20,48,91),true);
        title.setGravity(Gravity.CENTER);
        panel.addView(title,params(-1,-2,0,0,0,4));

        TextView subtitle = text("הזן את קוד ה-PIN כדי להמשיך",12,Color.rgb(103,122,148),false);
        subtitle.setGravity(Gravity.CENTER);
        panel.addView(subtitle,params(-1,-2,0,0,0,12));

        EditText pinField = pinEdit("קוד PIN – 4 עד 8 ספרות");
        pinField.setTextSize(19);
        pinField.setLetterSpacing(0.18f);
        panel.addView(pinField,params(-1,50,0,0,0,7));

        CheckBox reveal = new CheckBox(this);
        reveal.setText("הצג ספרות בזמן ההקלדה");
        reveal.setTextSize(12);
        reveal.setTextColor(Color.rgb(45,92,158));
        reveal.setButtonTintList(android.content.res.ColorStateList.valueOf(Color.rgb(37,99,235)));
        reveal.setOnCheckedChangeListener((button,checked)->setPinFieldVisible(pinField,checked));
        panel.addView(reveal,params(-1,-2,0,0,0,8));

        TextView unlock = (TextView)actionButton("פתיחת האפליקציה",Color.rgb(37,99,235),()->unlockWithPin(pinField));
        panel.addView(unlock,params(-1,46,0,0,0,0));
        pinField.setOnEditorActionListener((v,actionId,event)->{unlockWithPin(pinField);return true;});

        screen.addView(panel,new LinearLayout.LayoutParams(-1,-2));
        scroll.addView(screen,new ScrollView.LayoutParams(-1,-2));
        setContentView(scroll);

        pinField.setOnFocusChangeListener((view,hasFocus)->{
            if(hasFocus) scroll.post(()->scrollFocusedField(scroll,pinField));
        });
        scroll.addOnLayoutChangeListener((view,left,top,right,bottom,oldLeft,oldTop,oldRight,oldBottom)->{
            if(pinField.hasFocus()) scroll.post(()->scrollFocusedField(scroll,pinField));
        });
    }

    private EditText pinEdit(String hint) {
        EditText field=edit(hint,InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        field.setTextDirection(View.TEXT_DIRECTION_LTR);
        field.setGravity(Gravity.CENTER);
        return field;
    }

    private void setPinFieldVisible(EditText field,boolean visible) {
        int cursor=field.getSelectionStart();
        field.setInputType(InputType.TYPE_CLASS_NUMBER|
                (visible?InputType.TYPE_NUMBER_VARIATION_NORMAL:InputType.TYPE_NUMBER_VARIATION_PASSWORD));
        field.setTypeface(Typeface.DEFAULT);
        if(cursor>=0)field.setSelection(Math.min(cursor,field.length()));
    }

    private void unlockWithPin(EditText field) {
        if(pinSecurity.verifyPin(field.getText().toString())) {
            openMainApp();
        } else {
            String issue=pinSecurity.getLastVerificationIssue();
            field.setError(issue==null||issue.isEmpty()
                    ?"הקוד אינו תואם. בדוק את הספרות או הצג אותן לפני שליחה."
                    :issue);
            field.requestFocus();
        }
    }

    private void showPinSetupDialog() {
        boolean alreadyEnabled=pinSecurity.isEnabled();
        LinearLayout form=formBox();
        EditText current=null;
        if(alreadyEnabled) {
            current=pinEdit("קוד PIN נוכחי");
            form.addView(fieldLabel("אימות הקוד הנוכחי"));
            form.addView(current);
        }
        EditText newPin=pinEdit("קוד חדש – 4 עד 8 ספרות");
        EditText confirm=pinEdit("הקלד שוב את הקוד החדש");
        form.addView(fieldLabel("קוד חדש"));
        form.addView(newPin);
        form.addView(fieldLabel("אימות הקוד החדש"));
        form.addView(confirm);

        EditText currentField=current;
        CheckBox reveal=new CheckBox(this);
        reveal.setText("הצג ספרות בזמן ההקלדה");
        reveal.setTextSize(12);
        reveal.setTextColor(Color.rgb(45,92,158));
        reveal.setButtonTintList(android.content.res.ColorStateList.valueOf(Color.rgb(31,103,210)));
        reveal.setOnCheckedChangeListener((button,checked)->{
            if(currentField!=null)setPinFieldVisible(currentField,checked);
            setPinFieldVisible(newPin,checked);
            setPinFieldVisible(confirm,checked);
        });
        form.addView(reveal,params(-1,-2,0,dp(8),0,0));
        addText(form,"הזן את אותו הקוד בשני השדות. אפשר להציג את הספרות כדי לוודא שהן זהות.",11,Color.rgb(103,122,148),false,4,4);

        showFormDialog(alreadyEnabled?"שינוי קוד PIN":"הפעלת נעילה עם PIN",form,"שמירה",()->{
            if(alreadyEnabled&&!pinSecurity.verifyPin(currentField.getText().toString())) {
                currentField.setError("קוד PIN נוכחי אינו תואם");
                return false;
            }
            String one=PinSecurity.normalizeDigits(newPin.getText().toString());
            String two=PinSecurity.normalizeDigits(confirm.getText().toString());
            if(!PinSecurity.isValidPin(one)) {
                newPin.setError("הקוד חייב להכיל 4 עד 8 ספרות");
                return false;
            }
            if(!one.equals(two)) {
                confirm.setError("הקודים אינם זהים. הצג את הספרות ובדוק שוב.");
                return false;
            }
            try {
                pinSecurity.savePin(one);
                if(!pinSecurity.verifyPin(one))
                    throw new IllegalStateException("בדיקת ה-PIN לאחר השמירה נכשלה. הקוד לא הופעל.");
                getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);
                toast("נעילת PIN נשמרה ונבדקה בהצלחה");
                render();
                return true;
            } catch(Exception e) {
                new AlertDialog.Builder(this).setTitle("לא ניתן לשמור PIN")
                        .setMessage(e.getMessage()==null?"שגיאה בשמירת קוד ה-PIN":e.getMessage())
                        .setPositiveButton("אישור",null).show();
                return false;
            }
        });
    }

    private void showDisablePinDialog() {
        LinearLayout form=formBox();
        EditText current=pinEdit("קוד PIN נוכחי");
        form.addView(fieldLabel("לאימות זהותך, הזן את הקוד הנוכחי"));
        form.addView(current);
        CheckBox reveal=new CheckBox(this);
        reveal.setText("הצג ספרות בזמן ההקלדה");
        reveal.setTextSize(12);
        reveal.setOnCheckedChangeListener((button,checked)->setPinFieldVisible(current,checked));
        form.addView(reveal);
        showFormDialog("ביטול נעילת PIN",form,"ביטול נעילה",()->{
            if(!pinSecurity.verifyPin(current.getText().toString())) {
                current.setError("קוד PIN אינו תואם");
                return false;
            }
            pinSecurity.clearPin();
            pinSecurity.clearBackgroundedAt();
            lockOnResume=false;
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
            toast("נעילת PIN בוטלה");
            render();
            return true;
        });
    }

    private void buildShell() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(Color.rgb(245,247,251));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        int compactWidth = screenWidthDp();
        int headerSide = compactWidth < 360 ? 12 : compactWidth < 400 ? 15 : 18;
        header.setPadding(dp(headerSide),dp(13),dp(headerSide),dp(12));
        GradientDrawable headerBackground = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(20,48,91),Color.rgb(37,99,235)});
        header.setBackground(headerBackground);

        TextView mark = text("₪",23,Color.rgb(37,99,235),true);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(rounded(Color.WHITE,14));
        mark.setPadding(dp(11),dp(7),dp(11),dp(7));
        header.addView(mark);

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setPadding(dp(compactWidth < 360 ? 8 : 12),0,0,0);
        titleBox.addView(text("ניהול תקציב",compactWidth < 360 ? 18 : 20,Color.WHITE,true));
        TextView tagline = text("הכסף שלך, בשליטה שלך",11,Color.rgb(224,235,252),false);
        if(compactWidth < 360) tagline.setVisibility(View.GONE);
        titleBox.addView(tagline);
        header.addView(titleBox,new LinearLayout.LayoutParams(0,-2,1));

        TextView date = text(LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                12,Color.rgb(224,235,252),false);
        if(compactWidth < 380) date.setVisibility(View.GONE);
        header.addView(date);
        root.addView(header);

        pageHost = new LinearLayout(this);
        pageHost.setOrientation(LinearLayout.VERTICAL);
        root.addView(pageHost,new LinearLayout.LayoutParams(-1,0,1));

        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setPadding(dp(compactWidth < 360 ? 3 : 6),dp(6),dp(compactWidth < 360 ? 3 : 6),dp(6));
        bottomBar.setBackgroundColor(Color.WHITE);
        bottomBar.setElevation(dp(9));

        String[] labels = {"ראשי","תנועות","סטטיסטיקה","הגדרות"};
        int[] icons = {R.drawable.ic_nav_home,R.drawable.ic_nav_transactions,
                R.drawable.ic_nav_stats,R.drawable.ic_nav_settings};
        for(int i=0;i<labels.length;i++){
            final int tab=i;
            LinearLayout item=new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(2),dp(6),dp(2),dp(5));
            ImageView icon=new ImageView(this);
            icon.setImageResource(icons[i]);
            icon.setColorFilter(Color.rgb(135,148,169));
            icon.setContentDescription(labels[i]);
            TextView label=text(labels[i],compactWidth<360?9:10,Color.rgb(135,148,169),false);
            label.setGravity(Gravity.CENTER);
            item.addView(icon,new LinearLayout.LayoutParams(dp(23),dp(23)));
            item.addView(label,params(-1,-2,0,3,0,0));
            item.setOnClickListener(v->{categoryTransactionsOpen=false;detailPaymentMethod=null;detailAggregateTypeMode=false;currentTab=tab;render();});
            bottomBar.addView(item,new LinearLayout.LayoutParams(0,-2,1));
        }
        root.addView(bottomBar);
        setContentView(root);
    }

    private void render() {
        pageHost.removeAllViews();
        if (categoryTransactionsOpen) renderCategoryTransactionsPage();
        else if (currentTab == 0) renderHome();
        else if (currentTab == 1) renderTransactions();
        else if (currentTab == 2) renderStatistics();
        else renderSettings();
        updateNavColors();
    }

    private void updateNavColors() {
        for(int i=0;i<bottomBar.getChildCount();i++){
            LinearLayout item=(LinearLayout)bottomBar.getChildAt(i);
            int color=i==currentTab?Color.rgb(31,103,210):Color.rgb(103,122,148);
            item.setBackground(i==currentTab ? rounded(Color.rgb(226,238,253),12) : null);
            ((ImageView)item.getChildAt(0)).setColorFilter(color);
            ((TextView)item.getChildAt(1)).setTextColor(color);
        }
    }

    private LinearLayout body() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int width = screenWidthDp();
        int horizontal = width < 360 ? 12 : width < 400 ? 15 : 18;
        body.setPadding(dp(horizontal),dp(width < 360 ? 14 : 18),dp(horizontal),dp(24));
        body.setClipToPadding(false);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        scroll.addView(body);
        pageHost.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
        return body;
    }

    private void renderHome() {
        LinearLayout b=body();
        LocalDate today=LocalDate.now();
        LocalDate[] cycle=BudgetCycle.range(today,budgetCycleStartDay());
        LocalDate cycleStart=cycle[0],cycleEnd=cycle[1];
        String yearStart=today.withDayOfYear(1).toString(), yearEnd=today.withDayOfYear(today.lengthOfYear()).toString();
        long income=db.sumIncludingRecurringForecast("INCOME",cycleStart.toString(),cycleEnd.toString());
        long expense=db.sumIncludingRecurringForecast("EXPENSE",cycleStart.toString(),cycleEnd.toString());
        long monthlyBudgetUse=expense;
        long balance=db.balance();
        long mBudget=settingLong("monthly_budget"), yBudget=settingLong("yearly_budget");
        addText(b,"שלום! הנה תמונת המצב שלך",16,Color.rgb(18,45,86),true,0,10);
        LinearLayout balanceCard=card();
        boolean negativeBalance=balance<0;
        GradientDrawable balanceGradient = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                negativeBalance?new int[]{Color.rgb(150,35,55),Color.rgb(205,55,75)}
                        :new int[]{Color.rgb(18,45,86),Color.rgb(31,103,210)});
        balanceGradient.setCornerRadius(dp(18));
        balanceCard.setBackground(balanceGradient);
        balanceCard.addView(text(negativeBalance?"יתרה כוללת · יתרה שלילית":"יתרה כוללת",13,Color.rgb(255,235,238),false));
        balanceCard.addView(text((negativeBalance?"−":"")+money(Math.abs(balance)),30,Color.WHITE,true));
        balanceCard.addView(text("כולל יתרת פתיחה וכל התנועות מתאריך תחילת השימוש · לחיצה לפירוט",11,Color.rgb(222,235,252),false));
        balanceCard.setOnClickListener(v->showAggregateDetailsForPeriod("ALL",StatisticsPeriods.ALL));
        b.addView(balanceCard,params(-1,-2,0,0,0,14));
        View cycleIncomeCard=summaryCard("הכנסות במחזור",income,"↗",Color.rgb(53,130,111));
        View cycleExpenseCard=summaryCard("הוצאות במחזור",expense,"↘",Color.rgb(177,91,103));
        cycleIncomeCard.setOnClickListener(v->showAggregateDetailsForPeriod("INCOME",StatisticsPeriods.MONTH));
        cycleExpenseCard.setOnClickListener(v->showAggregateDetailsForPeriod("EXPENSE",StatisticsPeriods.MONTH));
        addSummaryPair(b,cycleIncomeCard,cycleExpenseCard,14);
        renderFinanceInsights(b,today,balance,income,expense,mBudget,cycleStart,cycleEnd);
        addText(b,"תקציבים",16,Color.rgb(18,45,86),true,0,8);
        String cycleLabel=DateFormats.display(cycleStart.toString())+" – "+DateFormats.display(cycleEnd.toString());
        View monthlyBudgetCard=budgetCard("תקציב חודשי · "+cycleLabel,mBudget,monthlyBudgetUse);
        monthlyBudgetCard.setOnClickListener(v->showAggregateDetailsForPeriod("EXPENSE",StatisticsPeriods.MONTH));
        b.addView(monthlyBudgetCard,params(-1,-2,0,0,0,4));
        addText(b,"מחזור התקציב מתאפס בכל יום "+budgetCycleStartDay()+" בחודש. החישוב כולל תנועות שנרשמו והוראות מחזוריות הצפויות במחזור הנוכחי.",10,Color.rgb(103,122,148),false,0,10);
        addText(b,"היתרה הכוללת כוללת תנועות מתאריך תחילת השימוש ("+DateFormats.display(db.dataStartDate())+"); התקציב החודשי מתייחס למחזור התאריכים שמופיע למעלה.",10,Color.rgb(103,122,148),false,0,2);
        long yearlyExpense=db.sum("EXPENSE",yearStart,today.toString());
        View yearlyBudgetCard=budgetCard("תקציב שנתי",yBudget,yearlyExpense);
        yearlyBudgetCard.setOnClickListener(v->showAggregateDetailsForPeriod("EXPENSE",StatisticsPeriods.YEAR));
        b.addView(yearlyBudgetCard,params(-1,-2,0,0,0,15));
        addText(b,"תנועות אחרונות",16,Color.rgb(18,45,86),true,0,8);
        List<BudgetDb.TransactionRecord> recent=db.recentTransactions(5);
        if(recent.isEmpty()) b.addView(emptyMessage("עדיין אין תנועות. הוסף הכנסה או הוצאה כדי להתחיל."));
        for(BudgetDb.TransactionRecord t:recent) b.addView(transactionCard(t),params(-1,-2,0,0,0,8));
        LinearLayout quick=row();
        quick.addView(actionButton("＋ הוצאה",Color.rgb(177,91,103),()->showTransactionDialog("EXPENSE",null)),new LinearLayout.LayoutParams(0,dp(48),1));
        quick.addView(actionButton("＋ הכנסה",Color.rgb(31,103,210),()->showTransactionDialog("INCOME",null)),new LinearLayout.LayoutParams(0,dp(48),1));
        b.addView(quick,params(-1,-2,0,0,0,14));
    }

    private void renderFinanceInsights(LinearLayout parent,LocalDate today,long balance,
                                       long projectedIncome,long projectedExpense,long monthlyBudget,
                                       LocalDate cycleStart,LocalDate cycleEnd) {
        LocalDate tomorrow=today.plusDays(1);
        long futureRecurringExpenses=tomorrow.isAfter(cycleEnd)?0:
                db.sumFutureRecurring("EXPENSE",tomorrow.toString(),cycleEnd.toString());
        long freeToSpend=FinanceInsights.freeToSpend(balance,futureRecurringExpenses,
                monthlyBudget,projectedExpense);

        LinearLayout freeCard=card();
        freeCard.addView(text("כמה באמת נשאר לי להוציא?",15,Color.rgb(20,48,91),true));
        freeCard.addView(text(money(freeToSpend),27,freeToSpend>0?Color.rgb(35,145,112):Color.rgb(190,74,91),true));
        freeCard.addView(text("לאחר התחייבויות מחזוריות שנותרו עד סוף מחזור התקציב"+
                (monthlyBudget>0?" ובהתחשב בתקציב המחזור.":"."),10,Color.rgb(103,122,148),false));
        freeCard.setOnClickListener(v->showAggregateDetailsForPeriod("EXPENSE",StatisticsPeriods.MONTH));
        parent.addView(freeCard,params(-1,-2,0,0,0,9));

        int elapsedDays=(int)Math.max(1,ChronoUnit.DAYS.between(cycleStart,today)+1);
        int remainingDays=(int)Math.max(0,ChronoUnit.DAYS.between(today,cycleEnd));
        long nonRecurringExpensesToDate=db.sumNonRecurring("EXPENSE",cycleStart.toString(),today.toString());
        long futureRecurringIncome=tomorrow.isAfter(cycleEnd)?0:
                db.sumFutureRecurring("INCOME",tomorrow.toString(),cycleEnd.toString());
        long remainingVariableExpenses=FinanceInsights.projectedVariableExpenses(
                nonRecurringExpensesToDate,elapsedDays,remainingDays);
        long committedForecastBalance=FinanceInsights.projectedBalanceFromRecurring(
                balance,futureRecurringIncome,futureRecurringExpenses);
        long forecastEndBalance=FinanceInsights.projectedEndBalanceWithVariableExpenses(
                committedForecastBalance,0,0,remainingVariableExpenses);

        LinearLayout committedForecastCard=card();
        committedForecastCard.addView(text("תחזית לפי הוראות מחזוריות קיימות",15,Color.rgb(20,48,91),true));
        committedForecastCard.addView(text(money(committedForecastBalance),23,
                committedForecastBalance>=0?Color.rgb(35,145,112):Color.rgb(190,74,91),true));
        committedForecastCard.addView(text("יתרה צפויה בסוף המחזור · ללא אומדנים",11,Color.rgb(45,92,158),true));
        committedForecastCard.addView(text("יתרה נוכחית: "+money(balance),11,Color.rgb(45,92,158),true));
        committedForecastCard.addView(text("הכנסות מחזוריות מתוזמנות: +"+money(futureRecurringIncome),
                11,Color.rgb(35,145,112),true));
        committedForecastCard.addView(text("הוצאות מחזוריות מתוזמנות: −"+money(futureRecurringExpenses),
                11,Color.rgb(190,74,91),true));
        committedForecastCard.addView(text("מבוסס רק על הוראות מחזוריות פעילות עם סכום ותאריך חיוב. אינו כולל הוצאות משתנות משוערות.",
                10,Color.rgb(103,122,148),false));
        committedForecastCard.addView(text("תקופה: "+DateFormats.display(cycleStart.toString())+" – "+
                DateFormats.display(cycleEnd.toString())+" · "+remainingDays+" ימים נותרו",
                10,Color.rgb(103,122,148),false));
        committedForecastCard.setOnClickListener(v->showAggregateDetailsForPeriod("ALL",StatisticsPeriods.MONTH));
        parent.addView(committedForecastCard,params(-1,-2,0,0,0,9));

        LinearLayout variableEstimateCard=card();
        variableEstimateCard.addView(text("אומדן הוצאות משתנות · הערכה בלבד",15,Color.rgb(125,78,20),true));
        variableEstimateCard.addView(text("−"+money(remainingVariableExpenses),23,Color.rgb(177,91,103),true));
        variableEstimateCard.addView(text("זהו חישוב משוער, לא חיוב מתוזמן ולא התחייבות ודאית.",11,
                Color.rgb(125,78,20),true));
        variableEstimateCard.addView(text("האומדן מבוסס על ממוצע ההוצאות שאינן מחזוריות שנרשמו עד היום, כפול "+remainingDays+" הימים שנותרו.",
                10,Color.rgb(103,122,148),false));
        parent.addView(variableEstimateCard,params(-1,-2,0,0,0,7));

        LinearLayout combinedForecastCard=card();
        combinedForecastCard.addView(text("תרחיש משוער · כולל הוצאות משתנות",14,Color.rgb(103,122,148),true));
        combinedForecastCard.addView(text(money(forecastEndBalance),21,
                forecastEndBalance>=0?Color.rgb(35,145,112):Color.rgb(190,74,91),true));
        combinedForecastCard.addView(text("תחזית לפי הוראות קיימות פחות אומדן ההוצאות המשתנות. הסכום עשוי להשתנות בפועל.",
                10,Color.rgb(103,122,148),false));
        parent.addView(combinedForecastCard,params(-1,-2,0,0,0,7));

        renderBudgetAlerts(parent,cycleStart,cycleEnd,projectedExpense,monthlyBudget);
        renderSavingsGoal(parent);
        renderWeeklySummary(parent,today);
        renderSuspiciousTransactions(parent,today);
    }


    private boolean isAlertRead(String key) {
        return "1".equals(db.getSetting("read_alert_"+key,"0"));
    }

    private boolean addDismissibleAlert(LinearLayout parent,String key,String message) {
        if(isAlertRead(key))return false;
        LinearLayout line=row();
        TextView label=text("⚠ "+message,12,Color.rgb(165,91,30),true);
        label.setMaxLines(4);
        label.setPadding(0,dp(5),dp(8),dp(5));
        line.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        TextView read=text("נקראה",11,Color.rgb(37,99,235),true);
        read.setGravity(Gravity.CENTER);
        read.setPadding(dp(10),dp(7),dp(10),dp(7));
        read.setBackground(rounded(Color.rgb(232,241,255),10));
        read.setOnClickListener(v->{
            db.setSetting("read_alert_"+key,"1");
            render();
        });
        line.addView(read,params(-2,-2,5,0,0,0));
        line.setPadding(0,dp(3),0,dp(3));
        parent.addView(line,params(-1,-2,0,0,0,0));
        return true;
    }

    private void renderBudgetAlerts(LinearLayout parent,LocalDate cycleStart,LocalDate cycleEnd,
                                    long cycleExpense,long monthlyBudget) {
        List<String[]> alerts=new ArrayList<>();
        String cycleKey=cycleStart.toString();
        if(monthlyBudget>0){
            int pct=FinanceInsights.budgetUsagePercent(cycleExpense,monthlyBudget);
            if(pct>=100)alerts.add(new String[]{"budget_"+cycleKey+"_overall_over",
                    "חריגה מהתקציב הכללי במחזור: "+pct+"% ("+money(cycleExpense-monthlyBudget)+" מעל התקציב)."});
            else if(pct>=80)alerts.add(new String[]{"budget_"+cycleKey+"_overall_80",
                    "נוצלו "+pct+"% מהתקציב במחזור הנוכחי. כדאי לעקוב אחרי ההוצאות שנותרו."});
        }
        Map<Long,Long> categoryAmounts=new LinkedHashMap<>();
        for(BudgetDb.CategoryTotal item:db.categoryTotalsIncludingRecurringForecast(
                cycleStart.toString(),cycleEnd.toString(),"EXPENSE"))
            categoryAmounts.put(item.categoryId,item.total);
        for(BudgetDb.Category category:db.categories("EXPENSE")){
            if(category.monthlyBudget<=0)continue;
            long used=categoryAmounts.containsKey(category.id)?categoryAmounts.get(category.id):0;
            int pct=FinanceInsights.budgetUsagePercent(used,category.monthlyBudget);
            if(pct>=100)alerts.add(new String[]{"budget_"+cycleKey+"_category_"+category.id+"_over",
                    categoryIconLabel(category.icon)+" "+category.name+": חריגה של "+money(used-category.monthlyBudget)+"."});
            else if(pct>=80)alerts.add(new String[]{"budget_"+cycleKey+"_category_"+category.id+"_80",
                    categoryIconLabel(category.icon)+" "+category.name+": נוצלו "+pct+"% מהתקציב."});
        }
        boolean hasUnread=false;
        for(String[] alert:alerts)if(!isAlertRead(alert[0])){hasUnread=true;break;}
        if(!hasUnread)return;
        LinearLayout c=card();
        c.addView(text("התראות תקציב",15,Color.rgb(20,48,91),true));
        for(String[] alert:alerts)addDismissibleAlert(c,alert[0],alert[1]);
        parent.addView(c,params(-1,-2,0,0,0,9));
    }


    private void renderSavingsGoal(LinearLayout parent) {
        long target=settingLong("savings_goal_amount");
        if(target<=0)return;
        long saved=settingLong("savings_goal_saved");
        String name=db.getSetting("savings_goal_name","יעד החיסכון");
        if(name==null||name.trim().isEmpty())name="יעד החיסכון";
        int pct=(int)Math.min(100,Math.round(Math.max(0,saved)*100.0/target));
        LinearLayout c=card();
        c.addView(text("יעד חיסכון · "+name,15,Color.rgb(20,48,91),true));
        c.addView(text(money(saved)+" מתוך "+money(target),14,Color.rgb(45,92,158),true));
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);bar.setProgress(pct);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.rgb(37,99,235)));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(232,238,247)));
        c.addView(bar,params(-1,8,0,8,0,5));
        long remaining=Math.max(0,target-saved);
        c.addView(text(pct+"% הושלמו · נותרו "+money(remaining),11,
                pct>=100?Color.rgb(35,145,112):Color.rgb(103,122,148),true));
        parent.addView(c,params(-1,-2,0,0,0,9));
    }

    private void renderWeeklySummary(LinearLayout parent,LocalDate today) {
        LocalDate weekStart=today.with(java.time.temporal.TemporalAdjusters.previousOrSame(
                java.time.DayOfWeek.MONDAY));
        long income=db.sum("INCOME",weekStart.toString(),today.toString());
        long expense=db.sum("EXPENSE",weekStart.toString(),today.toString());
        List<BudgetDb.CategoryTotal> categories=db.categoryTotals(
                weekStart.toString(),today.toString(),"EXPENSE");
        LinearLayout c=card();
        c.addView(text("הסיכום השבועי שלך",15,Color.rgb(20,48,91),true));
        c.addView(text(DateFormats.display(weekStart.toString())+" – "+DateFormats.display(today.toString()),
                10,Color.rgb(103,122,148),false));
        View weeklyIncomeCard=summaryCard("הכנסות השבוע",income,"↗",Color.rgb(35,145,112));
        View weeklyExpenseCard=summaryCard("הוצאות השבוע",expense,"↘",Color.rgb(190,74,91));
        weeklyIncomeCard.setOnClickListener(v->showAggregateDetailsForPeriod("INCOME",StatisticsPeriods.WEEK));
        weeklyExpenseCard.setOnClickListener(v->showAggregateDetailsForPeriod("EXPENSE",StatisticsPeriods.WEEK));
        addSummaryPair(c,weeklyIncomeCard,weeklyExpenseCard,5);
        long net=income-expense;
        TextView weeklyNet=text("מאזן השבוע: "+money(net)+" · לחיצה לפירוט",12,
                net>=0?Color.rgb(35,145,112):Color.rgb(190,74,91),true);
        weeklyNet.setOnClickListener(v->showAggregateDetailsForPeriod("ALL",StatisticsPeriods.WEEK));
        c.addView(weeklyNet);
        if(!categories.isEmpty()){
            BudgetDb.CategoryTotal top=categories.get(0);
            c.addView(text("הקטגוריה המובילה בהוצאות: "+categoryIconLabel(top.icon)+" "+top.name+" · "+money(top.total),
                    11,Color.rgb(45,92,158),false));
        }
        parent.addView(c,params(-1,-2,0,0,0,9));
    }

    private void renderSuspiciousTransactions(LinearLayout parent,LocalDate today) {
        LocalDate since=today.minusDays(30);
        List<BudgetDb.TransactionRecord> duplicates=db.potentialDuplicateExpenses(since.toString(),3);
        List<BudgetDb.TransactionRecord> unusual=db.unusualExpenses(today.minusDays(90).toString(),3);
        List<String[]> alerts=new ArrayList<>();
        for(BudgetDb.TransactionRecord t:duplicates)
            alerts.add(new String[]{"duplicate_tx_"+t.id,"תנועה חשודה ככפולה: "+t.categoryName+" · "+
                    money(t.amount)+" · "+DateFormats.display(t.date)});
        for(BudgetDb.TransactionRecord t:unusual)
            alerts.add(new String[]{"unusual_tx_"+t.id,"הוצאה גבוהה מהרגיל: "+t.categoryName+" · "+
                    money(t.amount)+" · "+DateFormats.display(t.date)});
        boolean hasUnread=false;
        for(String[] alert:alerts)if(!isAlertRead(alert[0])){hasUnread=true;break;}
        if(!hasUnread)return;
        LinearLayout c=card();
        c.addView(text("תנועות שכדאי לבדוק",15,Color.rgb(20,48,91),true));
        for(String[] alert:alerts)addDismissibleAlert(c,alert[0],alert[1]);
        c.addView(text("לאחר סימון התראה כנקראה, היא לא תוצג שוב. הסימונים הם הצעות לבדיקה בלבד ואינם משנים תנועות.",
                10,Color.rgb(103,122,148),false),params(-1,-2,0,dp(8),0,0));
        parent.addView(c,params(-1,-2,0,0,0,9));
    }


    private void addSummaryPair(LinearLayout parent,View first,View second,int bottomMargin) {
        if (screenWidthDp() < 350) {
            parent.addView(first,params(-1,-2,0,0,0,8));
            parent.addView(second,params(-1,-2,0,0,0,bottomMargin));
            return;
        }
        LinearLayout line=row();
        LinearLayout.LayoutParams firstParams=new LinearLayout.LayoutParams(0,-2,1);
        firstParams.setMargins(0,0,dp(6),0);
        LinearLayout.LayoutParams secondParams=new LinearLayout.LayoutParams(0,-2,1);
        secondParams.setMargins(dp(6),0,0,0);
        line.addView(first,firstParams);
        line.addView(second,secondParams);
        parent.addView(line,params(-1,-2,0,0,0,bottomMargin));
    }

    private View summaryCard(String label,long amount,String symbol,int color) {
        LinearLayout c=card();
        c.addView(text(symbol,18,color,true));
        TextView labelView=text(label,11,Color.rgb(103,122,148),false);
        labelView.setMaxLines(2);
        c.addView(labelView);
        TextView amountView=text(money(amount),18,Color.rgb(18,45,86),true);
        amountView.setMaxLines(1);
        amountView.setAutoSizeTextTypeUniformWithConfiguration(12,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        c.addView(amountView);
        return c;
    }

    private View budgetCard(String label,long budget,long used) {
        LinearLayout c=card();
        LinearLayout line=row();
        line.addView(text(label,14,Color.rgb(18,45,86),true),new LinearLayout.LayoutParams(0,-2,1));
        line.addView(text(budget<=0?"לא הוגדר":money(budget),13,Color.rgb(45,92,158),true));
        c.addView(line);
        if(budget<=0){c.addView(text("אפשר להגדיר תקציב במסך ההגדרות",11,Color.rgb(103,122,148),false));return c;}
        int pct=(int)Math.min(100,Math.round(used*100.0/budget));
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);bar.setProgress(pct);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(pct>=100?Color.rgb(177,91,103):Color.rgb(53,130,111)));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(222,235,252)));
        c.addView(bar,params(-1,dp(8),0,8,0,3));
        LinearLayout bottom=row();
        bottom.addView(text("נוצלו "+money(used),11,Color.rgb(103,122,148),false),new LinearLayout.LayoutParams(0,-2,1));
        bottom.addView(text(pct+"%",11,pct>=100?Color.rgb(177,91,103):Color.rgb(53,130,111),true));
        c.addView(bottom);
        long remain=budget-used;
        c.addView(text(remain>=0?"נותרו "+money(remain):"חריגה של "+money(-remain),12,remain>=0?Color.rgb(53,130,111):Color.rgb(177,91,103),true));
        return c;
    }

    private void renderTransactions() {
        LinearLayout b=body();
        addText(b,"תנועות",22,Color.rgb(18,45,86),true,0,4);
        addText(b,"כל ההכנסות וההוצאות שלך במקום אחד",12,Color.rgb(103,122,148),false,0,12);
        LinearLayout actions=row();
        actions.addView(actionButton("＋ הוצאה",Color.rgb(177,91,103),()->showTransactionDialog("EXPENSE",null)),new LinearLayout.LayoutParams(0,dp(46),1));
        actions.addView(actionButton("＋ הכנסה",Color.rgb(31,103,210),()->showTransactionDialog("INCOME",null)),new LinearLayout.LayoutParams(0,dp(46),1));
        b.addView(actions,params(-1,-2,0,0,0,12));
        EditText search=edit("חיפוש לפי תיאור, קטגוריה, תאריך או סכום",InputType.TYPE_CLASS_TEXT);
        b.addView(search,params(-1,dp(48),0,0,0,8));
        Spinner filter=spinner(new String[]{"הכל","הכנסות בלבד","הוצאות בלבד"});
        b.addView(filter,params(-1,dp(46),0,0,0,7));
        Spinner period=spinner(new String[]{"כל התקופות","שבועי","חודשי","שנתי"});
        b.addView(period,params(-1,dp(46),0,0,0,10));
        LinearLayout summary=new LinearLayout(this);
        summary.setOrientation(LinearLayout.VERTICAL);
        b.addView(summary,params(-1,-2,0,0,0,8));
        LinearLayout list=new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        b.addView(list);
        Runnable refresh=()->{
            list.removeAllViews();
            summary.removeAllViews();
            String f=filter.getSelectedItemPosition()==1?"INCOME":
                    filter.getSelectedItemPosition()==2?"EXPENSE":"ALL";
            LocalDate[] range=transactionSearchDateRange(period.getSelectedItemPosition());
            String start=range==null?null:range[0].toString();
            String end=range==null?null:range[1].toString();
            List<BudgetDb.TransactionRecord> items=db.transactions(
                    search.getText().toString(),f,start,end);
            long incomeTotal=0,expenseTotal=0;
            for(BudgetDb.TransactionRecord item:items){
                if("INCOME".equals(item.type))incomeTotal+=item.amount;
                else expenseTotal+=item.amount;
            }
            LinearLayout totals=card();
            totals.addView(text("נמצאו "+items.size()+" תנועות",13,Color.rgb(20,48,91),true));
            totals.addView(text("סכום כולל של התוצאות: "+money(incomeTotal+expenseTotal),
                    19,Color.rgb(37,99,235),true));
            totals.addView(text("הכנסות: "+money(incomeTotal)+"  ·  הוצאות: "+
                    money(expenseTotal)+"  ·  מאזן: "+money(incomeTotal-expenseTotal),
                    11,Color.rgb(103,122,148),false));
            if(range!=null)totals.addView(text("טווח: "+DateFormats.display(start)+" – "+
                    DateFormats.display(end),10,Color.rgb(103,122,148),false));
            summary.addView(totals);
            if(items.isEmpty())list.addView(emptyMessage("לא נמצאו תנועות מתאימות."));
            for(BudgetDb.TransactionRecord t:items)
                list.addView(transactionCard(t),params(-1,-2,0,0,0,8));
        };
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){refresh.run();}
            public void afterTextChanged(android.text.Editable e){}
        });
        android.widget.AdapterView.OnItemSelectedListener refreshListener=
                new android.widget.AdapterView.OnItemSelectedListener(){
                    public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){refresh.run();}
                    public void onNothingSelected(android.widget.AdapterView<?> p){}
                };
        filter.setOnItemSelectedListener(refreshListener);
        period.setOnItemSelectedListener(refreshListener);
        refresh.run();
    }

    private LocalDate[] transactionSearchDateRange(int period) {
        LocalDate today=LocalDate.now();
        if(period==0)return null;
        if(period==1){
            LocalDate start=today.with(java.time.temporal.TemporalAdjusters.previousOrSame(
                    java.time.DayOfWeek.MONDAY));
            return new LocalDate[]{start,start.plusDays(6)};
        }
        if(period==2)return BudgetCycle.range(today,budgetCycleStartDay());
        LocalDate start=today.withDayOfYear(1);
        return new LocalDate[]{start,start.withDayOfYear(start.lengthOfYear())};
    }

    private View transactionCard(BudgetDb.TransactionRecord t) {
        LinearLayout c=card();
        c.setOnClickListener(v->showTransactionActions(t));
        LinearLayout line=row();

        line.addView(categoryIconView(t.categoryIcon,48,softCategoryColor(t.categoryId)),
                params(48,48,0,0,0,0));

        LinearLayout details=new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(10),0,0,0);
        details.addView(text(t.categoryName,14,Color.rgb(29,67,119),true));
        String shownDate=DateFormats.display(t.date);
        String description=(t.note==null||t.note.trim().isEmpty())?shownDate:t.note+"  ·  "+shownDate;
        TextView descriptionView=text(description,11,Color.rgb(103,122,148),false);
        descriptionView.setMaxLines(2);
        descriptionView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        details.addView(descriptionView);
        String paymentName=(t.payment==null||t.payment.trim().isEmpty())?"לא צוין":t.payment;
        details.addView(text(paymentSymbol(paymentName)+" "+paymentName,10,Color.rgb(105,120,143),false));
        if(t.recurringId>0){
            BudgetDb.RecurringRule rule=db.recurringRule(t.recurringId);
            String end=rule==null?"לא זמין":displayEndDate(rule.endDate);
            details.addView(text("↻ מחזורי · מסתיים: "+end,10,Color.rgb(37,99,235),true));
        }
        line.addView(details,new LinearLayout.LayoutParams(0,-2,1));

        boolean inc="INCOME".equals(t.type);
        TextView transactionAmount=text((inc?"+":"−")+money(t.amount),15,
                inc?Color.rgb(35,145,112):Color.rgb(190,74,91),true);
        transactionAmount.setMaxLines(1);
        transactionAmount.setAutoSizeTextTypeUniformWithConfiguration(10,15,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        line.addView(transactionAmount);
        c.addView(line);
        return c;
    }

    private void showTransactionActions(BudgetDb.TransactionRecord t) {
        boolean recurring=t.recurringId>0;
        String[] actions=recurring
                ?new String[]{"עריכת תנועה זו בלבד","עריכת תנועה זו וכל התנועות הבאות","מחיקת תנועה"}
                :new String[]{"עריכת תנועה","מחיקת תנועה"};
        new AlertDialog.Builder(this).setTitle(categoryIconLabel(t.categoryIcon)+" "+t.categoryName)
            .setItems(actions,(d,w)->{
                if(w==0)showTransactionDialog(t.type,t,false);
                else if(recurring&&w==1)showTransactionDialog(t.type,t,true);
                else if(recurring) {
                    new AlertDialog.Builder(this).setTitle("מחיקת תנועה מחזורית")
                            .setMessage("התנועה נוצרה מהוראה מחזורית. האם למחוק גם את ההוראה מההגדרות ואת כל התנועות שכבר נוצרו ממנה, או למחוק רק את התנועה הזאת?")
                            .setNegativeButton("ביטול",null)
                            .setNeutralButton("רק תנועה זו",(x,y)->{
                                db.deleteTransaction(t.id);
                                toast("התנועה נמחקה; ההוראה המחזורית נשארה פעילה");
                                render();
                            })
                            .setPositiveButton("מחיקת ההוראה וכל התנועות",(x,y)->{
                                db.deleteRecurringAndTransactions(t.recurringId);
                                toast("ההוראה המחזורית וכל התנועות שנוצרו ממנה נמחקו");
                                render();
                            }).show();
                } else new AlertDialog.Builder(this).setTitle("מחיקת תנועה")
                    .setMessage("למחוק את התנועה של "+money(t.amount)+"? לא ניתן לבטל את המחיקה.")
                    .setNegativeButton("ביטול",null).setPositiveButton("מחיקה",(x,y)->{db.deleteTransaction(t.id);toast("התנועה נמחקה");render();}).show();
            }).show();
    }

    private void showTransactionDialog(String type,BudgetDb.TransactionRecord existing) {
        showTransactionDialog(type,existing,false);
    }

    private void showTransactionDialog(String type,BudgetDb.TransactionRecord existing,boolean applyToFuture) {
        List<BudgetDb.Category> cats=db.categories(type);
        if(cats.isEmpty()){toast("אין קטגוריות לסוג זה. הוסף קטגוריה בהגדרות.");return;}
        LinearLayout form=formBox();
        EditText amount=edit("סכום בשקלים",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amount.setTextDirection(View.TEXT_DIRECTION_LTR);
        amount.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
        EditText note=edit("תיאור / הערות (לא חובה)",InputType.TYPE_CLASS_TEXT);
        EditText date=edit("תאריך DD/MM/YY או DD/MM (השנה הנוכחית)",InputType.TYPE_CLASS_TEXT);
        date.setText(DateFormats.display(LocalDate.now().toString()));date.setTextDirection(View.TEXT_DIRECTION_LTR);
        Spinner cat=spinner(cats.toArray(new BudgetDb.Category[0]));
        if(existing==null){
            String preferredCategory="EXPENSE".equals(type)?"מזון וקניות":"הכנסה נוספת";
            for(int i=0;i<cats.size();i++){
                if(preferredCategory.equals(cats.get(i).name)){cat.setSelection(i);break;}
            }
        }
        Spinner payment=spinner(paymentOptions);
        if(existing==null) payment.setSelection("EXPENSE".equals(type)?1:0);
        form.addView(fieldLabel("סכום"));form.addView(amount);
        form.addView(fieldLabel("קטגוריה"));form.addView(cat);
        form.addView(fieldLabel("תיאור"));form.addView(note);
        form.addView(fieldLabel("תאריך"));form.addView(date);
        form.addView(fieldLabel("אמצעי תשלום"));form.addView(payment);

        CheckBox recurringCheck=null;
        Spinner repeatFrequency=null;
        RecurrenceEndControls endControls=null;
        if(existing==null||existing.recurringId==0) {
            recurringCheck=new CheckBox(this);
            recurringCheck.setText("הפוך את התנועה הזו למחזורית");
            recurringCheck.setTextSize(13);
            recurringCheck.setTextColor(Color.rgb(29,67,119));
            recurringCheck.setButtonTintList(android.content.res.ColorStateList.valueOf(Color.rgb(31,103,210)));
            form.addView(recurringCheck,params(-1,-2,0,dp(8),0,0));
            LinearLayout recurrenceOptions=new LinearLayout(this);
            recurrenceOptions.setOrientation(LinearLayout.VERTICAL);
            recurrenceOptions.setVisibility(View.GONE);
            recurrenceOptions.setPadding(dp(8),dp(4),dp(8),dp(4));
            repeatFrequency=spinner(frequencyLabels);
            recurrenceOptions.addView(fieldLabel("תדירות"));
            recurrenceOptions.addView(repeatFrequency);
            endControls=addRecurringEndControls(recurrenceOptions,date);
            form.addView(recurrenceOptions);
            CheckBox toggle=recurringCheck;
            toggle.setOnCheckedChangeListener((button,checked)->
                    recurrenceOptions.setVisibility(checked?View.VISIBLE:View.GONE));
        } else {
            String scopeMessage=applyToFuture
                    ?"↻ השינוי יחול על תנועה זו ועל כל החיובים הבאים של ההוראה המחזורית."
                    :"↻ השינוי יחול רק על התנועה הזו. ההוראה והחיובים הבאים לא ישתנו.";
            TextView notice=text(scopeMessage,11,Color.rgb(37,99,235),true);
            form.addView(notice,params(-1,-2,0,dp(8),0,0));
        }

        if(existing!=null) {
            amount.setText(String.format(Locale.US,"%.2f",existing.amount/100.0));
            note.setText(existing.note==null?"":existing.note);
            date.setText(DateFormats.display(existing.date));
            for(int i=0;i<cats.size();i++)if(cats.get(i).id==existing.categoryId){cat.setSelection(i);break;}
            for(int i=0;i<paymentOptions.length;i++)if(paymentOptions[i].equals(existing.payment)){payment.setSelection(i);break;}
        }
        CheckBox recurringToggle=recurringCheck;
        Spinner frequencyChoice=repeatFrequency;
        RecurrenceEndControls selectedEndControls=endControls;
        showFormDialog(existing==null?("הוספת "+("INCOME".equals(type)?"הכנסה":"הוצאה")):"עריכת תנועה",
                form,existing==null?"שמירה":"עדכון",()->{
            long value=parseMoney(amount.getText().toString());
            String dt=DateFormats.toIso(date.getText().toString().trim());
            if(value<=0){amount.setError("הזן סכום תקין");return false;}
            if(dt==null){date.setError("הזן תאריך תקין בפורמט DD/MM או DD/MM/YY");return false;}
            BudgetDb.Category selected=(BudgetDb.Category)cat.getSelectedItem();
            if(selected==null){toast("בחר קטגוריה");return false;}
            String description=note.getText().toString().trim();
            String pay=String.valueOf(payment.getSelectedItem());
            boolean makeRecurring=recurringToggle!=null&&recurringToggle.isChecked();
            if(existing!=null&&existing.recurringId>0&&applyToFuture) {
                BudgetDb.RecurringRule rule=db.recurringRule(existing.recurringId);
                if(rule==null){toast("ההוראה המחזורית כבר אינה קיימת");return false;}
                db.updateRecurringFromTransaction(existing.recurringId,existing.id,type,value,selected,
                        description,dt,pay,rule.frequency,rule.endDate);
                db.processRecurring();
            } else if(makeRecurring) {
                String frequency=frequencyCodes[frequencyChoice.getSelectedItemPosition()];
                LocalDate next=nextOccurrence(LocalDate.parse(dt),frequency);
                String endDate=resolveRecurringEndDate(selectedEndControls,dt,next);
                if(endDate==null)return false;
                if(existing==null)db.addTransactionWithRecurring(type,value,selected,description,dt,pay,frequency,endDate);
                else db.updateTransactionWithRecurring(existing.id,type,value,selected,description,dt,pay,frequency,endDate);
                db.processRecurring();
            } else if(existing==null)db.addTransaction(type,value,selected,description,dt,pay);
            else db.updateTransaction(existing.id,type,value,selected,description,dt,pay);
            toast(existing!=null&&existing.recurringId>0&&applyToFuture
                    ?"התנועה והחיובים הבאים עודכנו"
                    :makeRecurring?"התנועה נשמרה כהוראה מחזורית"
                    :(existing==null?"התנועה נשמרה":"התנועה עודכנה"));
            render();
            return true;
        });
    }

    private class RecurrenceEndControls {
        Spinner mode;
        EditText endDate;
        EditText months;
        TextView endDateLabel;
        TextView monthsLabel;
        TextView preview;
    }

    private RecurrenceEndControls addRecurringEndControls(LinearLayout form,EditText anchorDate) {
        RecurrenceEndControls controls=new RecurrenceEndControls();
        controls.mode=spinner(new String[]{"ללא תאריך סיום","בחירת תאריך סיום","משך בחודשים"});
        controls.endDate=edit("תאריך סיום DD/MM/YY או DD/MM",InputType.TYPE_CLASS_TEXT);
        controls.endDate.setTextDirection(View.TEXT_DIRECTION_LTR);
        controls.months=edit("מספר חודשים (למשל 2)",InputType.TYPE_CLASS_NUMBER);
        controls.months.setTextDirection(View.TEXT_DIRECTION_LTR);
        controls.endDateLabel=fieldLabel("תאריך סיום");
        controls.monthsLabel=fieldLabel("משך בחודשים");
        controls.preview=text("",11,Color.rgb(31,103,210),true);
        form.addView(fieldLabel("אופן סיום ההוראה"));
        form.addView(controls.mode);
        form.addView(controls.endDateLabel);
        form.addView(controls.endDate);
        form.addView(controls.monthsLabel);
        form.addView(controls.months);
        form.addView(controls.preview);
        controls.endDateLabel.setVisibility(View.GONE);
        controls.endDate.setVisibility(View.GONE);
        controls.monthsLabel.setVisibility(View.GONE);
        controls.months.setVisibility(View.GONE);
        controls.preview.setVisibility(View.GONE);
        controls.mode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long id){
                controls.endDateLabel.setVisibility(position==1?View.VISIBLE:View.GONE);
                controls.endDate.setVisibility(position==1?View.VISIBLE:View.GONE);
                controls.monthsLabel.setVisibility(position==2?View.VISIBLE:View.GONE);
                controls.months.setVisibility(position==2?View.VISIBLE:View.GONE);
                controls.preview.setVisibility(position==2?View.VISIBLE:View.GONE);
                refreshDurationPreview(controls,anchorDate);
            }
            public void onNothingSelected(android.widget.AdapterView<?> p){}
        });
        android.text.TextWatcher previewWatcher=new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int count,int after){}
            public void onTextChanged(CharSequence s,int st,int before,int count){refreshDurationPreview(controls,anchorDate);}
            public void afterTextChanged(android.text.Editable e){}
        };
        controls.months.addTextChangedListener(previewWatcher);
        anchorDate.addTextChangedListener(previewWatcher);
        return controls;
    }

    private void refreshDurationPreview(RecurrenceEndControls controls,EditText anchorDate) {
        if(controls==null||controls.mode.getSelectedItemPosition()!=2)return;
        try {
            int months=Integer.parseInt(controls.months.getText().toString().trim());
            if(months<1||months>600){controls.preview.setText("יש להזין משך בין חודש אחד ל־600 חודשים");return;}
            String startIso=DateFormats.toIso(anchorDate.getText().toString().trim());
            if(startIso==null)throw new IllegalArgumentException("invalid anchor date");
            LocalDate calculated=LocalDate.parse(startIso).plusMonths(months);
            controls.preview.setText("תאריך הסיום המחושב: "+DateFormats.display(calculated.toString()));
        } catch(Exception e) {
            controls.preview.setText("הזן תאריך ראשון ומספר חודשים כדי לחשב תאריך סיום");
        }
    }

    private String resolveRecurringEndDate(RecurrenceEndControls controls,String anchorDate,LocalDate firstDue) {
        if(controls==null)return "";
        int mode=controls.mode.getSelectedItemPosition();
        if(mode==0)return "";
        if(mode==1){
            String value=DateFormats.toIso(controls.endDate.getText().toString().trim());
            if(value==null){controls.endDate.setError("הזן תאריך סיום בפורמט DD/MM/YY");return null;}
            if(LocalDate.parse(value).isBefore(firstDue)){controls.endDate.setError("תאריך הסיום חייב להיות ביום החיוב הראשון או אחריו");return null;}
            return value;
        }
        String raw=controls.months.getText().toString().trim();
        int months;
        try{months=Integer.parseInt(raw);}catch(Exception e){controls.months.setError("הזן מספר חודשים");return null;}
        if(months<1||months>600){controls.months.setError("אפשר להגדיר בין חודש אחד ל־600 חודשים");return null;}
        LocalDate calculated;
        try{
            String anchorIso=DateFormats.toIso(anchorDate);
            if(anchorIso==null)throw new IllegalArgumentException("invalid anchor date");
            calculated=LocalDate.parse(anchorIso).plusMonths(months);
        }catch(Exception e){controls.months.setError("תאריך ההתחלה אינו תקין");return null;}
        if(calculated.isBefore(firstDue)){controls.months.setError("משך ההוראה קצר מדי לתדירות שנבחרה");return null;}
        return calculated.toString();
    }

    private void showFormDialog(String title,LinearLayout form,String saveLabel,FormSaveAction saveAction) {
        Dialog dialog=new Dialog(this);
        LinearLayout shell=new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        shell.setBackground(rounded(Color.WHITE,20));
        int compact = screenWidthDp() < 360 ? 1 : 0;
        shell.setPadding(dp(compact==1?7:10),dp(8),dp(compact==1?7:10),dp(8));
        TextView heading=text(title,compact==1?18:20,Color.rgb(18,45,86),true);
        heading.setPadding(dp(8),dp(7),dp(8),dp(7));
        shell.addView(heading,new LinearLayout.LayoutParams(-1,-2));
        View separator=new View(this);
        separator.setBackgroundColor(Color.rgb(215,229,248));
        shell.addView(separator,new LinearLayout.LayoutParams(-1,dp(1)));

        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setSmoothScrollingEnabled(true);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        scroll.addView(form,new ScrollView.LayoutParams(-1,-2));
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout actions=row();
        TextView cancel=(TextView)actionButton("ביטול",Color.rgb(103,122,148),dialog::dismiss);
        TextView save=(TextView)actionButton(saveLabel,Color.rgb(31,103,210),()->{
            if(saveAction.save())dialog.dismiss();
        });
        actions.addView(cancel,new LinearLayout.LayoutParams(0,dp(compact==1?44:48),1));
        actions.addView(save,new LinearLayout.LayoutParams(0,dp(compact==1?44:48),1));
        shell.addView(actions,new LinearLayout.LayoutParams(-1,dp(compact==1?50:56)));

        dialog.setContentView(shell);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
        Window window=dialog.getWindow();
        if(window!=null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams attributes=window.getAttributes();
            attributes.dimAmount=0.48f;
            window.setAttributes(attributes);
            int margin=screenWidthDp()<360?16:24;
            int available=getResources().getDisplayMetrics().widthPixels-dp(margin);
            window.setLayout(Math.min(dp(screenWidthDp()<360?480:560),available),ViewGroup.LayoutParams.MATCH_PARENT);
            window.setGravity(getResources().getConfiguration().screenHeightDp<680?Gravity.BOTTOM:Gravity.CENTER);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }

        form.getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus,newFocus)->{
            if(newFocus==null||!isDescendantOf(newFocus,form))return;
            scroll.post(()->scrollFocusedField(scroll,newFocus));
        });
        scroll.addOnLayoutChangeListener((v,left,top,right,bottom,oldLeft,oldTop,oldRight,oldBottom)->{
            View focused=getCurrentFocus();
            if(focused!=null&&isDescendantOf(focused,form))scroll.post(()->scrollFocusedField(scroll,focused));
        });
    }

    private boolean isDescendantOf(View child,ViewGroup parent) {
        View current=child;
        while(current!=null) {
            if(current==parent)return true;
            android.view.ViewParent p=current.getParent();
            current=p instanceof View?(View)p:null;
        }
        return false;
    }

    private void scrollFocusedField(ScrollView scroll,View focused) {
        if(!focused.isShown()||scroll.getHeight()<=0)return;
        android.graphics.Rect rect=new android.graphics.Rect();
        focused.getDrawingRect(rect);
        scroll.offsetDescendantRectToMyCoords(focused,rect);
        int top=scroll.getScrollY()+dp(12);
        int bottom=scroll.getScrollY()+scroll.getHeight()-dp(18);
        if(rect.bottom>bottom)scroll.smoothScrollTo(0,rect.bottom-scroll.getHeight()+dp(30));
        else if(rect.top<top)scroll.smoothScrollTo(0,Math.max(0,rect.top-dp(20)));
    }

    private LocalDate nextOccurrence(LocalDate date,String frequency) {
        switch(frequency){
            case "DAILY": return date.plusDays(1);
            case "WEEKLY": return date.plusWeeks(1);
            case "BIMONTHLY": return date.plusMonths(2);
            case "YEARLY": return date.plusYears(1);
            default: return date.plusMonths(1);
        }
    }

    private void renderStatistics() {
        LinearLayout b=body();
        LocalDate today=LocalDate.now();
        addText(b,"סטטיסטיקה",22,Color.rgb(20,48,91),true,0,3);
        addText(b,"בחר תקופה כדי לראות את הסיכום והקטגוריות",12,Color.rgb(103,122,148),false,0,10);

        String[] periodLabels={"יום","שבוע","חודש","שנה"};
        LinearLayout tabs=row();
        for(int i=0;i<periodLabels.length;i++){
            final int selected=i;
            TextView tab=text(periodLabels[i],13,statisticsPeriod==i?Color.WHITE:Color.rgb(45,92,158),true);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(7),dp(10),dp(7),dp(10));
            tab.setBackground(rounded(statisticsPeriod==i?Color.rgb(37,99,235):Color.WHITE,13));
            tab.setOnClickListener(v->{statisticsPeriod=selected;render();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);
            if(i>0)lp.setMargins(dp(4),0,0,0);
            tabs.addView(tab,lp);
        }
        b.addView(tabs,params(-1,-2,0,0,0,12));

        LocalDate[] selectedRange=statisticsDateRange(statisticsPeriod);
        LocalDate periodStart=selectedRange[0],periodEnd=selectedRange[1];
        addText(b,periodLabels[statisticsPeriod]+" · "+DateFormats.display(periodStart.toString())+
                " – "+DateFormats.display(periodEnd.toString()),13,Color.rgb(45,92,158),true,0,8);
        if(statisticsPeriod==StatisticsPeriods.MONTH && budgetCycleStartDay()!=1) {
            addText(b,"החודש מחושב לפי מחזור התקציב שמתחיל ביום "+
                    budgetCycleStartDay()+" בכל חודש.",10,Color.rgb(103,122,148),false,0,8);
        }

        long periodIncome=db.sumIncludingRecurringForecast("INCOME",periodStart.toString(),periodEnd.toString());
        long periodExpense=db.sumIncludingRecurringForecast("EXPENSE",periodStart.toString(),periodEnd.toString());
        View incomeSummary=summaryCard("הכנסות",periodIncome,"↗",Color.rgb(35,145,112));
        View expenseSummary=summaryCard("הוצאות",periodExpense,"↘",Color.rgb(190,74,91));
        incomeSummary.setOnClickListener(v->showAggregateDetails("INCOME"));
        expenseSummary.setOnClickListener(v->showAggregateDetails("EXPENSE"));
        addSummaryPair(b,incomeSummary,expenseSummary,8);
        long net=periodIncome-periodExpense;
        View netSummary=infoCard("מאזן התקופה הנבחרת · "+periodLabels[statisticsPeriod],money(net),
                net>=0?Color.rgb(35,145,112):Color.rgb(190,74,91));
        netSummary.setOnClickListener(v->showAggregateDetails("ALL"));
        b.addView(netSummary,params(-1,-2,0,0,0,5));
        addText(b,"זהו ההפרש בין ההכנסות להוצאות בתקופה שבחרת בלבד. הוא כולל הוראות מחזוריות צפויות, ואינו כולל יתרת פתיחה או תקופות קודמות.",
                10,Color.rgb(103,122,148),false,0,10);
        long overallBalance=db.balance();
        View overallBalanceCard=infoCard("יתרה כוללת · זהה למסך הראשי · לחיצה לפירוט",money(overallBalance),
                overallBalance>=0?Color.rgb(35,145,112):Color.rgb(190,74,91));
        overallBalanceCard.setOnClickListener(v->showAggregateDetailsForPeriod("ALL",StatisticsPeriods.ALL));
        b.addView(overallBalanceCard,params(-1,-2,0,0,0,12));

        List<BudgetDb.CategoryTotal> expenseCategories=db.categoryTotalsIncludingRecurringForecast(
                periodStart.toString(),periodEnd.toString(),"EXPENSE");
        List<BudgetDb.CategoryTotal> incomeCategories=db.categoryTotalsIncludingRecurringForecast(
                periodStart.toString(),periodEnd.toString(),"INCOME");
        addText(b,"חלוקת הוצאות לפי קטגוריה · "+periodLabels[statisticsPeriod],
                16,Color.rgb(20,48,91),true,0,6);
        addDonutSection(b,expenseCategories,StatisticsPeriods.periodCaption(statisticsPeriod));

        addText(b,"הוצאות לפי אמצעי תשלום",15,Color.rgb(20,48,91),true,0,4);
        addPaymentBreakdown(b,db.paymentTotals(periodStart.toString(),periodEnd.toString(),"EXPENSE"));

        addText(b,"פירוט הוצאות לפי קטגוריה",16,Color.rgb(20,48,91),true,0,7);
        addBreakdown(b,expenseCategories,"EXPENSE");
        addText(b,"פירוט הכנסות לפי קטגוריה",16,Color.rgb(20,48,91),true,0,7);
        addBreakdown(b,incomeCategories,"INCOME");
        addText(b,"לחץ על כל קטגוריה או אמצעי תשלום כדי לראות תנועות ולערוך או למחוק אותן.",
                10,Color.rgb(103,122,148),false,0,12);

        LocalDate[] comparisonCurrent=StatisticsPeriods.range(today,statisticsPeriod,budgetCycleStartDay());
        LocalDate[] comparisonPrevious=StatisticsPeriods.previousRange(today,statisticsPeriod,budgetCycleStartDay());
        LocalDate currentStart=comparisonCurrent[0],currentEnd=comparisonCurrent[1];
        LocalDate previousStart=comparisonPrevious[0],previousEnd=comparisonPrevious[1];
        List<BudgetDb.CategoryTotal> currentExpenses=db.categoryTotalsIncludingRecurringForecast(
                currentStart.toString(),currentEnd.toString(),"EXPENSE");
        List<BudgetDb.CategoryTotal> previousExpenses=db.categoryTotalsIncludingRecurringForecast(
                previousStart.toString(),previousEnd.toString(),"EXPENSE");
        List<BudgetDb.CategoryTotal> currentIncomes=db.categoryTotalsIncludingRecurringForecast(
                currentStart.toString(),currentEnd.toString(),"INCOME");
        List<BudgetDb.CategoryTotal> previousIncomes=db.categoryTotalsIncludingRecurringForecast(
                previousStart.toString(),previousEnd.toString(),"INCOME");

        addText(b,StatisticsPeriods.comparisonTitle(statisticsPeriod),18,Color.rgb(20,48,91),true,0,4);
        addText(b,periodLabels[statisticsPeriod]+": "+DateFormats.display(currentStart.toString())+
                " – "+DateFormats.display(currentEnd.toString())+" לעומת "+
                DateFormats.display(previousStart.toString())+" – "+DateFormats.display(previousEnd.toString()),
                11,Color.rgb(103,122,148),false,0,10);
        addText(b,"הוצאות לפי קטגוריה",15,Color.rgb(20,48,91),true,0,6);
        addPeriodCategoryComparison(b,currentExpenses,previousExpenses,"EXPENSE",statisticsPeriod);
        addText(b,"הכנסות לפי קטגוריה",15,Color.rgb(20,48,91),true,0,10);
        addPeriodCategoryComparison(b,currentIncomes,previousIncomes,"INCOME",statisticsPeriod);
    }

    private LocalDate[] statisticsDateRange(int period) {
        return StatisticsPeriods.range(LocalDate.now(),period,budgetCycleStartDay(),
                LocalDate.parse(db.dataStartDate()));
    }

    private void addPaymentBreakdown(LinearLayout parent,List<BudgetDb.PaymentTotal> totals) {
        if(totals.isEmpty()){
            parent.addView(emptyMessage("עדיין אין הוצאות מתועדות בתקופה הנוכחית."));
            return;
        }
        long total=0;
        for(BudgetDb.PaymentTotal item:totals) total+=item.total;
        LinearLayout container=card();
        for(int i=0;i<totals.size();i++){
            BudgetDb.PaymentTotal item=totals.get(i);
            LinearLayout line=row();
            TextView symbol=text(paymentSymbol(item.method),20,Color.rgb(37,99,235),false);
            symbol.setGravity(Gravity.CENTER);
            symbol.setBackground(rounded(Color.rgb(239,245,255),12));
            line.addView(symbol,params(40,40,0,0,0,0));
            TextView name=text(item.method,13,Color.rgb(29,67,119),true);
            name.setPadding(dp(9),0,0,0);
            line.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            line.addView(text(money(item.total),13,Color.rgb(20,48,91),true));
            line.addView(text("›",18,Color.rgb(103,122,148),true),params(20,-2,4,0,0,0));
            line.setOnClickListener(v->showPaymentDetails(item.method));
            line.setBackground(rounded(Color.rgb(250,252,255),10));
            container.addView(line);
            int percent=total<=0?0:(int)Math.round(item.total*100.0/total);
            ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);bar.setProgress(percent);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(CategoryColorPalette.colorForIndex(i+2)));
            bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(232,238,247)));
            container.addView(bar,params(-1,7,0,8,0,3));
            TextView share=text(percent+"% מההוצאות",10,Color.rgb(103,122,148),false);
            share.setGravity(Gravity.LEFT);
            container.addView(share,params(-1,-2,0,0,0,10));
        }
        parent.addView(container,params(-1,-2,0,0,0,12));
    }

    private String paymentSymbol(String method) {
        if("כרטיס אשראי".equals(method)) return "💳";
        if("מזומן".equals(method)) return "💵";
        if("העברה בנקאית".equals(method)) return "🏦";
        if("הוראת קבע".equals(method)) return "🔁";
        if("לא צוין".equals(method)) return "❔";
        return "💰";
    }

    private int softCategoryColor(long categoryId) {
        int index=categoryId>0?(int)((categoryId-1)%250):0;
        int color=CategoryColorPalette.colorForIndex(index);
        return Color.rgb((Color.red(color)+255*4)/5,
                (Color.green(color)+255*4)/5,(Color.blue(color)+255*4)/5);
    }

    private int donutColor(int index) {
        return CategoryColorPalette.colorForIndex(index);
    }

    private void addDonutSection(LinearLayout parent,List<BudgetDb.CategoryTotal> totals,
                                 String periodCaption) {
        if(totals.isEmpty()) {
            parent.addView(emptyMessage("אין הוצאות להצגה בתקופה זו."));
            return;
        }
        long total=0;
        for(BudgetDb.CategoryTotal item:totals) total+=item.total;
        LinearLayout c=card();
        c.addView(new DonutChartView(this,totals,total,periodCaption),
                params(-1,screenWidthDp()<360?190:214,0,0,0,8));
        for(int i=0;i<totals.size();i++) {
            BudgetDb.CategoryTotal item=totals.get(i);
            LinearLayout line=row();
            View dot=new View(this);
            GradientDrawable marker=new GradientDrawable();
            marker.setShape(GradientDrawable.OVAL);
            marker.setColor(donutColor(i));
            dot.setBackground(marker);
            line.addView(dot,params(11,11,0,0,0,0));
            LinearLayout categoryLabel=row();
            categoryLabel.addView(categoryIconView(item.icon,28,softCategoryColor(item.categoryId)),
                    params(28,28,0,0,0,0));
            TextView categoryName=text(item.name,12,Color.rgb(29,67,119),true);
            categoryName.setMaxLines(1);
            categoryName.setEllipsize(android.text.TextUtils.TruncateAt.END);
            categoryLabel.addView(categoryName,new LinearLayout.LayoutParams(0,-2,1));
            line.addView(categoryLabel,new LinearLayout.LayoutParams(0,-2,1));
            double pct=total<=0?0:(item.total*100.0/total);
            TextView categoryValue=text(String.format(Locale.US,"%.1f%%",pct)+" · "+money(item.total),
                    11,Color.rgb(45,92,158),true);
            categoryValue.setMaxLines(1);
            categoryValue.setAutoSizeTextTypeUniformWithConfiguration(
                    9,11,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            line.addView(categoryValue);
            line.setOnClickListener(v->showCategoryDetails(item,"EXPENSE"));
            line.setBackground(rounded(Color.rgb(250,252,255),10));
            c.addView(line,params(-1,-2,0,6,0,0));
        }
        parent.addView(c,params(-1,-2,0,0,0,12));
    }

    private static class CategoryComparison {
        long categoryId;
        String name,icon;
        long current,previous;
        CategoryComparison(long id,String name,String icon){
            this.categoryId=id;this.name=name;this.icon=icon;
        }
    }

    private List<CategoryComparison> mergeCategoryComparisons(
            List<BudgetDb.CategoryTotal> current,
            List<BudgetDb.CategoryTotal> previous,
            String type) {
        Map<String,CategoryComparison> merged=new LinkedHashMap<>();
        for(BudgetDb.Category category:db.categories(type)){
            String key=CategoryIdentity.key(category.id,category.name,category.icon);
            merged.put(key,new CategoryComparison(category.id,category.name,category.icon));
        }
        for(BudgetDb.CategoryTotal item:previous){
            String key=CategoryIdentity.key(item.categoryId,item.name,item.icon);
            CategoryComparison value=merged.get(key);
            if(value==null){
                value=new CategoryComparison(item.categoryId,item.name,item.icon);
                merged.put(key,value);
            }
            value.previous=item.total;
        }
        for(BudgetDb.CategoryTotal item:current){
            String key=CategoryIdentity.key(item.categoryId,item.name,item.icon);
            CategoryComparison value=merged.get(key);
            if(value==null){
                value=new CategoryComparison(item.categoryId,item.name,item.icon);
                merged.put(key,value);
            }
            value.current=item.total;
        }
        List<CategoryComparison> result=new ArrayList<>(merged.values());
        result.sort((a,b)->{
            int byCurrent=Long.compare(b.current,a.current);
            return byCurrent!=0?byCurrent:Long.compare(b.previous,a.previous);
        });
        return result;
    }

    private void addPeriodCategoryComparison(LinearLayout parent,
            List<BudgetDb.CategoryTotal> current,
            List<BudgetDb.CategoryTotal> previous,
            String type,int period) {
        List<CategoryComparison> items=mergeCategoryComparisons(current,previous,type);
        if(items.isEmpty()) {
            parent.addView(emptyMessage("אין קטגוריות להצגה."));
            return;
        }
        LinearLayout container=card();
        boolean income="INCOME".equals(type);
        for(int i=0;i<items.size();i++) {
            CategoryComparison item=items.get(i);
            LinearLayout entry=new LinearLayout(this);
            entry.setOrientation(LinearLayout.VERTICAL);
            LinearLayout titleLine=row();
            TextView name=text(item.name,13,Color.rgb(29,67,119),true);
            titleLine.addView(categoryIconView(item.icon,30,softCategoryColor(item.categoryId)),
                    params(30,30,0,0,0,5));
            name.setMaxLines(1);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            titleLine.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            TextView currentAmount=text(money(item.current),14,Color.rgb(18,45,86),true);
            currentAmount.setMaxLines(1);
            titleLine.addView(currentAmount);
            entry.addView(titleLine);

            LinearLayout details=row();
            TextView previousAmount=text("בתקופה הקודמת: "+money(item.previous),11,Color.rgb(103,122,148),false);
            details.addView(previousAmount,new LinearLayout.LayoutParams(0,-2,1));
            long difference=item.current-item.previous;
            int changeColor=Color.rgb(103,122,148);
            String changeText;
            if(item.previous==0 && item.current==0) {
                changeText="ללא פעילות בשני המחזורים";
            } else if(item.previous==0) {
                changeText="חדש במחזור הנוכחי";
                changeColor=income?Color.rgb(53,130,111):Color.rgb(177,91,103);
            } else {
                double percent=difference*100.0/item.previous;
                String direction=difference>0?"עלייה":difference<0?"ירידה":"ללא שינוי";
                changeText=difference==0?"ללא שינוי (0%)":
                        direction+" "+money(Math.abs(difference))+" ("+
                        String.format(Locale.US,"%+.1f%%",percent)+")";
                if(difference>0)changeColor=income?Color.rgb(53,130,111):Color.rgb(177,91,103);
                else if(difference<0)changeColor=income?Color.rgb(177,91,103):Color.rgb(53,130,111);
            }
            TextView change=text(changeText,11,changeColor,true);
            change.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
            change.setMaxLines(2);
            details.addView(change);
            entry.addView(details,params(-1,-2,0,3,0,0));
            entry.setOnClickListener(v->showCategoryDetailsForPeriod(
                    new BudgetDb.CategoryTotal(item.categoryId,item.name,item.icon,item.current),type,period));
            entry.setBackground(rounded(Color.rgb(250,252,255),10));
            container.addView(entry,params(-1,-2,0,4,0,4));
            if(i<items.size()-1)addDivider(container);
        }
        parent.addView(container,params(-1,-2,0,0,0,10));
    }

    private void addBreakdown(LinearLayout parent,List<BudgetDb.CategoryTotal> totals,String type) {
        if(totals.isEmpty()){parent.addView(emptyMessage("אין נתונים להצגה בתקופה זו."));return;}
        long max=1;for(BudgetDb.CategoryTotal t:totals)max=Math.max(max,t.total);
        LinearLayout c=card();
        for(BudgetDb.CategoryTotal t:totals){
            LinearLayout line=row();
            line.addView(categoryIconView(t.icon,30,softCategoryColor(t.categoryId)),
                    params(30,30,0,0,0,5));
            line.addView(text(t.name,13,Color.rgb(29,67,119),true),
                    new LinearLayout.LayoutParams(0,-2,1));
            line.addView(text(money(t.total),12,Color.rgb(45,92,158),true));
            line.addView(text("›",20,Color.rgb(103,122,148),true),params(20,-2,5,0,0,0));
            line.setPadding(dp(3),dp(6),dp(3),dp(6));
            line.setOnClickListener(v->showCategoryDetails(t,type));
            c.addView(line);
            ProgressBar p=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            p.setMax(100);p.setProgress((int)(t.total*100/max));
            p.setProgressTintList(android.content.res.ColorStateList.valueOf("INCOME".equals(type)?Color.rgb(53,130,111):Color.rgb(90,146,219)));
            p.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(215,229,248)));
            c.addView(p,params(-1,6,0,5,0,8));
        }
        parent.addView(c);
    }

    private void showCategoryDetails(BudgetDb.CategoryTotal category,String type) {
        showCategoryDetailsForPeriod(category,type,statisticsPeriod);
    }

    private void showCategoryDetailsForPeriod(BudgetDb.CategoryTotal category,String type,int period) {
        detailPaymentMethod=null;
        detailAggregateTypeMode=false;
        categoryDetailId=category.categoryId;
        categoryDetailName=category.name;
        categoryDetailIcon=category.icon==null?"📦":category.icon;
        categoryDetailType=type;
        categoryDetailPeriod=period;
        categoryTransactionsOpen=true;
        render();
    }

    private void showPaymentDetails(String paymentMethod) {
        detailPaymentMethod=paymentMethod;
        detailAggregateTypeMode=false;
        categoryDetailId=-1;
        categoryDetailName=paymentMethod;
        categoryDetailIcon=paymentSymbol(paymentMethod);
        categoryDetailType="EXPENSE";
        categoryDetailPeriod=statisticsPeriod;
        categoryTransactionsOpen=true;
        render();
    }

    private void showAggregateDetails(String type) {
        showAggregateDetailsForPeriod(type,statisticsPeriod);
    }

    private void showAggregateDetailsForPeriod(String type,int period) {
        detailPaymentMethod=null;
        detailAggregateTypeMode=true;
        categoryDetailId=-1;
        categoryDetailType=type;
        categoryDetailName="INCOME".equals(type)?"כל ההכנסות":
                "EXPENSE".equals(type)?"כל ההוצאות":"כל התנועות";
        categoryDetailIcon="📄";
        categoryDetailPeriod=period;
        categoryTransactionsOpen=true;
        render();
    }

    private void renderCategoryTransactionsPage() {
        LinearLayout b=body();
        LinearLayout heading=row();
        TextView back=text("‹ חזרה",12,Color.rgb(37,99,235),true);
        back.setGravity(Gravity.CENTER);
        back.setPadding(dp(12),dp(8),dp(12),dp(8));
        back.setBackground(rounded(Color.rgb(232,241,255),12));
        back.setOnClickListener(v->{categoryTransactionsOpen=false;detailPaymentMethod=null;detailAggregateTypeMode=false;render();});
        heading.addView(back,params(-2,dp(40),0,0,0,0));
        int headingColor=(detailPaymentMethod!=null||detailAggregateTypeMode)?
                Color.rgb(239,245,255):softCategoryColor(categoryDetailId);
        heading.addView(categoryIconView(categoryDetailIcon,36,headingColor),
                params(36,36,0,0,0,6));
        TextView title=text(categoryDetailName,19,Color.rgb(18,45,86),true);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        heading.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        b.addView(heading,params(-1,-2,0,0,0,7));
        String detailSubtitle=detailPaymentMethod!=null?"פירוט התנועות לפי אמצעי תשלום":
                detailAggregateTypeMode?"פירוט כל התנועות בסוג שנבחר":"פירוט התנועות בקטגוריה";
        addText(b,detailSubtitle,11,Color.rgb(103,122,148),false,0,10);

        LinearLayout tabs=row();
        String[] labels={"יום","שבוע","חודש","שנה","הכול"};
        TextView[] tabViews=new TextView[5];
        for(int i=0;i<labels.length;i++){
            final int index=i;
            TextView tab=text(labels[i],12,Color.rgb(45,92,158),true);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(6),dp(9),dp(6),dp(9));
            tab.setOnClickListener(v->{categoryDetailPeriod=index;render();});
            tabViews[i]=tab;
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(42),1);
            if(i>0)lp.setMargins(dp(5),0,0,0);
            tabs.addView(tab,lp);
        }
        b.addView(tabs,params(-1,-2,0,0,0,9));
        for(int i=0;i<tabViews.length;i++){
            tabViews[i].setTextColor(categoryDetailPeriod==i?Color.WHITE:Color.rgb(45,92,158));
            tabViews[i].setBackground(rounded(categoryDetailPeriod==i?Color.rgb(37,99,235):Color.WHITE,12));
        }

        LocalDate[] range=statisticsDateRange(categoryDetailPeriod);
        String start=range[0].toString(),end=range[1].toString();
        addText(b,labels[categoryDetailPeriod]+" · "+DateFormats.display(start)+" – "+DateFormats.display(end),
                12,Color.rgb(45,92,158),true,0,8);

        List<BudgetDb.TransactionRecord> transactions;
        if(detailPaymentMethod!=null){
            transactions=db.paymentTransactions(detailPaymentMethod,"EXPENSE",start,end);
        }else if(detailAggregateTypeMode){
            transactions=db.transactions("",categoryDetailType,start,end);
        }else{
            transactions=db.categoryTransactions(categoryDetailId,categoryDetailType,start,end);
        }
        long actual=0,actualIncome=0,actualExpense=0;
        for(BudgetDb.TransactionRecord transaction:transactions){
            actual+=transaction.amount;
            if("INCOME".equals(transaction.type))actualIncome+=transaction.amount;
            else actualExpense+=transaction.amount;
        }
        long totalIncludingForecast=actual;
        if(detailPaymentMethod==null){
            if(detailAggregateTypeMode){
                if("ALL".equals(categoryDetailType)){
                    totalIncludingForecast=db.sumIncludingRecurringForecast("INCOME",start,end)+
                            db.sumIncludingRecurringForecast("EXPENSE",start,end);
                }else totalIncludingForecast=db.sumIncludingRecurringForecast(categoryDetailType,start,end);
            }else{
                totalIncludingForecast=0;
                for(BudgetDb.CategoryTotal item:db.categoryTotalsIncludingRecurringForecast(
                        start,end,categoryDetailType)){
                    if(item.categoryId==categoryDetailId){totalIncludingForecast=item.total;break;}
                }
            }
        }
        long expected=Math.max(0,totalIncludingForecast-actual);
        boolean income="INCOME".equals(categoryDetailType);
        String totalLabel=detailPaymentMethod!=null?"סה״כ לפי אמצעי תשלום":
                detailAggregateTypeMode?("ALL".equals(categoryDetailType)?"סיכום כל התנועות":"סה״כ בתקופה"):
                "סה״כ בקטגוריה";
        LinearLayout summary=card();
        summary.addView(text(totalLabel,12,Color.rgb(103,122,148),false));
        summary.addView(text(money(totalIncludingForecast),25,
                income?Color.rgb(35,145,112):Color.rgb(190,74,91),true));
        if(detailAggregateTypeMode&&"ALL".equals(categoryDetailType)){
            long projectedIncome=db.sumIncludingRecurringForecast("INCOME",start,end);
            long projectedExpense=db.sumIncludingRecurringForecast("EXPENSE",start,end);
            summary.addView(text("הכנסות: "+money(projectedIncome)+"  ·  הוצאות: "+
                    money(projectedExpense),11,Color.rgb(45,92,158),true));
            long periodNet=projectedIncome-projectedExpense;
            summary.addView(text("מאזן התקופה: "+money(periodNet),12,
                    periodNet>=0?Color.rgb(35,145,112):Color.rgb(190,74,91),true));
        }
        summary.addView(text("נרשם בפועל: "+money(actual),11,Color.rgb(45,92,158),true));
        if(expected>0)summary.addView(text("צפוי אך טרם נרשם: "+money(expected)+
                " מהוראות מחזוריות.",11,Color.rgb(37,99,235),true));
        b.addView(summary,params(-1,-2,0,0,0,11));

        addText(b,"תנועות שנרשמו",16,Color.rgb(20,48,91),true,0,7);
        if(transactions.isEmpty()){
            b.addView(emptyMessage(expected>0?
                    "אין תנועות שנרשמו בתקופה זו. הסכום שמוצג למעלה כולל הוראות מחזוריות צפויות.":
                    "אין תנועות מתאימות בתקופה זו."));
        }else{
            for(BudgetDb.TransactionRecord transaction:transactions){
                // Same transaction card as the main list: tap to edit or delete the real record.
                b.addView(transactionCard(transaction),params(-1,-2,0,0,0,8));
            }
        }

        List<BudgetDb.RecurringRule> matchingRules=new ArrayList<>();
        if(detailPaymentMethod==null){
            for(BudgetDb.RecurringRule rule:db.recurringRules()){
                if(!rule.active)continue;
                boolean matches=detailAggregateTypeMode
                        ?("ALL".equals(categoryDetailType)||categoryDetailType.equals(rule.type))
                        :(rule.categoryId==categoryDetailId&&categoryDetailType.equals(rule.type));
                if(matches)matchingRules.add(rule);
            }
        }
        if(!matchingRules.isEmpty()){
            LinearLayout forecasts=new LinearLayout(this);
            forecasts.setOrientation(LinearLayout.VERTICAL);
            boolean hasForecast=false;
            LocalDate today=LocalDate.now();
            for(BudgetDb.RecurringRule rule:matchingRules){
                LocalDate due=LocalDate.parse(rule.nextDue);
                LocalDate limit=range[1];
                if(rule.endDate!=null&&!rule.endDate.trim().isEmpty()){
                    LocalDate ruleEnd=LocalDate.parse(rule.endDate);
                    if(ruleEnd.isBefore(limit))limit=ruleEnd;
                }
                while(!due.isAfter(limit)){
                    if(!due.isBefore(range[0])&&due.isAfter(today)){
                        hasForecast=true;
                        LinearLayout item=card();
                        String typeLabel="INCOME".equals(rule.type)?"הכנסה":"הוצאה";
                        item.addView(text("צפוי · "+DateFormats.display(due.toString())+
                                " · "+money(rule.amount)+" · "+typeLabel+" · "+rule.categoryName,
                                13,Color.rgb(37,99,235),true));
                        String description=(rule.note==null||rule.note.trim().isEmpty())?
                                "ללא תיאור":rule.note.trim();
                        item.addView(text(description,11,Color.rgb(103,122,148),false));
                        item.addView(text("תדירות: "+frequencyHeb(rule.frequency)+
                                " · טרם נרשם בפועל",10,Color.rgb(103,122,148),false));
                        item.addView(actionButton("עריכת ההוראה המחזורית",Color.rgb(31,103,210),
                                ()->showRecurringDialog(rule.type,rule)),params(-1,42,0,dp(7),0,0));
                        item.setOnClickListener(v->showRecurringDialog(rule.type,rule));
                        forecasts.addView(item,params(-1,-2,0,0,0,7));
                    }
                    due=nextOccurrence(due,rule.frequency);
                }
            }
            if(hasForecast){
                addText(b,"חיובים צפויים — טרם נרשמו בפועל",16,Color.rgb(20,48,91),true,8,7);
                b.addView(forecasts,params(-1,-2,0,0,0,8));
            }
        }
    }

    private View infoCard(String label,String value,int color) {
        LinearLayout c=card();c.addView(text(label,12,Color.rgb(103,122,148),false));c.addView(text(value,23,color,true));return c;
    }

    private void renderSettings() {
        LinearLayout b=body();
        addText(b,"הגדרות",22,Color.rgb(18,45,86),true,0,4);
        addText(b,"התאמה אישית, קטגוריות וגיבוי הנתונים",12,Color.rgb(103,122,148),false,0,13);

        LinearLayout moneySettings=card();
        moneySettings.addView(text("הגדרות תקציב",16,Color.rgb(18,45,86),true));
        EditText opening=edit("יתרת פתיחה בשקלים",InputType.TYPE_CLASS_NUMBER|
                InputType.TYPE_NUMBER_FLAG_DECIMAL|InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText monthly=edit("תקציב חודשי בשקלים",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText yearly=edit("תקציב שנתי בשקלים",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        String[] cycleDayOptions=new String[31];
        for(int i=0;i<31;i++)cycleDayOptions[i]=(i+1)+" בחודש";
        Spinner cycleDay=spinner(cycleDayOptions);
        cycleDay.setSelection(budgetCycleStartDay()-1);
        EditText savingsName=edit("שם יעד החיסכון (למשל חופשה או רכב)",InputType.TYPE_CLASS_TEXT);
        EditText savingsTarget=edit("סכום יעד החיסכון בשקלים",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText savingsSaved=edit("כמה כבר נחסך בשקלים",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        opening.setText(formatInput(settingLong("opening_balance")));monthly.setText(formatInput(settingLong("monthly_budget")));yearly.setText(formatInput(settingLong("yearly_budget")));
        savingsName.setText(db.getSetting("savings_goal_name",""));
        savingsTarget.setText(formatInput(settingLong("savings_goal_amount")));
        savingsSaved.setText(formatInput(settingLong("savings_goal_saved")));
        moneySettings.addView(fieldLabel("יתרת פתיחה"));
        LinearLayout openingRow=row();
        openingRow.addView(opening,new LinearLayout.LayoutParams(0,dp(48),1));
        openingRow.addView(actionButton("±",Color.rgb(31,103,210),()->toggleMoneySign(opening)),
                params(54,48,8,0,0,0));
        moneySettings.addView(openingRow,params(-1,-2,0,0,0,0));
        moneySettings.addView(text("הקלד סכום ולחץ על ± כדי להפוך אותו לחיובי או לשלילי, גם כשהמקלדת אינה כוללת מקש מינוס.",
                10,Color.rgb(103,122,148),false),params(-1,-2,0,4,0,8));
        moneySettings.addView(fieldLabel("תקציב חודשי"));moneySettings.addView(monthly);
        moneySettings.addView(fieldLabel("תקציב שנתי"));moneySettings.addView(yearly);
        moneySettings.addView(fieldLabel("תחילת מחזור התקציב החודשי"));
        moneySettings.addView(cycleDay);
        moneySettings.addView(text("לדוגמה: בחירה ביום 15 תחשב את התקציב מה־15 בחודש עד ה־14 בחודש הבא.",
                10,Color.rgb(103,122,148),false));
        moneySettings.addView(fieldLabel("יעד חיסכון"));
        moneySettings.addView(savingsName);
        moneySettings.addView(fieldLabel("סכום היעד"));
        moneySettings.addView(savingsTarget);
        moneySettings.addView(fieldLabel("סכום שנחסך עד היום"));
        moneySettings.addView(savingsSaved);
        moneySettings.addView(actionButton("שמירת הגדרות תקציב ויעד חיסכון",Color.rgb(31,103,210),()->{
            db.setSetting("opening_balance",String.valueOf(parseMoney(opening.getText().toString())));
            db.setSetting("monthly_budget",String.valueOf(parseMoney(monthly.getText().toString())));
            db.setSetting("yearly_budget",String.valueOf(parseMoney(yearly.getText().toString())));
            db.setSetting("budget_cycle_start_day",String.valueOf(cycleDay.getSelectedItemPosition()+1));
            db.setSetting("savings_goal_name",savingsName.getText().toString().trim());
            db.setSetting("savings_goal_amount",String.valueOf(parseMoney(savingsTarget.getText().toString())));
            db.setSetting("savings_goal_saved",String.valueOf(parseMoney(savingsSaved.getText().toString())));
            toast("ההגדרות נשמרו");render();
        }),params(-1,dp(46),0,dp(10),0,0));
        b.addView(moneySettings,params(-1,-2,0,0,0,12));

        LinearLayout security = card();
        security.addView(text("אבטחה ונעילה",16,Color.rgb(18,45,86),true));
        security.addView(text(pinSecurity.isEnabled()
                ? "האפליקציה מוגנת בקוד PIN. היא תינעל כשיוצאים ממנה וחוזרים אליה."
                : "אפשר להגן על המידע הכספי באמצעות קוד PIN אישי.",
                11, Color.rgb(103,122,148), false));
        if (!pinSecurity.isEnabled()) {
            security.addView(text("לאחר הפעלת PIN ניתן לבחור נעילה מיידית או השהיה של 5 או 10 דקות.",
                    11,Color.rgb(103,122,148),false));
        }
        if (pinSecurity.isEnabled()) {
            security.addView(text("מתי לנעול מחדש אחרי יציאה מהאפליקציה?",12,Color.rgb(45,92,158),true),
                    params(-1,-2,0,dp(10),0,4));
            Spinner pinDelay = spinner(new String[]{"מיד עם היציאה","לא לנעול במשך 5 דקות","לא לנעול במשך 10 דקות"});
            int savedDelay = pinSecurity.getLockDelayMinutes();
            pinDelay.setSelection(savedDelay == 5 ? 1 : savedDelay == 10 ? 2 : 0);
            security.addView(pinDelay,params(-1,dp(48),0,0,0,4));
            security.addView(actionButton("שמירת זמן ההמתנה",Color.rgb(31,103,210),()->{
                int selected = pinDelay.getSelectedItemPosition()==1 ? 5 :
                        pinDelay.getSelectedItemPosition()==2 ? 10 : 0;
                if (pinSecurity.setLockDelayMinutes(selected)) {
                    pinSecurity.clearBackgroundedAt();
                    toast(selected==0 ? "האפליקציה תנעל מיד ביציאה" :
                            "האפליקציה תנעל רק לאחר "+selected+" דקות מחוץ לאפליקציה");
                } else {
                    toast("לא ניתן לשמור את זמן ההמתנה");
                }
            }),params(-1,dp(44),0,dp(5),0,dp(8)));
            security.addView(actionButton("שינוי קוד PIN",Color.rgb(26,83,166),()->showPinSetupDialog()),
                    params(-1,dp(45),0,dp(10),0,0));
            security.addView(actionButton("ביטול נעילת PIN",Color.rgb(177,91,103),()->showDisablePinDialog()),
                    params(-1,dp(45),0,dp(8),0,0));
        } else {
            security.addView(actionButton("הפעלת נעילה עם PIN",Color.rgb(31,103,210),()->showPinSetupDialog()),
                    params(-1,dp(45),0,dp(10),0,0));
        }
        b.addView(security,params(-1,-2,0,0,0,12));

        LinearLayout categorySection=card();
        LinearLayout ch=row();ch.addView(text("קטגוריות",16,Color.rgb(18,45,86),true),new LinearLayout.LayoutParams(0,-2,1));
        ch.addView(actionButton("＋ הוספה",Color.rgb(31,103,210),()->showCategoryDialog(null)));
        categorySection.addView(ch);
        List<BudgetDb.Category> cats=db.categories("ALL");
        for(BudgetDb.Category c:cats){
            LinearLayout line=row();
            line.addView(categoryIconView(c.icon,38,softCategoryColor(c.id)),
                    params(38,38,0,0,0,0));
            LinearLayout labels=new LinearLayout(this);labels.setOrientation(LinearLayout.VERTICAL);labels.setPadding(dp(8),0,0,0);
            labels.addView(text(c.name,13,Color.rgb(29,67,119),true));labels.addView(text("INCOME".equals(c.type)?"הכנסה":"הוצאה",10,Color.rgb(103,122,148),false));
            line.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            line.setOnClickListener(v->showCategoryActions(c));
            categorySection.addView(line,params(-1,-2,0,dp(8),0,0));
            addDivider(categorySection);
        }
        b.addView(categorySection,params(-1,-2,0,0,0,12));

        LinearLayout recurringSection=card();
        LinearLayout rh=row();rh.addView(text("הוראות מחזוריות",16,Color.rgb(18,45,86),true),new LinearLayout.LayoutParams(0,-2,1));
        rh.addView(actionButton("＋ הוספה",Color.rgb(31,103,210),()->chooseRecurringType()));
        recurringSection.addView(rh);
        List<BudgetDb.RecurringRule> rules=db.recurringRules();
        if(rules.isEmpty())recurringSection.addView(text("אין הוראות קבועות. אפשר להוסיף משכורת או תשלום שחוזר מדי חודש.",11,Color.rgb(103,122,148),false));
        for(BudgetDb.RecurringRule r:rules){
            LinearLayout line=row();
            LinearLayout labels=new LinearLayout(this);
            labels.setOrientation(LinearLayout.VERTICAL);
            String recurringType="INCOME".equals(r.type)?"הכנסה קבועה":"הוצאה קבועה";
            LinearLayout recurringTitle=row();
            recurringTitle.addView(categoryIconView(r.categoryIcon,30,softCategoryColor(r.categoryId)),
                    params(30,30,0,0,0,5));
            recurringTitle.addView(text(recurringType+" · "+r.categoryName+" · "+money(r.amount),
                    13,Color.rgb(29,67,119),true),new LinearLayout.LayoutParams(0,-2,1));
            labels.addView(recurringTitle);
            labels.addView(text("התנועה שתירשם: "+("INCOME".equals(r.type)?"הכנסה":"הוצאה")+
                    " · "+money(r.amount)+" · "+r.categoryName,11,Color.rgb(45,92,158),true));
            labels.addView(text("תדירות: "+frequencyHeb(r.frequency)+" · התאריך הבא: "+
                    displayEndDate(r.nextDue)+(r.active?"":" · מושהה"),10,Color.rgb(103,122,148),false));
            labels.addView(text("תאריך סיום: "+displayEndDate(r.endDate),10,Color.rgb(45,92,158),true));
            labels.addView(text("אמצעי תשלום בתנועה: הוראה קבועה",10,Color.rgb(103,122,148),false));
            String ruleNote = r.note == null ? "" : r.note.trim();
            TextView noteLine = text(ruleNote.isEmpty() ? "תיאור התנועה: לא הוזן" : "תיאור התנועה: "+ruleNote,
                    10,Color.rgb(103,122,148),false);
            noteLine.setMaxLines(2);
            noteLine.setEllipsize(android.text.TextUtils.TruncateAt.END);
            labels.addView(noteLine);
            line.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            LinearLayout toggleBox=new LinearLayout(this);
            toggleBox.setOrientation(LinearLayout.VERTICAL);
            toggleBox.setGravity(Gravity.CENTER);
            TextView status=text(r.active?"פעילה":"מושהית",10,
                    r.active?Color.rgb(35,145,112):Color.rgb(135,148,169),true);
            status.setGravity(Gravity.CENTER);
            Switch activeSwitch=new Switch(this);
            activeSwitch.setChecked(r.active);
            activeSwitch.setShowText(false);
            activeSwitch.setScaleX(0.92f);
            activeSwitch.setScaleY(0.92f);
            activeSwitch.setOnCheckedChangeListener((button,checked)->{
                db.toggleRecurring(r.id,checked);
                toast(checked?"ההוראה הופעלה":"ההוראה הושהתה");
                render();
            });
            toggleBox.addView(status);
            toggleBox.addView(activeSwitch);
            line.addView(toggleBox,params(-2,-2,8,0,0,0));
            line.setOnClickListener(v->showRecurringDialog(r.type,r));
            line.setOnLongClickListener(v->{new AlertDialog.Builder(this).setMessage("למחוק את ההוראה המחזורית? תנועות שכבר נוצרו יישארו.").setNegativeButton("ביטול",null).setPositiveButton("מחיקה",(d,w)->{db.deleteRecurring(r.id);render();}).show();return true;});
            recurringSection.addView(line,params(-1,-2,0,dp(9),0,0));addDivider(recurringSection);
        }
        b.addView(recurringSection,params(-1,-2,0,0,0,12));

        LinearLayout backup=card();
        backup.addView(text("גיבוי וייצוא",16,Color.rgb(18,45,86),true));
        backup.addView(text("המידע נשמר במכשיר. מומלץ ליצור גיבוי לפני החלפת מכשיר או התקנה מחדש.",11,Color.rgb(103,122,148),false));
        backup.addView(actionButton("יצירת גיבוי מלא (JSON)",Color.rgb(31,103,210),()->backupIntent()),params(-1,dp(45),0,dp(10),0,0));
        backup.addView(actionButton("ייצוא דוח Excel חודשי ושנתי עם תרשימים",Color.rgb(37,99,235),()->excelIntent()),params(-1,dp(45),0,dp(8),0,0));
        backup.addView(actionButton("ייצוא תנועות ל־CSV",Color.rgb(26,83,166),()->csvIntent()),params(-1,dp(45),0,dp(8),0,0));
        backup.addView(actionButton("שחזור מגיבוי",Color.rgb(103,122,148),()->restoreIntent()),params(-1,dp(45),0,dp(8),0,0));
        b.addView(backup,params(-1,-2,0,0,0,12));
        b.addView(infoCard("גרסה","ניהול תקציב 2.4.7",Color.rgb(31,103,210)),params(-1,-2,0,0,0,10));
        addText(b,"הנתונים נשמרים מקומית בלבד. האפליקציה אינה דורשת הרשאת אינטרנט.",11,Color.rgb(103,122,148),false,0,10);
    }

    private void showCategoryActions(BudgetDb.Category c) {
        new AlertDialog.Builder(this).setTitle(categoryIconLabel(c.icon)+" "+c.name).setItems(new String[]{"עריכת קטגוריה","מחיקת קטגוריה"},(d,w)->{
            if(w==0)showCategoryDialog(c);
            else new AlertDialog.Builder(this).setTitle("מחיקת קטגוריה").setMessage("למחוק את הקטגוריה? תנועות קודמות ישמרו את שם הקטגוריה והאייקון שלהן.").setNegativeButton("ביטול",null).setPositiveButton("מחיקה",(x,y)->{db.deleteCategory(c.id);render();}).show();
        }).show();
    }

    private void showCategoryDialog(BudgetDb.Category existing) {
        LinearLayout form=formBox();
        EditText name=edit("שם הקטגוריה",InputType.TYPE_CLASS_TEXT);
        Spinner type=spinner(new String[]{"EXPENSE","INCOME"});
        type.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,new String[]{"הוצאה","הכנסה"}){{
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        }});
        String[] selectedIcon={existing==null?"🛒":existing.icon};
        FrameLayout iconPreview=new FrameLayout(this);
        iconPreview.setBackground(rounded(Color.rgb(239,245,255),15));
        updateCategoryIconPreview(iconPreview,selectedIcon[0]);
        LinearLayout iconField=row();
        iconField.addView(iconPreview,params(54,54,0,0,0,0));
        TextView iconHint=text("בחירת אייקון לקטגוריה",13,Color.rgb(45,92,158),true);
        iconHint.setPadding(dp(10),0,0,0);
        iconField.addView(iconHint,new LinearLayout.LayoutParams(0,-2,1));
        iconField.setOnClickListener(v->showEmojiPicker(selectedIcon,iconPreview));
        pendingCategoryIcon=selectedIcon;
        pendingCategoryIconPreview=iconPreview;

        EditText mb=edit("תקציב חודשי לקטגוריה (אופציונלי)",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText yb=edit("תקציב שנתי לקטגוריה (אופציונלי)",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if(existing!=null){
            name.setText(existing.name);
            type.setSelection("INCOME".equals(existing.type)?1:0);
            mb.setText(formatInput(existing.monthlyBudget));
            yb.setText(formatInput(existing.yearlyBudget));
        }
        form.addView(fieldLabel("שם"));form.addView(name);
        form.addView(fieldLabel("סוג"));form.addView(type);
        form.addView(fieldLabel("אייקון"));form.addView(iconField,params(-1,56,0,0,0,0));
        form.addView(actionButton("ייבוא תמונה מהמכשיר",Color.rgb(31,103,210),()->chooseCategoryImage()),
                params(-1,dp(42),0,dp(6),0,0));
        form.addView(text("התמונה תיחתך לריבוע, תוקטן ל־96×96 ותישמר כ־PNG בתוך האפליקציה.",
                10,Color.rgb(103,122,148),false),params(-1,-2,0,dp(3),0,dp(5)));
        form.addView(fieldLabel("תקציב חודשי"));form.addView(mb);
        form.addView(fieldLabel("תקציב שנתי"));form.addView(yb);

        showFormDialog(existing==null?"הוספת קטגוריה":"עריכת קטגוריה",form,"שמירה",()->{
            String n=name.getText().toString().trim();
            if(n.isEmpty()){name.setError("נדרש שם");return false;}
            String t=type.getSelectedItemPosition()==1?"INCOME":"EXPENSE";
            String ic=selectedIcon[0];
            long m=parseMoney(mb.getText().toString()),y=parseMoney(yb.getText().toString());
            if(m<0){mb.setError("סכום לא תקין");return false;}
            if(y<0){yb.setError("סכום לא תקין");return false;}
            if(existing==null)db.addCategory(n,ic,t,m,y);else db.updateCategory(existing.id,n,ic,t,m,y);
            toast("הקטגוריה נשמרה");render();return true;
        });
    }

    private void showEmojiPicker(String[] selectedIcon,FrameLayout preview) {
        GridView grid=new GridView(this);
        grid.setNumColumns(5);
        grid.setHorizontalSpacing(dp(7));
        grid.setVerticalSpacing(dp(7));
        grid.setPadding(dp(8),dp(8),dp(8),dp(8));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setLayoutParams(new ViewGroup.LayoutParams(-1,dp(320)));
        grid.setAdapter(new BaseAdapter(){
            @Override public int getCount(){return emojiOptions.length;}
            @Override public Object getItem(int position){return emojiOptions[position];}
            @Override public long getItemId(int position){return position;}
            @Override public View getView(int position,View convertView,ViewGroup parent){
                TextView cell=convertView instanceof TextView?(TextView)convertView:text(emojiOptions[position],25,Color.BLACK,false);
                cell.setText(emojiOptions[position]);
                cell.setGravity(Gravity.CENTER);
                cell.setBackground(rounded(emojiOptions[position].equals(selectedIcon[0])?
                        Color.rgb(224,237,255):Color.rgb(246,248,252),13));
                cell.setLayoutParams(new AbsListView.LayoutParams(-1,dp(50)));
                return cell;
            }
        });
        AlertDialog picker=new AlertDialog.Builder(this).setTitle("בחר אייקון לקטגוריה")
                .setView(grid).setNegativeButton("סגירה",null).create();
        grid.setOnItemClickListener((parent,view,position,id)->{
            selectedIcon[0]=emojiOptions[position];
            updateCategoryIconPreview(preview,selectedIcon[0]);
            picker.dismiss();
        });
        picker.show();
    }

    private void updateCategoryIconPreview(FrameLayout preview,String icon) {
        preview.removeAllViews();
        View image=categoryIconView(icon,48,Color.rgb(239,245,255));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.CENTER);
        preview.addView(image,lp);
    }

    private void chooseCategoryImage() {
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent,REQ_CATEGORY_ICON);
    }

    private String importCategoryIcon(Uri uri) throws Exception {
        BitmapFactory.Options bounds=new BitmapFactory.Options();
        bounds.inJustDecodeBounds=true;
        try(InputStream in=getContentResolver().openInputStream(uri)) {
            if(in==null)throw new IllegalArgumentException("לא ניתן לפתוח את קובץ התמונה");
            BitmapFactory.decodeStream(in,null,bounds);
        }
        if(bounds.outWidth<=0||bounds.outHeight<=0)
            throw new IllegalArgumentException("הקובץ אינו תמונה נתמכת. נסה PNG, JPG או WebP.");
        int sample=1;
        while(Math.max(bounds.outWidth/sample,bounds.outHeight/sample)>512)sample*=2;
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inSampleSize=sample;
        Bitmap decoded;
        try(InputStream in=getContentResolver().openInputStream(uri)) {
            if(in==null)throw new IllegalArgumentException("לא ניתן לקרוא את התמונה");
            decoded=BitmapFactory.decodeStream(in,null,options);
        }
        if(decoded==null)throw new IllegalArgumentException("לא ניתן לפענח את התמונה");
        int side=Math.min(decoded.getWidth(),decoded.getHeight());
        int left=(decoded.getWidth()-side)/2;
        int top=(decoded.getHeight()-side)/2;
        Bitmap square=Bitmap.createBitmap(decoded,left,top,side,side);
        Bitmap scaled=Bitmap.createScaledBitmap(square,96,96,true);
        ByteArrayOutputStream output=new ByteArrayOutputStream();
        boolean compressed=scaled.compress(Bitmap.CompressFormat.PNG,100,output);
        byte[] bytes=output.toByteArray();
        // Recycle each distinct bitmap only after compression (createBitmap/createScaledBitmap
        // may return the same object when the source already has the requested dimensions).
        if(decoded!=scaled)decoded.recycle();
        if(square!=decoded&&square!=scaled)square.recycle();
        scaled.recycle();
        if(!compressed)throw new IllegalStateException("לא ניתן להמיר את התמונה ל־PNG");
        if(bytes.length>120000)throw new IllegalArgumentException("התמונה גדולה מדי לאחר ההמרה");
        return "IMG:"+Base64.encodeToString(bytes,Base64.NO_WRAP);
    }

    private boolean isCustomCategoryIcon(String icon) {
        return icon!=null&&icon.startsWith("IMG:");
    }

    private String categoryIconLabel(String icon) {
        if(isCustomCategoryIcon(icon))return "🖼️";
        return icon==null||icon.trim().isEmpty()?"📦":icon;
    }

    private View categoryIconView(String icon,int size,int backgroundColor) {
        if(isCustomCategoryIcon(icon)) {
            try {
                byte[] bytes=Base64.decode(icon.substring(4),Base64.DEFAULT);
                Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
                if(bitmap!=null) {
                    ImageView image=new ImageView(this);
                    image.setImageBitmap(bitmap);
                    image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    image.setBackground(rounded(backgroundColor,12));
                    image.setClipToOutline(true);
                    return image;
                }
            } catch(Exception ignored) { }
        }
        TextView fallback=text(categoryIconLabel(icon),Math.max(18,Math.min(26,size/2)),
                Color.BLACK,true);
        fallback.setGravity(Gravity.CENTER);
        fallback.setBackground(rounded(backgroundColor,12));
        return fallback;
    }

    private void chooseRecurringType() {
        new AlertDialog.Builder(this).setTitle("סוג ההוראה").setItems(new String[]{"הוצאה קבועה","הכנסה קבועה"},(d,w)->showRecurringDialog(w==1?"INCOME":"EXPENSE")).show();
    }

    private void showRecurringDialog(String type) {
        showRecurringDialog(type,null);
    }

    private void showRecurringDialog(String type,BudgetDb.RecurringRule existing) {
        List<BudgetDb.Category> cats=db.categories(type);
        if(cats.isEmpty()){toast("אין קטגוריות מתאימות");return;}
        LinearLayout form=formBox();
        EditText amount=edit("סכום בשקלים",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner cat=spinner(cats.toArray(new BudgetDb.Category[0]));
        EditText note=edit("תיאור",InputType.TYPE_CLASS_TEXT);
        Spinner freq=spinner(frequencyLabels);
        EditText next=edit("תאריך החיוב הבא DD/MM/YY או DD/MM",InputType.TYPE_CLASS_TEXT);
        next.setText(DateFormats.display(LocalDate.now().toString()));next.setTextDirection(View.TEXT_DIRECTION_LTR);
        form.addView(fieldLabel("סכום"));form.addView(amount);
        form.addView(fieldLabel("קטגוריה"));form.addView(cat);
        form.addView(fieldLabel("תיאור"));form.addView(note);
        form.addView(fieldLabel("תדירות"));form.addView(freq);
        form.addView(fieldLabel(existing==null?"תאריך חיוב ראשון":"תאריך החיוב הבא"));form.addView(next);
        RecurrenceEndControls endControls=addRecurringEndControls(form,next);
        if(existing!=null){
            amount.setText(formatInput(existing.amount));
            note.setText(existing.note==null?"":existing.note);
            next.setText(DateFormats.display(existing.nextDue));
            for(int i=0;i<cats.size();i++)if(cats.get(i).id==existing.categoryId){cat.setSelection(i);break;}
            for(int i=0;i<frequencyCodes.length;i++)if(frequencyCodes[i].equals(existing.frequency)){freq.setSelection(i);break;}
            if(existing.endDate!=null&&!existing.endDate.trim().isEmpty()){
                endControls.mode.setSelection(1);
                endControls.endDate.setText(DateFormats.display(existing.endDate));
            }
        }
        showFormDialog(existing==null?"הוספת הוראה מחזורית":"עריכת הוראה מחזורית",
                form,existing==null?"שמירה":"שמירת שינויים",()->{
            long value=parseMoney(amount.getText().toString());
            String n=DateFormats.toIso(next.getText().toString().trim());
            if(value<=0){amount.setError("הזן סכום תקין");return false;}
            if(n==null){next.setError("הזן תאריך תקין בפורמט DD/MM או DD/MM/YY");return false;}
            String endDate=resolveRecurringEndDate(endControls,n,LocalDate.parse(n));
            if(endDate==null)return false;
            BudgetDb.Category selected=(BudgetDb.Category)cat.getSelectedItem();
            if(selected==null){toast("בחר קטגוריה");return false;}
            String frequency=frequencyCodes[freq.getSelectedItemPosition()];
            String description=note.getText().toString().trim();
            if(existing==null)db.addRecurring(type,value,selected,description,frequency,n,endDate);
            else db.updateRecurring(existing.id,type,value,selected,description,frequency,n,endDate);
            db.processRecurring();
            toast(existing==null?"ההוראה נשמרה":"ההוראה המחזורית וכל החיובים הבאים עודכנו");
            render();return true;
        });
    }

    private int budgetCycleStartDay() {
        long value=settingLong("budget_cycle_start_day");
        return value<1||value>31?1:(int)value;
    }

    private String displayEndDate(String isoDate) {
        if (isoDate == null || isoDate.trim().isEmpty()) return "ללא תאריך סיום";
        try {
            return DateFormats.display(isoDate);
        } catch (DateTimeParseException e) {
            return isoDate;
        }
    }

    private String frequencyHeb(String code) {
        for(int i=0;i<frequencyCodes.length;i++)if(frequencyCodes[i].equals(code))return frequencyLabels[i];
        return "חודשי";
    }

    private void backupIntent() {
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,"nihul-taktziv-backup-"+LocalDate.now()+".json");startActivityForResult(i,REQ_BACKUP);
    }
    private void csvIntent() {
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("text/csv");i.putExtra(Intent.EXTRA_TITLE,"nihul-taktziv-transactions-"+LocalDate.now()+".csv");startActivityForResult(i,REQ_CSV);
    }
    private void excelIntent() {
        pendingExcelMonthRange=statisticsDateRange(StatisticsPeriods.MONTH);
        pendingExcelYearRange=statisticsDateRange(StatisticsPeriods.YEAR);
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        i.putExtra(Intent.EXTRA_TITLE,"דוח-ניהול-תקציב-חודשי-ושנתי-"+LocalDate.now()+".xlsx");
        startActivityForResult(i,REQ_EXCEL);
    }

    private ExcelReportWriter.ReportData buildExcelReportData(String period,LocalDate[] range) {
        String start=range[0].toString(),end=range[1].toString();
        long income=db.sumIncludingRecurringForecast("INCOME",start,end);
        long expense=db.sumIncludingRecurringForecast("EXPENSE",start,end);
        long actualIncome=db.sum("INCOME",start,end);
        long actualExpense=db.sum("EXPENSE",start,end);
        List<BudgetDb.CategoryTotal> expenses=db.categoryTotalsIncludingRecurringForecast(start,end,"EXPENSE");
        List<BudgetDb.CategoryTotal> incomes=db.categoryTotalsIncludingRecurringForecast(start,end,"INCOME");
        List<BudgetDb.TransactionRecord> transactions=db.transactions("","ALL",start,end);
        return new ExcelReportWriter.ReportData(period,start,end,income,expense,
                actualIncome,actualExpense,expenses,incomes,transactions);
    }

    private void restoreIntent() {
        new AlertDialog.Builder(this).setTitle("שחזור גיבוי").setMessage("השחזור יחליף את כל הנתונים הקיימים באפליקציה בנתונים מהקובץ. מומלץ ליצור גיבוי לפני ההמשך.").setNegativeButton("ביטול",null).setPositiveButton("בחירת קובץ",(d,w)->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/json");startActivityForResult(i,REQ_RESTORE);}).show();
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(resultCode!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        try {
            if(requestCode==REQ_CATEGORY_ICON) {
                String customIcon=importCategoryIcon(uri);
                if(pendingCategoryIcon!=null&&pendingCategoryIconPreview!=null) {
                    pendingCategoryIcon[0]=customIcon;
                    updateCategoryIconPreview(pendingCategoryIconPreview,customIcon);
                    toast("האייקון יובא והומר ל־PNG");
                } else toast("פתח עריכת קטגוריה ובחר שוב ייבוא אייקון");
            }
            else if(requestCode==REQ_BACKUP){try(OutputStream out=getContentResolver().openOutputStream(uri)){out.write(db.exportJson().getBytes(StandardCharsets.UTF_8));}toast("הגיבוי נוצר בהצלחה");}
            else if(requestCode==REQ_CSV){try(OutputStream out=getContentResolver().openOutputStream(uri)){out.write(db.exportCsv().getBytes(StandardCharsets.UTF_8));}toast("קובץ CSV נשמר");}
            else if(requestCode==REQ_EXCEL){
                if(pendingExcelMonthRange==null||pendingExcelYearRange==null)
                    throw new IllegalStateException("לא ניתן להכין את דוחות החודש והשנה");
                ExcelReportWriter.ReportData monthly=buildExcelReportData("חודשי",pendingExcelMonthRange);
                ExcelReportWriter.ReportData yearly=buildExcelReportData("שנתי",pendingExcelYearRange);
                try(OutputStream out=getContentResolver().openOutputStream(uri)){
                    if(out==null)throw new IllegalStateException("לא ניתן לפתוח את קובץ היעד");
                    ExcelReportWriter.write(out,monthly,yearly);
                }
                pendingExcelMonthRange=null;
                pendingExcelYearRange=null;
                toast("דוח Excel חודשי ושנתי נשמר בהצלחה");
            }
            else if(requestCode==REQ_RESTORE){StringBuilder s=new StringBuilder();try(InputStream in=getContentResolver().openInputStream(uri)){byte[] buf=new byte[4096];int n;while((n=in.read(buf))>0)s.append(new String(buf,0,n,StandardCharsets.UTF_8));}db.importJson(s.toString());db.processRecurring();toast("הגיבוי שוחזר בהצלחה");render();}
        } catch(Exception e){new AlertDialog.Builder(this).setTitle("לא ניתן להשלים את הפעולה").setMessage(e.getMessage()==null?"שגיאה בקריאת הקובץ":e.getMessage()).setPositiveButton("אישור",null).show();}
    }

    private LinearLayout card() {
        LinearLayout c=new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int pad=screenWidthDp()<360?12:15;
        c.setPadding(dp(pad),dp(pad),dp(pad),dp(pad));
        c.setBackground(rounded(Color.rgb(255,255,255),19));
        c.setElevation(dp(2));
        return c;
    }
    private GradientDrawable rounded(int color,int radius) {
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));d.setStroke(dp(1),Color.rgb(230,236,245));return d;
    }
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);return l;}
    private LinearLayout formBox(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(16),dp(10),dp(16),dp(8));l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);return l;}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setGravity(Gravity.CENTER_VERTICAL);t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);return t;}
    private void addText(LinearLayout p,String s,int size,int color,boolean bold,int top,int bottom){TextView t=text(s,size,color,bold);p.addView(t,params(-1,-2,0,top,0,bottom));}
    private TextView fieldLabel(String s){TextView t=text(s,12,Color.rgb(45,92,158),true);t.setPadding(0,dp(9),0,dp(4));return t;}
    private EditText edit(String hint,int inputType){
        EditText e=new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(15);
        e.setMinHeight(dp(48));
        e.setHint(hint);
        e.setInputType(inputType);
        e.setPadding(dp(12),dp(4),dp(12),dp(4));
        e.setTextColor(Color.rgb(18,45,86));
        e.setHintTextColor(Color.rgb(103,122,148));
        e.setBackground(rounded(Color.rgb(248,250,253),13));
        e.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return e;
    }
    private Spinner spinner(String[] values){Spinner s=new Spinner(this);ArrayAdapter<String>a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);return s;}
    private Spinner spinner(Object[] values){Spinner s=new Spinner(this);ArrayAdapter<Object>a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);return s;}
    private View actionButton(String label,int color,Runnable action){
        TextView v=text(label,13,Color.WHITE,true);v.setGravity(Gravity.CENTER);v.setMinHeight(dp(42));v.setPadding(dp(14),dp(7),dp(14),dp(7));v.setBackground(rounded(color,13));v.setElevation(dp(1));v.setOnClickListener(w->action.run());return v;
    }
    private View emptyMessage(String msg){LinearLayout c=card();TextView t=text(msg,12,Color.rgb(103,122,148),false);t.setGravity(Gravity.CENTER);t.setPadding(dp(8),dp(10),dp(8),dp(10));c.addView(t);return c;}
    private void addDivider(LinearLayout p){View v=new View(this);v.setBackgroundColor(Color.rgb(215,229,248));p.addView(v,params(-1,dp(1),0,dp(8),0,0));}
    private LinearLayout.LayoutParams params(int w,int h,int left,int top,int right,int bottom){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));p.setMargins(dp(left),dp(top),dp(right),dp(bottom));return p;}
    private int screenWidthDp(){
        return (int)(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density);
    }
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private long settingLong(String key){try{return Long.parseLong(db.getSetting(key,"0"));}catch(Exception e){return 0;}}
    private void toggleMoneySign(EditText field){
        String value=field.getText().toString().trim().replace('−','-');
        if(value.isEmpty()){
            toast("הזן תחילה סכום, ואז לחץ על ± כדי לשנות את הסימן.");
            field.requestFocus();
            return;
        }
        try{
            new java.math.BigDecimal(value);
            String changed=value.startsWith("-")?value.substring(1):"-"+value;
            field.setText(changed);
            field.setSelection(changed.length());
        }catch(Exception ignored){
            toast("אפשר לשנות סימן רק לאחר הזנת סכום תקין.");
            field.requestFocus();
        }
    }
    private long parseMoney(String value){
        try{String s=value.replace("₪","").replace(",","").replace(" ","").trim();if(s.isEmpty())return 0;java.math.BigDecimal d=new java.math.BigDecimal(s).setScale(2,java.math.RoundingMode.HALF_UP);return d.movePointRight(2).longValueExact();}catch(Exception e){return -1;}
    }
    private String money(long cents){return "₪"+String.format(Locale.US,"%,.2f",cents/100.0);}
    private String formatInput(long cents){return String.format(Locale.US,"%.2f",cents/100.0);}
    private boolean validDate(String d){try{LocalDate.parse(d);return true;}catch(DateTimeParseException e){return false;}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
}
