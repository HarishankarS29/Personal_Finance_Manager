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

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

// PDF Generation Imports
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.property.UnitValue;


public class MainActivity extends AppCompatActivity {

    private DatabaseHelper dbHelper;
    private List<Transaction> transactionList = new ArrayList<>();
    private RecyclerView recyclerView;
    private TransactionAdapter transactionAdapter;
    private TextView tvSavingsProgress;
    private ProgressBar pbSavingsGoal;

    private static final double MONTHLY_SAVINGS_GOAL = 1000.00; // Example goal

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
            RadioButton selectedRadioButton = dialogView.findViewById(selectedTypeId);
            String type = selectedRadioButton.getText().toString();

            Transaction transaction = new Transaction(0, type, amount, category, System.currentTimeMillis());
            dbHelper.addTransaction(transaction);

            // Refresh list and goal progress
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

        Cursor cursor = dbHelper.getMonthlyReport(startOfMonth, endOfMonth);
        double totalIncome = 0;
        double totalExpense = 0;

        if (cursor.moveToFirst()) {
            do {
                String type = cursor.getString(1);
                double amount = cursor.getDouble(2);
                if (type.equals("Income")) {
                    totalIncome += amount;
                } else {
                    totalExpense += amount;
                }
            } while (cursor.moveToNext());
        }
        cursor.close();

        double currentSavings = totalIncome - totalExpense;
        int progress = (int) ((currentSavings / MONTHLY_SAVINGS_GOAL) * 100);

        tvSavingsProgress.setText(String.format(Locale.getDefault(), "$%.2f / $%.2f", currentSavings, MONTHLY_SAVINGS_GOAL));
        pbSavingsGoal.setProgress(Math.max(0, progress));
    }


    // --- Menu for Export Options ---
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_export_csv) {
            exportToCSV();
            return true;
        } else if (id == R.id.action_export_pdf) {
            try {
                exportToPDF();
            } catch (IOException e) {
                e.printStackTrace();
                Toast.makeText(this, "Error exporting to PDF", Toast.LENGTH_SHORT).show();
            }
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void exportToCSV() {
        File exportDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        if (!exportDir.exists()) {
            exportDir.mkdirs();
        }

        File file = new File(exportDir, "FinanceReport.csv");
        try {
            FileWriter writer = new FileWriter(file);
            // CSV Header
            writer.append("ID,Type,Amount,Category,Date\n");

            List<Transaction> allTransactions = dbHelper.getAllTransactions();
            for (Transaction t : allTransactions) {
                writer.append(String.valueOf(t.getId())).append(",");
                writer.append(t.getType()).append(",");
                writer.append(String.valueOf(t.getAmount())).append(",");
                writer.append(t.getCategory()).append(",");
                writer.append(String.valueOf(t.getDate())).append("\n");
            }
            writer.flush();
            writer.close();
            Toast.makeText(this, "CSV exported to Downloads folder", Toast.LENGTH_LONG).show();
        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "Error exporting CSV", Toast.LENGTH_SHORT).show();
        }
    }

    private void exportToPDF() throws IOException {
        File exportDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        if (!exportDir.exists()) {
            exportDir.mkdirs();
        }
        File file = new File(exportDir, "FinanceReport.pdf");

        PdfWriter writer = new PdfWriter(file);
        PdfDocument pdf = new PdfDocument(writer);
        Document document = new Document(pdf);

        document.add(new Paragraph("Financial Report").setBold().setFontSize(20));

        // Create table
        float[] columnWidths = {1, 2, 2, 3, 3};
        Table table = new Table(UnitValue.createPercentArray(columnWidths));
        table.addHeaderCell("ID");
        table.addHeaderCell("Type");
        table.addHeaderCell("Amount");
        table.addHeaderCell("Category");
        table.addHeaderCell("Date");

        // Add data
        List<Transaction> allTransactions = dbHelper.getAllTransactions();
        for(Transaction t : allTransactions) {
            table.addCell(String.valueOf(t.getId()));
            table.addCell(t.getType());
            table.addCell(String.valueOf(t.getAmount()));
            table.addCell(t.getCategory());
            table.addCell(new java.text.SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(new java.util.Date(t.getDate())));
        }

        document.add(table);
        document.close();

        Toast.makeText(this, "PDF exported to Downloads folder", Toast.LENGTH_LONG).show();
    }
}