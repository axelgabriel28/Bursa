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

## Main features

| Option | What it does |
| --- | --- |
| **1** | List wallets and their current balances. |
| **2** | Create a Personal, Organization, Savings, or E-Wallet pouch. |
| **3** | Record income or an expense with an amount and category. |
| **4** | Transfer funds between two wallets. |
| **5** | View a wallet's balance, transaction history, budgets, and savings goal. |
| **6** | Set or replace a spending limit for a month in `YYYY-MM` format. |
| **7** | Set or replace a wallet's savings goal. |
| **8** | Deletion mode: delete a wallet, a journal entry, a monthly budget, a savings goal, or all saved data. |
| **0** | Save the ledger and exit. |

Create a wallet with **2**, then use **3** to record its starting funds as `INCOME`. New wallets start at PHP 0.00. When prompted for a wallet, enter its displayed number or its UUID. Set the `NO_COLOR` environment variable to disable console colors.

- **Amounts and transfers.** Enter positive amounts with up to two decimal places. Bursa uses `BigDecimal` for exact decimal arithmetic and rejects expenses or transfers that would overdraw a wallet. A transfer creates an outgoing and an incoming entry with the same transfer ID, amount, and timestamp.
- **Monthly budgets.** Only expenses count toward the limit. Bursa groups them by month using the ledger's `Asia/Manila` time zone by default. A negative remaining amount shows overspending. The limit is advisory.
- **Savings goals.** Each wallet has one active goal. Progress uses the current wallet balance and is displayed up to 100%. An expense or outgoing transfer can reduce progress.
- **Deletion mode.** Option **8** opens the *Compost bin*. Every deletion asks you to type `DELETE` (or `DELETE ALL` to wipe every wallet). Anything else cancels. Deleting a wallet discards its balance, history, budgets, and goal. Other wallets keep their side of past transfers. Deleting a journal entry reverses its effect on the balance. A transfer is deleted from both wallets, and Bursa rejects a deletion that would make a balance negative. Deletions become permanent when Bursa saves on exit.
- **Local storage.** Bursa loads the ledger on startup and saves on normal exit or end-of-input. `StorageManager` locks the data file for the session through a companion lock file, then saves by atomically replacing the previous snapshot. A corrupt or incompatible file stops startup and is preserved. The snapshot is unencrypted.

## Technologies used

- Java 17 and the Java standard library, with no external runtime dependencies.
- `BigDecimal` for fixed-scale PHP amounts and `java.time` for timestamps and monthly budgets.
- Java serialization and NIO file operations for local snapshots and session locking.

## Team members and roles

| Member | Project role |
| --- | --- |
| Axel Gabriel | Java development |
| Jhonrius Bolano | Requirements and user workflow (proposed) |
| John Louis Aclan | Testing and demo preparation (proposed) |
| Luis Andrei Cataoang | Documentation and UML (proposed) |

## OOP concepts demonstrated

Each concept below shows a short excerpt from the source code, followed by what it does in Bursa.

### Encapsulation

```java
public final class Wallet implements Serializable {
    private BigDecimal balance = new BigDecimal("0.00");
    private final ArrayList<Transaction> history = new ArrayList<>();
    private SavingsGoal savingsGoal;

    public BigDecimal getBalance() { return balance; }
    public List<Transaction> getHistory() { return List.copyOf(history); }

    void append(Transaction transaction) {
        balance = balance.add(transaction.signedAmount());
        history.add(transaction);
    }
}
```

[Wallet.java](src/Wallet.java) keeps the balance, history, budgets, and savings goal in private fields. Other classes can read them through getters, but `getHistory()` returns an unmodifiable copy, so no caller can add or remove entries directly. The methods that change a wallet, such as `append()` and `remove()`, are package-private. Only [LedgerService.java](src/LedgerService.java) calls them, after it validates the operation. For example, `transfer()` checks both wallets and the available funds before it records either entry.

### Abstraction

```java
public interface LedgerStorage extends AutoCloseable {
    LedgerService load() throws IOException;
    void save(LedgerService ledger) throws IOException;
    @Override void close() throws IOException;
}
```

[LedgerStorage.java](src/LedgerStorage.java) states *what* storage must do (load, save, close) without saying *how*. [StorageManager.java](src/StorageManager.java) hides the details: file locks, Java serialization, size limits, and atomic replacement of the save file. `LedgerService` works the same way for the console. `Main` calls `ledger.transfer(source, destination, amount)` and never touches the two transaction entries a transfer creates.

### Inheritance

```java
public interface LedgerStorage extends AutoCloseable { ... }
public final class StorageManager implements LedgerStorage { ... }
```

`LedgerStorage` inherits Java's resource-closing contract from `AutoCloseable`, and `StorageManager` inherits it in turn by implementing `LedgerStorage`. That is why [Main.java](src/Main.java) can open storage in a try-with-resources block. Java calls `close()` automatically when the session ends, which releases the file lock. The four wallet categories are values of the [WalletType.java](src/WalletType.java) enum and share one `Wallet` class, instead of four near-identical subclasses.

