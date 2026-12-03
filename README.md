<h1 align="center">
  <img src="docs/Banner.png" alt="Bursa: the little ledger adventure" width="100%">
</h1>

<p align="center">
  <strong>An offline Java ledger for separate peso balances.</strong><br>
  Open it as a turnip farm, or run it in the terminal.
</p>

## Project description

Bursa: A Localized Multi Ledger Financial Management System, is an offline Java program for managing separate wallets in Philippine pesos (PHP). It includes a farm-themed desktop GUI and a command-line interface. It records income and expenses, moves money between wallets, tracks monthly spending, and measures progress toward savings goals. Bursa calls wallets **pouches** and shows their combined balance as the **treasury**.

## Problem being addressed

When daily spending, organization funds, and savings share one balance, it is difficult to tell what money is available for each purpose. Users also need a way to keep records when an internet connection is unavailable.

## Project objectives

- Keep separate PHP balances and transaction histories for different purposes.
- Record income, expenses, and paired transfers while preventing overdrafts.
- Show spending against monthly budgets and progress toward savings targets.
- Preserve data locally between sessions and demonstrate object-oriented design in Java.
- Offer the same ledger through a command-line interface and a friendly desktop GUI.

## Target users

Students, individuals managing several spending or savings balances, and small student organizations that need an offline record of funds.

## Team members and roles

| Member | Project role |
| --- | --- |
| Axel Gabriel | Java development |
| John Louis T. Aclan | Documentation and UML diagram |
| Jhon Rius M. Bolaño | Requirements and user workflow |
| Louis Andrei D. Catapang | Testing and demo preparation |

## Technologies used

- Java 17 and the Java standard library, with no external runtime dependencies.
- Swing and AWT for the desktop GUI, with pixel art drawn in code and sound effects computed in code and played through `javax.sound.sampled`.
- The Jersey 15 pixel font, bundled with the GUI under the [SIL Open Font License](src%20%28gui%29/fonts/OFL.txt).
- `BigDecimal` for fixed-scale PHP amounts and `java.time` for timestamps and monthly budgets.
- Java serialization and NIO file operations for local snapshots and session locking.
- `javax.crypto` (AES-256-GCM and PBKDF2) for optional password encryption.

## Project documents

- [Project proposal](docs/Project-Proposal.pdf)
- [UML class diagram](docs/UML-Diagram.png)

## Instructions for running the program

Install JDK 17 or newer. Bursa uses the Java standard library and stores its data locally.

### Desktop GUI

Run this from the repository root in PowerShell.

```powershell
& ".\src (gui)\run.ps1"
```

