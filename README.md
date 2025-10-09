# Personal Finance Manager 🪙

A simple and clean Android application built with Java to manage your personal finances. Track your income and expenses, monitor your savings goals, and generate reports on the go.

## ✨ Features

- **Track Transactions:** Easily add income or expense records with custom categories and amounts.  
- **Savings Goal Tracker:** A visual progress bar on the dashboard helps you stay on track with your monthly savings goal.  
- **In-App Reports:** Instantly generate monthly or yearly reports to see a summary of your financial activity, including Total Income, Total Expenses, and Net Savings.  
- **Versatile Export Options:**  
  - Export your complete transaction history to CSV or PDF format.  
  - Export filtered monthly or yearly reports directly from the report view.  
- **Data Management:** A simple menu option to clear all transaction data with a confirmation prompt.  
- **Localized Currency:** All financial data is displayed in Indian Rupees (₹).  

## 🛠️ Technology Stack

- **Language:** Java  
- **Database:** SQLite for robust local data storage  
- **UI:** Android XML with Google's Material Design components (`MaterialCardView`, `RecyclerView`, `FloatingActionButton`)  
- **PDF Generation:** iText7 Library to create and export PDF reports  

## 🚀 Getting Started

Follow these steps to get the project up and running on your local machine.

### Prerequisites

- Android Studio installed on your computer  
- An Android device or emulator  

### Installation

1. Clone the repository or download the source code to your local machine.  
2. Open the project in Android Studio.  
3. Let Gradle sync the project. Ensure the following dependencies for PDF generation are included in your `app/build.gradle.kts` file:

```kotlin
dependencies {
    // For PDF Generation
    implementation("com.itextpdf:kernel:7.2.5")
    implementation("com.itextpdf:layout:7.2.5")

    // ... other dependencies
}