### Polymorphism

```java
@Override public String toString() {
    return timestamp + " | " + type + " | " + amount + " | " + category
            + (transferId == null ? "" : " | transfer=" + transferId
            + " | wallet=" + counterpartyWalletId);
}
```

[Transaction.java](src/Transaction.java) overrides `Object.toString()`. When `Main` prints a wallet's history with `System.out::println`, Java calls this version and shows the timestamp, type, amount, category, and any transfer references. Storage is polymorphic too. A `LedgerStorage` reference can call `save(ledger)`, and Java runs the `StorageManager` implementation.

### Exception handling

```java
static BigDecimal positive(BigDecimal value) {
    BigDecimal result = amount(value);
    if (result.signum() <= 0) throw new IllegalArgumentException("Amount must be positive.");
    return result;
}
```

Invalid input throws an exception instead of corrupting data. [Money.java](src/Money.java) rejects zero, negative, and over-precise amounts. `LedgerService` rejects overdrafts, unknown wallets, and deletions that would make a balance negative. `Main` catches these exceptions, shows an "Oops!" message, and returns to the menu. Storage errors are reported as `IOException`, and a damaged save file is left untouched.

## Program structure

**Main**
- **Role:** Entry point and menu loop.
- **Responsibilities:** Opens storage, loads the ledger, reads menu choices, runs deletion mode, and saves on exit.
- **Relationships:** Uses `LedgerService`, `StorageManager`, and `ConsoleUI`.

**ConsoleUI**
- **Role:** Draws the adventure-themed screens.
- **Responsibilities:** Borders, titles, the main and deletion menus, progress bars, and notices. Strips control characters from user-entered names.

**LedgerService**
- **Role:** The only class that changes ledger data.
- **Responsibilities:** `createWallet()`, `addTransaction()`, `transfer()`, `setBudget()`, `setSavingsGoal()`, `deleteWallet()`, `deleteTransaction()`, `deleteBudget()`, `deleteSavingsGoal()`, `deleteAllWallets()`.
- **Relationships:** Has many `Wallet` objects.

**Wallet**
- **Role:** One pouch of money.
- **Data:** ID, name, `WalletType`, balance, transaction history, monthly budgets, savings goal.
- **Responsibilities:** `expensesFor(month)`, and keeping the balance in step with the history.
- **Relationships:** Has many `Transaction` and `MonthlyBudget` objects, and at most one `SavingsGoal`.

**Transaction**
- **Role:** One immutable journal entry.
- **Data:** ID, timestamp, `TransactionType`, amount, category, and for transfers the transfer ID and the other wallet's ID.
- **Responsibilities:** `signedAmount()` and `toString()`.

**MonthlyBudget** and **SavingsGoal**
- **Role:** Spending limit for one month, and a savings target.
- **Responsibilities:** `remaining(spent)`, `progressPercent(balance)`, and `isReached(balance)`.

**Money**
- **Role:** Validates peso amounts: required, positive, and at most two decimal places.

**LedgerStorage** and **StorageManager**
- **Role:** Persistence contract and its file-based implementation.
- **Responsibilities:** `load()`, `save()`, and `close()`, with session locking and atomic saves.

**WalletType** and **TransactionType**
- **Role:** Enums for `PERSONAL`, `ORGANIZATION`, `SAVINGS`, `E_WALLET`, and for `INCOME`, `EXPENSE`, `TRANSFER_IN`, `TRANSFER_OUT`.

