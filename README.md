# Bursa

## Project description

Bursa is an offline Java command-line program for managing separate wallets in Philippine pesos (PHP). It records income and expenses, moves money between wallets, tracks monthly spending, and measures progress toward savings goals. The console calls wallets **pouches** and shows their combined balance as the **treasury**.

## Problem being addressed

When daily spending, organization funds, and savings share one balance, it is difficult to tell what money is available for each purpose. Users also need a way to keep records when an internet connection is unavailable.

## Project objectives

- Keep separate PHP balances and transaction histories for different purposes.
- Record income, expenses, and paired transfers while preventing overdrafts.
- Show spending against monthly budgets and progress toward savings targets.
- Preserve data locally between sessions and demonstrate object-oriented design in Java.

## Target users

Students, individuals managing several spending or savings balances, and small student organizations that need an offline record of funds.

## Team members and roles

| Member | Project role |
| --- | --- |
| Axel Gabriel | Java development |
| Jhonrius Bolano | Requirements and user workflow (proposed) |
| John Louis Aclan | Testing and demo preparation (proposed) |
| Luis Andrei Cataoang | Documentation and UML (proposed) |

## Technologies used

- Java 17 and the Java standard library, with no external runtime dependencies.
- `BigDecimal` for fixed-scale PHP amounts and `java.time` for timestamps and monthly budgets.
- Java serialization and NIO file operations for local snapshots and session locking.

## Project documents

- [Project proposal](docs/Project-Proposal.pdf)
- [UML class diagram](docs/UML-Diagram.png)

## Instructions for running the program

Install JDK 17 or newer. Bursa uses the Java standard library and stores its data locally.

The simplest way to run it is `.
un.ps1` (or `.
un.ps1 "my-ledger.dat"`). The script compiles the sources and runs them with the `java` that belongs to the same JDK as `javac`, and stops with a clear message if that JDK is older than 17. This matters when an older Java, such as Java 8, comes first on `PATH`: plain `java` then fails with `UnsupportedClassVersionError`.

To compile and run by hand, make sure both `java -version` and `javac -version` report version 17 or newer.

From the repository root in PowerShell, run:

```powershell
$sources = (Get-ChildItem -LiteralPath src -Filter '*.java').FullName
javac --release 17 -d out $sources
java -cp out Main
```

Bursa uses `bursa.dat` in the working directory by default. To open or create a different ledger, run `java -cp out Main "my-ledger.dat"`.

## Main features

| Option | What it does |
| --- | --- |
| **1** | List wallets and their current balances. |
| **2** | Create a Personal, Organization, Savings, or E-Wallet pouch. |
| **3** | Record income or an expense with an amount and category. |
| **4** | Transfer funds between two wallets. |
| **5** | View a wallet's balance, transaction history, budgets, and savings goals. |
| **6** | Set or replace a spending limit for a month in `YYYY-MM` format. |
| **7** | Open a wallet's quest board: add, remove, or reorder its stacked savings goals. |
| **8** | Show a wallet's expenses for a month, grouped by category. |
| **9** | Manage: remove an entry, rename or delete a pouch, export to CSV, set/change/remove the password. |
| **0** | Save the ledger and exit. Every change is also saved automatically. |

Create a wallet with **2**, then use **3** to record its starting funds as `INCOME`. New wallets start at PHP 0.00. When prompted for a wallet, enter its displayed number or its UUID. Set the `NO_COLOR` environment variable to disable console colors.