Choose **Start farming**, then use the hotbar or the number keys. They are described under [Desktop GUI features](#desktop-gui-features).

Both interfaces use `bursa.dat` in the project folder by default. Close the current session before opening the same ledger in the other interface. To open a different ledger in the GUI, run `& ".\src (gui)\run.ps1" "my-ledger.dat"`.

### Command-line interface

Run `.\run.ps1` or pass a ledger path with `.\run.ps1 "my-ledger.dat"`. Both launch scripts compile the sources and use the `java` executable from the same JDK as `javac`. This avoids `UnsupportedClassVersionError` when an older `java` comes first on `PATH`.

### Compile and run by hand

Make sure both `java -version` and `javac -version` report version 17 or newer. From the repository root in PowerShell, run this for the console:

```powershell
$sources = (Get-ChildItem -LiteralPath src -Filter '*.java').FullName
javac --release 17 -d out $sources
java -cp out Main
```

Or run this for the GUI. The class path includes `src (gui)` because the font is loaded from there.

```powershell
$sources = (Get-ChildItem -LiteralPath 'src', 'src (gui)' -Filter '*.java').FullName
javac --release 17 -d out $sources
java -cp "out;src (gui)" BursaGui
```

Both use `bursa.dat` in the working directory by default. To open or create a different ledger, add its path at the end, for example `java -cp out Main "my-ledger.dat"`.

## Desktop GUI features

Every pouch is a turnip plot on a farm. Click a plot to inspect it, or pick a place on the hotbar.

| Key | Place | What it does |
| --- | --- | --- |
| **1** | Satchel | The farm: every pouch with its balance, and a free plot for a new one. |
| **2** | New pouch | Create a Personal, Organization, Savings, or E-Wallet pouch. |
| **3** | Journal | Record income or an expense. The form stays open for the next entry. |
| **4** | Courier | Transfer funds between two pouches. |
| **5** | Inspect | See a pouch's balance, current budget, goals reached, and history (newest first). Remove an entry, or rename or delete the pouch. |
| **6** | Rations | Set, replace, or remove the spending limit for a month, and see every limit against the spending. |
| **7** | Quests | Add, remove, or reorder a pouch's stacked savings goals. |
| **8** | Harvest | Show a pouch's expenses for a month by category, largest first. |
| **9** | Toolshed | Export to CSV, set, change, or remove the password, and turn animation and sound on or off. |
| **0** | Rest | Save and quit, after a confirmation. |

Number keys work whenever you are not typing in a field. **Esc** returns to the farm, **Tab** moves between controls, and **Enter** presses the main button.

- **Growing turnips.** A pouch without coins is bare soil. Its turnips sprout with the first coins, turn leafy when a third of its savings goals is filled (or when it has no goals), and ripen when every goal is reached. A red **Over ration** tag marks a pouch that has spent more than this month's budget.
- **Sprout.** The mascot reports the result of every change. A refused change stays on screen with the reason beside the form, and nothing you typed is lost.
- **Saved or Not saved.** The sign in the top-right corner shows whether the latest change has reached the file.
- **Sound effects.** Each kind of action has its own retro sound: planting a pouch, income, expenses, deliveries, budgets, quests, reaching a goal, reordering, removing, renaming, locking, unlocking, exporting, questions, and mistakes. Sprout also babbles while talking. Every sound has a matching text, so the GUI is fully usable without sound.
- **Settings.** The animation and sound switches are remembered for your user account by Java's `Preferences`, not in the ledger file.

## Console features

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
| **9** | Manage: remove an entry, rename or delete a pouch, delete a monthly budget, export to CSV, set/change/remove the password. |
| **0** | Save the ledger and exit. Every change is also saved automatically. |

Create a wallet with **2**, then use **3** to record its starting funds as `INCOME`. New wallets start at PHP 0.00. When prompted for a wallet, enter its displayed number or its UUID. Set the `NO_COLOR` environment variable to disable console colors.

## Ledger rules

Both interfaces use the same classes, so the same rules apply. Paths such as **9 > Rename** refer to the console menu.

- **Amounts and transfers.** Enter positive amounts with up to two decimal places; commas are accepted only between thousands, as in `1,000`, so `99,50` is refused. After an invalid amount, type (`I`/`E`), or month, the console asks again and the GUI shows the reason beside the form. In the console, a blank month means the current month. Amounts above PHP 999,999,999.99 and scientific notation such as `1E+3` are rejected. Entries and transfers ask for an optional date (`YYYY-MM-DD`, blank = now); a past date is stamped at 12:00 local time so it counts in the right month, and future dates and dates with a sign such as `-2026-11-28` are refused. Bursa uses `BigDecimal` for exact decimal arithmetic and rejects expenses or transfers that would overdraw a wallet. A transfer creates an outgoing and an incoming entry with the same transfer ID, amount, and timestamp.
- **Coin journal.** Each entry shows the local date and time, a signed amount, and its category, or the other wallet's name for transfers. Entries are kept in date order.
- **Corrections.** **9 > Remove an entry**, or **Remove entry** under **Inspect** in the GUI, deletes a mistaken entry after confirmation. Removing one side of a transfer removes both sides. Removal is refused if it would leave a wallet below zero, for example removing income that was already spent.
- **Pouches.** Names must be unique, ignoring capitals. Pouch names, goal names, and categories can use any letters or symbols, but need at least one visible character and cannot contain tabs or control characters. **9 > Rename** changes a name and **9 > Delete** removes a pouch; the GUI has both under **Inspect**. Deleting first offers to move the remaining balance to another pouch; otherwise it warns that the balance leaves the treasury and asks for confirmation. Other pouches' transfer lines keep the deleted pouch's name, shown as `Name (deleted)`.
- **Monthly budgets.** Only expenses count toward the limit. Bursa groups them by month using the ledger's `Asia/Manila` time zone by default. The console shows overspending as a negative remaining amount, and the GUI shows how much is over. The limit is advisory. **9 > Delete a monthly budget**, or **Remove** under **Rations** in the GUI, deletes one month's limit after confirmation. The expenses it tracked stay in the journal.
- **Savings goals.** Each wallet holds a stack of goals. The balance fills goal 1 first, and only the leftover flows to goal 2, and so on, so no peso counts twice. For example, PHP 700 with Laptop (500) then Trip (1000) shows Laptop 100% reached and Trip 20%. Moving a goal up the stack changes which goal fills first. Removing a goal asks for confirmation. An expense or outgoing transfer can reduce progress, starting with the last goals.
- **Local storage.** Bursa loads the ledger on startup and saves after every change, on normal exit, and at end-of-input. If a save fails, the change stays in memory and Bursa retries after the next action; on exit it offers to retry or to quit without saving after confirmation (the GUI also offers to keep playing). `StorageManager` locks the data file for the session through a companion lock file, then saves by atomically replacing the previous snapshot. A corrupt or incompatible file stops startup and is preserved.
- **Password.** Ledgers are unencrypted by default. **9 > Set password**, or the GUI's **Toolshed** (at least 8 characters, typed twice, hidden on a real terminal and in the GUI) encrypts the file with AES-256-GCM using a PBKDF2 key; Bursa then asks for the password on startup and exits after 5 wrong attempts without touching the file. **There is no password recovery: a forgotten password means the ledger cannot be opened.** The password can be changed or removed with the current one.
- **CSV export.** **9 > Export to CSV**, or the GUI's **Toolshed**, writes `bursa-export-YYYYMMDD-HHmm.csv` next to the data file with every entry of every pouch. The export is **not encrypted**, and `*.csv` is git-ignored. It is a recovery path if a future code change makes the `.dat` format unreadable.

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

[Console]::InputEncoding = [Text.UTF8Encoding]::new($false) # Keeps a hidden byte-order mark out of the first answer
$demoInput | java -cp out Main $demoFile
```

| What to look for | Expected result |
| --- | --- |
| Daily spending balance | PHP 624.50 |
| Daily spending budget | PHP 125.50 spent, PHP 174.50 remaining |
| Emergency fund balance | PHP 250.00 |
| Emergency fund goal | 50.00% of PHP 500.00 |
| Harvest report for Daily spending | Food PHP 125.50, total PHP 125.50 |

To reopen the saved demo, run `java -cp out Main $demoFile` in the same PowerShell session, or `& ".\src (gui)\run.ps1" $demoFile` to see it as a farm.

## Sample screenshots

All images show the ledger created by the sample demo above.

### Desktop GUI

**Title screen**

![Bursa title screen with turnip-colored letters above a field of turnips and a Start farming button](screenshots/GUI-Title.png)

**Farm**

![Farm with plots for Daily spending, PHP 624.50, and Emergency fund, PHP 250.00, a free plot, Sprout's dialogue box, and the hotbar](screenshots/GUI-Farm.png)

**Coin journal**

![Coin journal form with pouch, expense or income, amount, category, and date](screenshots/GUI-Coin-Journal.png)

**Inspect pouch**

![Daily spending with its balance, remaining budget, rename and delete buttons, and its history, newest first](screenshots/GUI-Inspect-Pouch.png)

**Monthly rations**

![Monthly rations showing PHP 174.50 left of PHP 300.00 for Daily spending, with a Remove button](screenshots/GUI-Monthly-Rations.png)

**Quest board**

![Quest board showing the Emergency fund goal at 50 percent of PHP 500.00](screenshots/GUI-Quest-Board.png)

**Harvest report**

![Harvest report listing Food, PHP 125.50, as all of the month's spending](screenshots/GUI-Harvest-Report.png)

**Toolshed**

![Toolshed with password fields, CSV export, and the animation and sound switches](screenshots/GUI-Toolshed.png)

### Console

**Main menu**

![Bursa main menu with two pouches, a PHP 874.50 treasury, and options 0 to 9](screenshots/Main-Menu.png)

**Wallet inspection**

![Bursa wallet inspection showing the daily spending budget, a readable coin journal, and emergency fund savings progress](screenshots/Wallet-Inspection.png)

**Harvest report**

![Bursa harvest report listing Daily spending expenses by category for the month](screenshots/Harvest-Report.png)

**Manage menu**

![Bursa manage menu with remove entry, rename, delete, export, password, and delete budget options](screenshots/Manage-Menu.png)

## OOP concepts demonstrated

The code samples below are shortened from the project's own classes. `// ...` marks omitted code.

### Encapsulation

[Wallet.java](src/Wallet.java) keeps the balance, history, budgets, and goal stack in private fields. `getHistory()` and `getBudgets()` return unmodifiable snapshots, so callers cannot edit those collections directly. In the normal program flow, [LedgerService.java](src/LedgerService.java) validates operations before calling the wallet's package-private methods such as `append()`, `remove()`, and `rename()`. For example, `transfer()` checks both wallets and the available funds before it records either entry, and `removeTransaction()` checks that no wallet would go below zero before it removes both halves of a transfer.

```java
public final class Wallet implements Serializable {
    private String name;
    private BigDecimal balance = new BigDecimal("0.00");
    private final ArrayList<Transaction> history = new ArrayList<>();
    // ...

    public BigDecimal getBalance() { return balance; }
    public List<Transaction> getHistory() { return List.copyOf(history); }

    void rename(String newName) {
        name = Text.required(newName, "Wallet name");
    }
    // ...
}
```

### Abstraction

[LedgerStorage.java](src/LedgerStorage.java) defines the persistence operations `load()`, `save()`, and `close()`. Code that uses this interface can work with a ledger without handling file locks, Java serialization, encryption, or snapshot replacement. [StorageManager.java](src/StorageManager.java) handles those details. [Money.java](src/Money.java) hides amount rules (two decimals, positive, at most PHP 999,999,999.99, no scientific notation) behind `parse()` and `positive()`. Both interfaces follow the same principle when they call `LedgerService.transfer()` to move funds through one operation. In the GUI, the abstract class [Screen.java](src%20%28gui%29/Screen.java) hides layout, focus, and error display, so a screen only lists its fields with `put()` and its main action with `submit()`.

```java
public interface LedgerStorage extends AutoCloseable {
    LedgerService load() throws IOException;
    void save(LedgerService ledger) throws IOException;
    @Override void close() throws IOException;
}
```

### Inheritance

`LedgerStorage` uses `extends AutoCloseable` to inherit Java's resource-closing contract. `StorageManager` implements that interface and supplies `close()`, which releases the session lock and closes its file channel. [Main.java](src/Main.java) uses try-with-resources so Java calls `close()` when the session ends. `StorageManager.WrongPasswordException` extends `IOException`, so it inherits the standard I/O error contract while naming one specific failure. The four wallet categories are values of the [WalletType.java](src/WalletType.java) enum and share the same `Wallet` class.

The GUI has a class hierarchy of its own. [BursaGui.java](src%20%28gui%29/BursaGui.java) and `Screen` extend Swing's `JPanel`. Eight screens, such as [EntryScreen.java](src%20%28gui%29/EntryScreen.java) and [QuestScreen.java](src%20%28gui%29/QuestScreen.java), extend `Screen` and inherit its parchment board, pouch selector, date rule, and error line.

```java
abstract class Screen extends JPanel {
    final BursaGui game;
    // ...

    Screen(BursaGui game, Place place) {
        super(null);
        this.game = game;
        // ...
    }

    void put(int column, int row, int span, String label, JComponent control) {
        // ...
    }
    // ...
}

final class EntryScreen extends Screen {
    EntryScreen(BursaGui game) {
        super(game, Place.ENTRY);
        // ...
        put(0, 0, 1, "Pouch", pouch(false)); // put() and pouch() are inherited from Screen.
        // ...
    }
}
```

### Polymorphism

An interface reference such as `LedgerStorage storage = new StorageManager(file)` can call `storage.save(ledger)`, and Java dispatches the call to the `StorageManager` implementation. Exceptions are polymorphic too: when the console unlocks an encrypted ledger, it catches `WrongPasswordException` to count attempts, while every other storage failure is handled by the general `catch (IOException e)` in `Main`. Bursa also uses method overriding in [Transaction.java](src/Transaction.java): `Transaction.toString()` overrides `Object.toString()` to describe an entry with its timestamp, type, amount, category, and transfer references.

In the GUI, [Place.java](src%20%28gui%29/Place.java) builds a different screen for each hotbar slot, and `BursaGui.open()` shows any of them as a `JComponent` without knowing which one it is. The buttons and panels override `paintComponent()` to draw their pixel frames. [GuiTest.java](src%20%28gui%29/GuiTest.java) overrides `ask()` and `emit()` to answer dialogs and to record sounds instead of playing them.

```java
public final class StorageManager implements LedgerStorage {
    // ...
    @Override public LedgerService load() throws IOException { return load(null); }

    public synchronized void save(LedgerService ledger) throws IOException {
        // ...
    }

    @Override public synchronized void close() throws IOException {
        try { lock.release(); } finally { lockChannel.close(); }
    }
}

public final class Transaction implements Serializable {
    // ...
    @Override public String toString() {
        return timestamp + " | " + type + " | " + amount + " | " + category
                + (transferId == null ? "" : " | transfer=" + transferId
                + " | wallet=" + counterpartyWalletId);
    }
}
```

## Source layout

| Source | Responsibility |
| --- | --- |
| [Main.java](src/Main.java), [ConsoleUI.java](src/ConsoleUI.java) | Read input, display the themed menus, present wallet details and reports, autosave, and export CSV. |
| [LedgerService.java](src/LedgerService.java) | Create, rename, and delete wallets; validate transactions, transfers, entry removal, budgets, and goals. |
| [Wallet.java](src/Wallet.java), [WalletType.java](src/WalletType.java) | Track each wallet's identity, category, balance, history, budget limits, and goals. |
| [Transaction.java](src/Transaction.java), [TransactionType.java](src/TransactionType.java), [Money.java](src/Money.java), [Text.java](src/Text.java) | Represent ledger entries and validate monetary amounts, names, and categories. |
| [MonthlyBudget.java](src/MonthlyBudget.java), [SavingsGoal.java](src/SavingsGoal.java) | Calculate the remaining budget and progress toward a savings target. |
| [LedgerStorage.java](src/LedgerStorage.java), [StorageManager.java](src/StorageManager.java) | Define the persistence contract and implement locked, optionally encrypted local file storage. |
| [LedgerTest.java](src/LedgerTest.java) | Dependency-free regression checks for the ledger. |
| [run.ps1](run.ps1) | Compile and run the console with JDK 17 or newer. |

The GUI is in the separate folder [`src (gui)`](src%20%28gui%29/) and uses the classes above without changing them.

| Source | Responsibility |
| --- | --- |
| [BursaGui.java](src%20%28gui%29/BursaGui.java), [Place.java](src%20%28gui%29/Place.java) | Open the window, move between places, run and autosave changes, and save on exit. |
| [TitleScreen.java](src%20%28gui%29/TitleScreen.java), [FarmScreen.java](src%20%28gui%29/FarmScreen.java) | Show the opening scene with the password prompt, and the farm with one plot per pouch. |
| [Screen.java](src%20%28gui%29/Screen.java) | The base class of the eight screens below. |
| [NewPouchScreen.java](src%20%28gui%29/NewPouchScreen.java), [EntryScreen.java](src%20%28gui%29/EntryScreen.java), [CourierScreen.java](src%20%28gui%29/CourierScreen.java) | Forms for a new pouch, an entry, and a transfer. |
| [InspectScreen.java](src%20%28gui%29/InspectScreen.java), [RationsScreen.java](src%20%28gui%29/RationsScreen.java), [QuestScreen.java](src%20%28gui%29/QuestScreen.java), [HarvestScreen.java](src%20%28gui%29/HarvestScreen.java), [ToolshedScreen.java](src%20%28gui%29/ToolshedScreen.java) | A pouch's history and corrections, budgets, savings goals, the monthly report, and the tools. |
| [SproutBox.java](src%20%28gui%29/SproutBox.java), [GameDialog.java](src%20%28gui%29/GameDialog.java) | Sprout's dialogue box, and questions that need an answer. |
| [Theme.java](src%20%28gui%29/Theme.java), [Sprites.java](src%20%28gui%29/Sprites.java), [Scenery.java](src%20%28gui%29/Scenery.java), [Sound.java](src%20%28gui%29/Sound.java) | Colors, font, and widgets; pixel art; the animated background; and the sound effects. |
| [GuiTest.java](src%20%28gui%29/GuiTest.java) | Dependency-free checks that fill in and click the real screens. |
| [run.ps1](src%20%28gui%29/run.ps1) | Compile and run the GUI with JDK 17 or newer. |

## Run the regression checks

```powershell
$sources = (Get-ChildItem -LiteralPath 'src', 'src (gui)' -Filter '*.java').FullName
javac --release 17 -Xlint:all -d out $sources
java -cp out LedgerTest
java "-Djava.awt.headless=true" -cp "out;src (gui)" GuiTest
```

If `java` on `PATH` is older than 17, run the last two lines with the `java.exe` from the same folder as `javac`. Both tests use temporary files and never touch `bursa.dat`.

[LedgerTest.java](src/LedgerTest.java) checks wallet balances, linked transfers, rejected transactions, monthly budget boundaries, budget deletion (also typed through the console menu), savings progress, goal stacking and reordering, category totals, input limits, unique and renamed wallet names, backdated entries, entry removal, wallet deletion, readable journal lines, CSV escaping, storage, encryption, tamper detection, and wrong-password handling.

[GuiTest.java](src%20%28gui%29/GuiTest.java) plays through the GUI without opening a window. It checks every form, refused input, confirmations and cancelled dialogs, autosave, failed saves, the password screens, a corrupt file, turnip growth, names that look like HTML, the sound of each action, muting, and that every sound is different, short, and undistorted.

## Known limitations

- Bursa handles Philippine pesos and stores data on one device. Only one session can open a ledger file at a time.
- The ledger is unencrypted until a password is set, and a forgotten password cannot be recovered. CSV exports are never encrypted.
- Budget limits are advisory and apply per wallet, so spending from a wallet without a budget is not counted. Savings goal progress comes from the wallet balance, so any income or incoming transfer counts toward the goal stack.
- Removing an entry deletes it without an audit trail. An entry can be removed, but not edited in place.
- There is no import: CSV export is one-way.
- The GUI needs a window of about 1040 by 700 pixels and has not been tested with a screen reader. Very long names are shortened with "..." on its signs and lists.

## Future improvements

- Add a reversal workflow that keeps an audit trail, for organization wallets.
- Add CSV import and a user-controlled backup and restore workflow.

## Project contributors

- [Axel Gabriel (axelgabriel28)](https://github.com/axelgabriel28) is the contributor recorded in the repository's Git history.
- John Louis T. Aclan, Jhon Rius M. Bolaño, and Louis Andrei D. Catapang are Bursa team members. See their roles under [Team members and roles](#team-members-and-roles).