**LedgerTest**
- **Role:** Dependency-free regression checks (see [Run the regression checks](#run-the-regression-checks)).

The [UML class diagram](docs/UML-Diagram.png) shows these relationships.

## Instructions for running the program

### Prerequisites

1. Install **JDK 17 or newer**.
2. Open a terminal and check both commands:

   ```bash
   java -version
   javac -version
   ```

   Both should report version 17 or newer. If you see `'java' is not recognized`, the JDK is not installed or not on your `PATH`.

### Get the code

3. On the repository page, click the green **Code** button, then **Download ZIP**. You can also clone it with `git clone https://github.com/axelgabriel28/Bursa.git`.
4. Extract the ZIP and open a terminal in the extracted `Bursa` folder (the one that contains `src`).

### Compile and run

5. **Windows (PowerShell):**

   ```powershell
   $sources = (Get-ChildItem -LiteralPath src -Filter '*.java').FullName
   javac --release 17 -d out $sources
   java -cp out Main
   ```

   **macOS or Linux:**

   ```bash
   javac --release 17 -d out src/*.java
   java -cp out Main
   ```

   **VS Code:** open the `Bursa` folder, open `src/Main.java`, and click **Run** above `main`.

Bursa saves to `bursa.dat` in the folder you run it from. To open or create a different ledger, add a file name: `java -cp out Main "my-ledger.dat"`. Set the `NO_COLOR` environment variable to turn off console colors.

### How to navigate the program

1. **Village square (main menu).** It shows the treasury, which is the total of all wallets. Type an option number and press Enter.
2. **Create a pouch first.** Choose **2**, type a name, then pick a type. New pouches start at PHP 0.00.
3. **Add money.** Choose **3**, pick the pouch, type `INCOME`, then an amount and a category. Use `EXPENSE` to record spending.
4. **Choosing a pouch.** Whenever Bursa asks for a pouch, it lists them. Type the number shown, or the wallet's ID.
5. **Inspect.** Choose **5** to see a pouch's balance, budgets, savings progress, and full journal.
6. **Deletion mode.** Choose **8**, pick what to delete, then type `DELETE` to confirm (`DELETE ALL` for option 5). Anything else cancels.
7. **Save and exit.** Choose **0**. Bursa also saves if input ends.

## Sample console demo

After compiling, paste the following into PowerShell to try every main feature at once. Each quoted value is one response to a Bursa prompt. The demo uses a fresh file in your temporary directory, so wallet numbers start at 1.

```powershell
$demoFile = Join-Path ([IO.Path]::GetTempPath()) "bursa-demo-$([guid]::NewGuid()).dat"
$month = [DateTime]::UtcNow.AddHours(8).ToString('yyyy-MM') # Current month in Manila

$demoInput = @(
    '2', 'Daily spending', '1'           # Create wallet 1 (Personal)
    '2', 'Emergency fund', '3'           # Create wallet 2 (Savings)
    '3', '1', 'INCOME', '1000', 'Salary' # Record income in wallet 1
    '3', '1', 'EXPENSE', '125.50', 'Food'
    '4', '1', '2', '250'                 # Transfer from wallet 1 to wallet 2
    '6', '1', $month, '300'              # Set wallet 1's monthly budget
    '7', '2', 'Emergency fund', '500'    # Set wallet 2's savings goal
    '5', '1'                            # Inspect wallet 1
    '5', '2'                            # Inspect wallet 2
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

To reopen the saved demo, run `java -cp out Main $demoFile` in the same PowerShell session.

## Run the regression checks

```powershell
$sources = (Get-ChildItem -LiteralPath src -Filter '*.java').FullName
javac --release 17 -Xlint:all -d out $sources
java -cp out LedgerTest
```

[LedgerTest.java](src/LedgerTest.java) checks wallet balances, linked transfers, rejected transactions, monthly budget boundaries, savings progress, deletion mode, and storage behavior.

## Sample screenshots

These screenshots show real console output from the [sample demo](#sample-console-demo) data.

**1. Main menu**\
The village square, with the treasury, wallet count, and every option.

![Bursa main menu with two pouches, a PHP 874.50 treasury, and option 8 for deletion mode](screenshots/Main-Menu.png)

**2. Wallet inspection**\
Balance, monthly budget, savings progress bar, and the coin journal of each pouch.

![Bursa wallet inspection showing the daily spending budget and emergency fund savings progress](screenshots/Wallet-Inspection.png)

**3. Deletion mode**\
The compost bin lists everything that can be deleted.

![Bursa deletion mode menu with five deletion options](screenshots/Deletion-Mode.png)

**4. Deleting a journal entry**\
After `DELETE` is typed, the PHP 125.50 food expense is removed and the balance goes back up from PHP 624.50 to PHP 750.00.

![Bursa deleting an expense entry and showing the new balance of PHP 750.00](screenshots/Delete-Journal-Entry.png)

**5. Cancelling a deletion**\
Bursa explains what would be lost. Typing anything other than `DELETE` cancels.

![Bursa cancelling a wallet deletion after a warning that the balance would be discarded](screenshots/Delete-Cancelled.png)

## Project documents

- [Project proposal](docs/Project-Proposal.pdf)
- [UML class diagram](docs/UML-Diagram.png)

## Known limitations

- Bursa handles Philippine pesos and stores data on one device. The snapshot is unencrypted and only one session can open a ledger file at a time.
- Budget limits are advisory. Each wallet can hold one active savings goal.
- Deleting a journal entry removes it permanently rather than recording a reversal, so no audit trail remains. Deleting a wallet leaves other wallets' transfer entries pointing to a wallet ID that no longer exists.
- The console cannot edit recorded transactions or export data.

## Future improvements

- Add a transaction reversal workflow that keeps an audit trail instead of permanently deleting entries.
- Add CSV export and a user-controlled backup and restore workflow.
- Add spending summaries by category and month.

## Project contributors

- [Axel Gabriel (axelgabriel28)](https://github.com/axelgabriel28) is the contributor recorded in the repository's Git history.
- Jhonrius Bolano, John Louis Aclan, and Luis Andrei Cataoang are Bursa team members. See the proposed assignments under [Team members and roles](#team-members-and-roles).
