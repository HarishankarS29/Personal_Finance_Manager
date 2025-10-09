package com.example.personalfinancemanager;

import android.content.DialogInterface;
import android.database.Cursor;
import android.os.Bundle;
import android.os.Environment;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.personalfinancemanager.adapter.TransactionAdapter;
import com.example.personalfinancemanager.data.DatabaseHelper;
import com.example.personalfinancemanager.model.Transaction;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.property.UnitValue;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private DatabaseHelper dbHelper;
    private List<Transaction> transactionList = new ArrayList<>();
    private RecyclerView recyclerView;
    private TransactionAdapter transactionAdapter;
    private TextView tvSavingsProgress;
    private ProgressBar pbSavingsGoal;

    private static final double MONTHLY_SAVINGS_GOAL = 1000.00;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        dbHelper = new DatabaseHelper(this);
        recyclerView = findViewById(R.id.rvTransactions);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        tvSavingsProgress = findViewById(R.id.tvSavingsProgress);
        pbSavingsGoal = findViewById(R.id.pbSavingsGoal);

        FloatingActionButton fab = findViewById(R.id.fabAddTransaction);
        fab.setOnClickListener(view -> showAddTransactionDialog());

        loadTransactions();
        updateSavingsGoalProgress();
    }

    private void loadTransactions() {
        transactionList.clear();
        transactionList.addAll(dbHelper.getAllTransactions());
        if (transactionAdapter == null) {
            transactionAdapter = new TransactionAdapter(transactionList, this);
            recyclerView.setAdapter(transactionAdapter);
        } else {
            transactionAdapter.notifyDataSetChanged();
        }
    }

    private void showAddTransactionDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        LayoutInflater inflater = this.getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_add_transaction, null);
        builder.setView(dialogView);

        final EditText etAmount = dialogView.findViewById(R.id.etAmount);
        final EditText etCategory = dialogView.findViewById(R.id.etCategory);
        final RadioGroup rgType = dialogView.findViewById(R.id.rgType);

        builder.setPositiveButton("Add", (dialog, which) -> {
            String amountStr = etAmount.getText().toString();
            String category = etCategory.getText().toString();
            if (amountStr.isEmpty() || category.isEmpty()) {
                Toast.makeText(MainActivity.this, "Please fill all fields", Toast.LENGTH_SHORT).show();
                return;
            }

            double amount = Double.parseDouble(amountStr);
            int selectedTypeId = rgType.getCheckedRadioButtonId();
            String type = ((RadioButton) dialogView.findViewById(selectedTypeId)).getText().toString();

            Transaction transaction = new Transaction(0, type, amount, category, System.currentTimeMillis());
            dbHelper.addTransaction(transaction);

            loadTransactions();
            updateSavingsGoalProgress();
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.create().show();
    }

    private void updateSavingsGoalProgress() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        long startOfMonth = calendar.getTimeInMillis();
        long endOfMonth = System.currentTimeMillis();

        Cursor cursor = dbHelper.getTransactionsBetween(startOfMonth, endOfMonth);
        double totalIncome = 0;
        double totalExpense = 0;

        if (cursor.moveToFirst()) {
            do {
                if ("Income".equals(cursor.getString(1))) {
                    totalIncome += cursor.getDouble(2);
                } else {
                    totalExpense += cursor.getDouble(2);
                }
            } while (cursor.moveToNext());
        }
        cursor.close();

        double currentSavings = totalIncome - totalExpense;
        int progress = (int) ((currentSavings / MONTHLY_SAVINGS_GOAL) * 100);

        tvSavingsProgress.setText(String.format(Locale.getDefault(), "₹%.2f / ₹%.2f", currentSavings, MONTHLY_SAVINGS_GOAL));
        pbSavingsGoal.setProgress(Math.max(0, progress));
    }


    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_view_report) {
            showReportTypeDialog();
            return true;
        } else if (id == R.id.action_export_csv) {
            exportToCSV(0, 0); // Export all
            return true;
        } else if (id == R.id.action_export_pdf) {
            exportToPDF(0, 0); // Export all
            return true;
        } else if (id == R.id.action_clear_data) {
            showClearDataConfirmationDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showClearDataConfirmationDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Clear All Data")
                .setMessage("Are you sure you want to delete all transactions? This action cannot be undone.")
                .setPositiveButton("Yes, Clear Data", (dialog, which) -> {
                    dbHelper.clearAllTransactions();
                    loadTransactions(); // Refresh the list
                    updateSavingsGoalProgress(); // Reset progress
                    Toast.makeText(this, "All data cleared", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show();
    }

    private void showReportTypeDialog() {
        final String[] options = {"Monthly Report", "Yearly Report"};
        new AlertDialog.Builder(this)
                .setTitle("Select Report Type")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) showMonthSelectorDialog();
                    else showYearSelectorDialog();
                })
                .show();
    }

    private void showMonthSelectorDialog() {
        int currentYear = Calendar.getInstance().get(Calendar.YEAR);
        final String[] months = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};
        new AlertDialog.Builder(this)
                .setTitle("Select Month (for " + currentYear + ")")
                .setItems(months, (dialog, which) -> generateAndShowReport(currentYear, which))
                .show();
    }

    private void showYearSelectorDialog() {
        final EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setHint("e.g., " + Calendar.getInstance().get(Calendar.YEAR));
        new AlertDialog.Builder(this)
                .setTitle("Enter Year")
                .setView(input)
                .setPositiveButton("OK", (dialog, which) -> {
                    String yearStr = input.getText().toString();
                    if (!yearStr.isEmpty()) {
                        generateAndShowReport(Integer.parseInt(yearStr), -1);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void generateAndShowReport(int year, int month) {
        Calendar cal = Calendar.getInstance();
        String reportTitle;
        cal.set(Calendar.MILLISECOND, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.HOUR_OF_DAY, 0);

        if (month != -1) { // Monthly
            cal.set(year, month, 1);
            reportTitle = String.format(Locale.getDefault(), "Report for %s %d",
                    new SimpleDateFormat("MMMM", Locale.getDefault()).format(cal.getTime()), year);
        } else { // Yearly
            cal.set(year, Calendar.JANUARY, 1);
            reportTitle = "Report for " + year;
        }
        long startTime = cal.getTimeInMillis();

        if (month != -1) cal.add(Calendar.MONTH, 1);
        else cal.add(Calendar.YEAR, 1);
        long endTime = cal.getTimeInMillis() - 1;

        Cursor cursor = dbHelper.getTransactionsBetween(startTime, endTime);
        double totalIncome = 0, totalExpense = 0;
        if (cursor.moveToFirst()) {
            do {
                if ("Income".equals(cursor.getString(1))) totalIncome += cursor.getDouble(2);
                else totalExpense += cursor.getDouble(2);
            } while (cursor.moveToNext());
        }
        cursor.close();

        String reportMessage = String.format(Locale.getDefault(),
                "Total Income: ₹%.2f\nTotal Expense: ₹%.2f\n\nNet Savings: ₹%.2f",
                totalIncome, totalExpense, totalIncome - totalExpense);

        new AlertDialog.Builder(this)
                .setTitle(reportTitle)
                .setMessage(reportMessage)
                .setPositiveButton("Close", null)
                .setNeutralButton("Export CSV", (dialog, which) -> exportToCSV(startTime, endTime))
                .setNegativeButton("Export PDF", (dialog, which) -> exportToPDF(startTime, endTime))
                .show();
    }

    private void exportToCSV(long startTime, long endTime) {
        String filename = (startTime == 0) ? "FinanceReport_All.csv" : "FinanceReport_Filtered.csv";
        File file = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), filename);

        try (FileWriter writer = new FileWriter(file)) {
            writer.append("ID,Type,Amount,Category,Date\n");
            List<Transaction> transactionsToExport = new ArrayList<>();

            if (startTime == 0) { // Export all
                transactionsToExport.addAll(dbHelper.getAllTransactions());
            } else { // Export filtered
                Cursor cursor = dbHelper.getTransactionsBetween(startTime, endTime);
                if (cursor.moveToFirst()) {
                    do {
                        transactionsToExport.add(new Transaction(cursor.getInt(0), cursor.getString(1), cursor.getDouble(2), cursor.getString(3), cursor.getLong(4)));
                    } while (cursor.moveToNext());
                }
                cursor.close();
            }

            for (Transaction t : transactionsToExport) {
                writer.append(String.format(Locale.getDefault(), "%d,%s,%.2f,%s,%s\n",
                        t.getId(), t.getType(), t.getAmount(), t.getCategory(),
                        new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date(t.getDate()))));
            }
            writer.flush();
            Toast.makeText(this, "Exported to " + filename, Toast.LENGTH_LONG).show();
        } catch (IOException e) {
            Toast.makeText(this, "Error exporting CSV", Toast.LENGTH_SHORT).show();
        }
    }

    private void exportToPDF(long startTime, long endTime) {
        String filename = (startTime == 0) ? "FinanceReport_All.pdf" : "FinanceReport_Filtered.pdf";
        File file = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), filename);

        try {
            PdfWriter writer = new PdfWriter(file);
            PdfDocument pdf = new PdfDocument(writer);
            Document document = new Document(pdf);
            document.add(new Paragraph("Financial Report").setBold().setFontSize(20));

            Table table = new Table(UnitValue.createPercentArray(new float[]{1, 2, 2, 3, 3})).useAllAvailableWidth();
            table.addHeaderCell("ID");
            table.addHeaderCell("Type");
            table.addHeaderCell("Amount");
            table.addHeaderCell("Category");
            table.addHeaderCell("Date");

            List<Transaction> transactionsToExport = new ArrayList<>();
            if (startTime == 0) {
                transactionsToExport.addAll(dbHelper.getAllTransactions());
            } else {
                Cursor cursor = dbHelper.getTransactionsBetween(startTime, endTime);
                if (cursor.moveToFirst()) {
                    do {
                        transactionsToExport.add(new Transaction(cursor.getInt(0), cursor.getString(1), cursor.getDouble(2), cursor.getString(3), cursor.getLong(4)));
                    } while (cursor.moveToNext());
                }
                cursor.close();
            }

            for (Transaction t : transactionsToExport) {
                table.addCell(String.valueOf(t.getId()));
                table.addCell(t.getType());
                table.addCell(String.format(Locale.getDefault(), "%.2f", t.getAmount()));
                table.addCell(t.getCategory());
                table.addCell(new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new Date(t.getDate())));
            }

            document.add(table);
            document.close();
            Toast.makeText(this, "Exported to " + filename, Toast.LENGTH_LONG).show();
        } catch (IOException e) {
            Toast.makeText(this, "Error exporting PDF", Toast.LENGTH_SHORT).show();
        }
    }
}