- **Amounts and transfers.** Enter positive amounts with up to two decimal places; commas such as `1,000` are accepted. An invalid amount, type (`I`/`E`), or month is asked again instead of cancelling the action. A blank month means the current month. Amounts above PHP 999,999,999.99 and scientific notation such as `1E+3` are rejected. Entries and transfers ask for an optional date (`YYYY-MM-DD`, blank = now); a past date is stamped at 12:00 local time so it counts in the right month, and future dates are refused. Bursa uses `BigDecimal` for exact decimal arithmetic and rejects expenses or transfers that would overdraw a wallet. A transfer creates an outgoing and an incoming entry with the same transfer ID, amount, and timestamp.
- **Coin journal.** Each entry shows the local date and time, a signed amount, and its category, or the other wallet's name for transfers. Entries are kept in date order.
- **Corrections.** **9 > Remove an entry** deletes a mistaken entry after confirmation. Removing one side of a transfer removes both sides. Removal is refused if it would leave a wallet below zero, for example removing income that was already spent.
- **Pouches.** Names must be unique, ignoring capitals. **9 > Rename** changes a name. **9 > Delete** first offers to move the remaining balance to another pouch; otherwise it warns that the balance leaves the treasury and asks for confirmation. Other pouches' transfer lines keep the deleted pouch's name, shown as `Name (deleted)`.
- **Monthly budgets.** Only expenses count toward the limit. Bursa groups them by month using the ledger's `Asia/Manila` time zone by default. A negative remaining amount shows overspending. The limit is advisory.
- **Savings goals.** Each wallet holds a stack of goals. The balance fills goal 1 first, and only the leftover flows to goal 2, and so on, so no peso counts twice. For example, PHP 700 with Laptop (500) then Trip (1000) shows Laptop 100% reached and Trip 20%. Moving a goal up the stack changes which goal fills first. Removing a goal asks for confirmation. An expense or outgoing transfer can reduce progress, starting with the last goals.
- **Local storage.** Bursa loads the ledger on startup and saves after every change, on normal exit, and at end-of-input. If a save fails, the change stays in memory and Bursa retries after the next action; on exit it offers to retry or to quit without saving after confirmation. `StorageManager` locks the data file for the session through a companion lock file, then saves by atomically replacing the previous snapshot. A corrupt or incompatible file stops startup and is preserved.
- **Password.** Ledgers are unencrypted by default. **9 > Set password** (at least 8 characters, typed twice, hidden on a real terminal) encrypts the file with AES-256-GCM using a PBKDF2 key; Bursa then asks for the password on startup and exits after 5 wrong attempts without touching the file. **There is no password recovery: a forgotten password means the ledger cannot be opened.** The password can be changed or removed with the current one.
- **CSV export.** **9 > Export to CSV** writes `bursa-export-YYYYMMDD-HHmm.csv` next to the data file with every entry of every pouch. The export is **not encrypted**, and `*.csv` is git-ignored. It is a recovery path if a future code change makes the `.dat` format unreadable.

## Sample console demo

After compiling, paste the following into PowerShell. Each quoted value is one response to a Bursa prompt. The demo uses a fresh file in your temporary directory, so wallet numbers start at 1.

```powershell
$demoFile = Join-Path ([IO.Path]::GetTempPath()) "bursa-demo-$([guid]::NewGuid()).dat"
$month = [DateTime]::UtcNow.AddHours(8).ToString('yyyy-MM') # Current month in Manila

$demoInput = @(
    '2', 'Daily spending', '1'           # Create wallet 1 (Personal)
    '2', 'Emergency fund', '3'           # Create wallet 2 (Savings)
    '3', '1', 'INCOME', '1000', 'Salary', ''  # Record income in wallet 1 (blank date = now)
    '3', '1', 'EXPENSE', '125.50', 'Food', ''
    '4', '1', '2', '250', ''                  # Transfer from wallet 1 to wallet 2
    '6', '1', $month, '300'              # Set wallet 1's monthly budget
    '7', '2', '1', 'Emergency fund', '500' # Add a savings goal to wallet 2's quest board
    '5', '1'                            # Inspect wallet 1
    '5', '2'                            # Inspect wallet 2
    '8', '1', ''                        # Wallet 1's spending by category this month
    '9', '0'                            # Open the Manage menu, then go back
    '0'                                 # Save and exit
)

$demoInput | java -cp out Main $demoFile
```

| What to look for | Expected result |
| --- | --- |
| Daily spending balance | PHP 624.50 |
| Daily spending budget | PHP 125.50 spent, PHP 174.50 remaining |
| Emergency fund balance | PHP 250.00 |
| Emergency fund goal | 50.00% of PHP 500.00 |
| Harvest report for Daily spending | Food PHP 125.50, total PHP 125.50 |

To reopen the saved demo, run `java -cp out Main $demoFile` in the same PowerShell session.

## Sample screenshots

The images show console output captured from the sample demo above.

**Main menu**

![Bursa main menu with two pouches, a PHP 874.50 treasury, and options 0 to 9](screenshots/Main-Menu.png)

**Wallet inspection**

![Bursa wallet inspection showing the daily spending budget, a readable coin journal, and emergency fund savings progress](screenshots/Wallet-Inspection.png)

**Harvest report**

![Bursa harvest report listing Daily spending expenses by category for the month](screenshots/Harvest-Report.png)

**Manage menu**

![Bursa manage menu with remove entry, rename, delete, export, and password options](screenshots/Manage-Menu.png)

## OOP concepts demonstrated

### Encapsulation

[Wallet.java](src/Wallet.java) keeps the balance, history, budgets, and goal stack in private fields. `getHistory()` and `getBudgets()` return unmodifiable snapshots, so callers cannot edit those collections directly. In the normal program flow, [LedgerService.java](src/LedgerService.java) validates operations before calling the wallet's package-private methods such as `append()`, `remove()`, and `rename()`. For example, `transfer()` checks both wallets and the available funds before it records either entry, and `removeTransaction()` checks that no wallet would go below zero before it removes both halves of a transfer.

### Abstraction

[LedgerStorage.java](src/LedgerStorage.java) defines the persistence operations `load()`, `save()`, and `close()`. Code that uses this interface can work with a ledger without handling file locks, Java serialization, encryption, or snapshot replacement. [StorageManager.java](src/StorageManager.java) handles those details. [Money.java](src/Money.java) hides amount rules (two decimals, positive, at most PHP 999,999,999.99, no scientific notation) behind `parse()` and `positive()`. The console follows the same principle when it calls `LedgerService.transfer()` to move funds through one operation.

### Inheritance

`LedgerStorage` uses `extends AutoCloseable` to inherit Java's resource-closing contract. `StorageManager` implements that interface and supplies `close()`, which releases the session lock and closes its file channel. [Main.java](src/Main.java) uses try-with-resources so Java calls `close()` when the session ends. `StorageManager.WrongPasswordException` extends `IOException`, so it inherits the standard I/O error contract while naming one specific failure. The four wallet categories are values of the [WalletType.java](src/WalletType.java) enum and share the same `Wallet` class.

### Polymorphism

An interface reference such as `LedgerStorage storage = new StorageManager(file)` can call `storage.save(ledger)`, and Java dispatches the call to the `StorageManager` implementation. Exceptions are polymorphic too: when the console unlocks an encrypted ledger, it catches `WrongPasswordException` to count attempts, while every other storage failure is handled by the general `catch (IOException e)` in `Main`. Bursa also uses method overriding in [Transaction.java](src/Transaction.java): `Transaction.toString()` overrides `Object.toString()` to describe an entry with its timestamp, type, amount, category, and transfer references.

## Source layout

| Source | Responsibility |
| --- | --- |
| [Main.java](src/Main.java), [ConsoleUI.java](src/ConsoleUI.java) | Read input, display the themed menus, present wallet details and reports, autosave, and export CSV. |
| [LedgerService.java](src/LedgerService.java) | Create, rename, and delete wallets; validate transactions, transfers, entry removal, budgets, and goals. |
| [Wallet.java](src/Wallet.java), [WalletType.java](src/WalletType.java) | Track each wallet's identity, category, balance, history, budget limits, and goal. |
| [Transaction.java](src/Transaction.java), [TransactionType.java](src/TransactionType.java), [Money.java](src/Money.java) | Represent ledger entries and validate monetary amounts. |
| [MonthlyBudget.java](src/MonthlyBudget.java), [SavingsGoal.java](src/SavingsGoal.java) | Calculate the remaining budget and progress toward a savings target. |
| [LedgerStorage.java](src/LedgerStorage.java), [StorageManager.java](src/StorageManager.java) | Define the persistence contract and implement locked, optionally encrypted local file storage. |
| [LedgerTest.java](src/LedgerTest.java) | Dependency-free regression checks. |
| [run.ps1](run.ps1) | Compile and run with JDK 17 or newer. |

## Run the regression checks

```powershell
$sources = (Get-ChildItem -LiteralPath src -Filter '*.java').FullName
javac --release 17 -Xlint:all -d out $sources
java -cp out LedgerTest
```

If `java` on `PATH` is older than 17, run the last line with the `java.exe` from the same folder as `javac`.

[LedgerTest.java](src/LedgerTest.java) checks wallet balances, linked transfers, rejected transactions, monthly budget boundaries, savings progress, goal stacking and reordering, category totals, input limits, unique and renamed wallet names, backdated entries, entry removal, wallet deletion, readable journal lines, CSV escaping, storage, encryption, tamper detection, and wrong-password handling.

## Known limitations

- Bursa handles Philippine pesos and stores data on one device. Only one session can open a ledger file at a time.
- The ledger is unencrypted until a password is set, and a forgotten password cannot be recovered. CSV exports are never encrypted.
- Budget limits are advisory and apply per wallet, so spending from a wallet without a budget is not counted. Savings goal progress comes from the wallet balance, so any income or incoming transfer counts toward the goal stack.
- Removing an entry deletes it without an audit trail. An entry can be removed, but not edited in place.
- There is no import: CSV export is one-way.

## Future improvements

- Add a reversal workflow that keeps an audit trail, for organization wallets.
- Add CSV import and a user-controlled backup and restore workflow.
- Add a command to delete a monthly budget.

## Project contributors

- [Axel Gabriel (axelgabriel28)](https://github.com/axelgabriel28) is the contributor recorded in the repository's Git history.
- Jhonrius Bolano, John Louis Aclan, and Luis Andrei Cataoang are Bursa team members. See the proposed assignments under [Team members and roles](#team-members-and-roles).
