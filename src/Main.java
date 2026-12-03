import java.io.Console;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.UUID;

/** Interactive offline terminal entry point. No network services or dependencies. */
public final class Main {
    private static final int PASSWORD_ATTEMPTS = 5;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private Main() { }

    public static void main(String[] args) {
        Console console = terminal(); // Its charset keeps typed letters such as n-tilde intact.
        try (StorageManager storage = new StorageManager(Path.of(args.length == 0 ? "bursa.dat" : args[0]));
             Scanner scanner = new Scanner(System.in, console == null ? Charset.defaultCharset() : console.charset())) {
            LedgerService ledger = open(storage, scanner);
            ConsoleUI.welcome();
            if (!storage.hasPassword()) ConsoleUI.notice("Tip: protect this ledger with [9] Manage > Set password.");
            boolean running = true;
            boolean dirty = false;
            while (running) {
                ConsoleUI.menu(ledger);
                try {
                    String choice = prompt(scanner, "  Choose your next move > ");
                    // Mark before acting: a rejected action changes nothing, so an extra save is harmless.
                    if (List.of("2", "3", "4", "6", "7").contains(choice)) dirty = true;
                    switch (choice) {
                        case "1" -> listWallets(ledger);
                        case "2" -> {
                            String name = prompt(scanner, "Wallet name: ");
                            ConsoleUI.title("CHOOSE YOUR POUCH");
                            ConsoleUI.line("[1] Personal  [2] Organization  [3] Savings  [4] E-Wallet");
                            ConsoleUI.border();
                            String selection = prompt(scanner, "  Pouch type > ").toUpperCase(Locale.ROOT);
                            WalletType type = switch (selection) {
                                case "1", "PERSONAL" -> WalletType.PERSONAL;
                                case "2", "ORGANIZATION" -> WalletType.ORGANIZATION;
                                case "3", "SAVINGS" -> WalletType.SAVINGS;
                                case "4", "E-WALLET", "E_WALLET" -> WalletType.E_WALLET;
                                default -> throw new IllegalArgumentException("Choose a pouch type from 1 to 4.");
                            };
                            Wallet wallet = ledger.createWallet(name, type);
                            ConsoleUI.notice("New pouch ready: " + wallet.getName());
                        }
                        case "3" -> {
                            UUID wallet = walletId(scanner, ledger);
                            TransactionType type = entryType(scanner);
                            BigDecimal amount = amount(scanner);
                            String category = prompt(scanner, "Category (e.g. Salary, Food): ");
                            ledger.addTransaction(wallet, type, amount, category, when(scanner, ledger.getZone()));
                            System.out.println("Transaction recorded.");
                        }
                        case "4" -> {
                            System.out.println("Source:");
                            UUID source = walletId(scanner, ledger);
                            System.out.println("Destination:");
                            UUID destination = walletId(scanner, ledger);
                            BigDecimal amount = amount(scanner);
                            UUID transfer = ledger.transfer(source, destination, amount,
                                    when(scanner, ledger.getZone()), "Transfer");
                            System.out.println("Transfer recorded: " + transfer);
                        }
                        case "5" -> details(ledger.getWallet(walletId(scanner, ledger)), ledger);
                        case "6" -> {
                            UUID wallet = walletId(scanner, ledger);
                            YearMonth month = month(scanner, ledger.getZone());
                            ledger.setBudget(wallet, month, amount(scanner));
                            System.out.println("Budget saved. Limits track spending and do not block expenses.");
                        }
                        case "7" -> questBoard(scanner, ledger, walletId(scanner, ledger));
                        case "8" -> {
                            Wallet wallet = ledger.getWallet(walletId(scanner, ledger));
                            report(wallet, month(scanner, ledger.getZone()), ledger);
                        }
                        case "9" -> dirty |= manage(scanner, ledger, storage);
                        case "0" -> running = false;
                        default -> System.out.println("Choose a menu option from 0 to 9.");
                    }
                } catch (IllegalArgumentException | DateTimeParseException | IOException e) {
                    ConsoleUI.notice("Oops! " + e.getMessage());
                } catch (NoSuchElementException e) {
                    running = false; // EOF also saves, including redirected CLI sessions.
                }
                if (dirty && running) dirty = !autosave(storage, ledger);
            }
            if (finalSave(storage, ledger, scanner)) {
                ConsoleUI.notice("GAME SAVED. Your coins are tucked away. See you, sprout!");
            }
        } catch (IOException | InvalidPathException e) {
            System.err.println("Storage error: " + e.getMessage());
            System.err.println("Bursa stopped. Any existing data file was preserved.");
            System.exit(1);
        } catch (NoSuchElementException e) {
            System.err.println("Input ended before the ledger was opened. Nothing was changed.");
            System.exit(1);
        }
    }

    /** Loads the ledger, asking for the password up to five times when the file is encrypted. */
    private static LedgerService open(StorageManager storage, Scanner scanner) throws IOException {
        if (!storage.fileIsEncrypted()) return storage.load();
        for (int attempt = 1; attempt <= PASSWORD_ATTEMPTS; attempt++) {
            char[] password = password(scanner, "Ledger password: ");
            try {
                return storage.load(password);
            } catch (StorageManager.WrongPasswordException e) {
                ConsoleUI.notice(e.getMessage() + " Attempts left: " + (PASSWORD_ATTEMPTS - attempt));
            } finally {
                Arrays.fill(password, '\0');
            }
        }
        throw new IOException("Too many wrong passwords.");
    }

    private static boolean autosave(StorageManager storage, LedgerService ledger) {
        try {
            storage.save(ledger);
            return true;
        } catch (IOException e) {
            ConsoleUI.notice("Autosave failed: " + e.getMessage());
            ConsoleUI.notice("Your change is kept in memory. Bursa will try again after your next action.");
            return false;
        }
    }

    /** Saves on exit; on failure offers retry or a confirmed quit. Returns false if the user quit unsaved. */
    private static boolean finalSave(StorageManager storage, LedgerService ledger, Scanner scanner) throws IOException {
        while (true) {
            try {
                storage.save(ledger);
                return true;
            } catch (IOException e) {
                ConsoleUI.notice("Save failed: " + e.getMessage());
                try {
                    String answer = prompt(scanner, "[R]etry or [Q]uit without saving? ").toUpperCase(Locale.ROOT);
                    if (answer.equals("Q") && confirm(scanner, "Quit and lose the changes since the last save?")) {
                        ConsoleUI.notice("Bursa closed without saving the latest changes.");
                        return false;
                    }
                } catch (NoSuchElementException eof) {
                    throw e; // No one is there to answer: report the failure instead of exiting quietly.
                }
            }
        }
    }

    /** Submenu for corrections, wallet upkeep, export and password. Returns true when data changed. */
    private static boolean manage(Scanner scanner, LedgerService ledger, StorageManager storage) throws IOException {
        ConsoleUI.title("MANAGE / TOOLSHED");
        ConsoleUI.line("[1] Remove an entry");
        ConsoleUI.line("[2] Rename a pouch");
        ConsoleUI.line("[3] Delete a pouch");
        ConsoleUI.line("[4] Export to CSV");
        ConsoleUI.line(storage.hasPassword() ? "[5] Change password" : "[5] Set password");
        ConsoleUI.line("[6] Remove password");
        ConsoleUI.line("[7] Delete a monthly budget");
        ConsoleUI.line("[0] Back");
        ConsoleUI.border();
        switch (prompt(scanner, "  Toolshed choice > ")) {
            case "1" -> { return removeEntry(scanner, ledger); }
            case "2" -> {
                UUID wallet = walletId(scanner, ledger);
                ledger.renameWallet(wallet, prompt(scanner, "New name: "));
                ConsoleUI.notice("Pouch renamed to " + ledger.getWallet(wallet).getName() + ".");
                return true;
            }
            case "3" -> { return deleteWallet(scanner, ledger); }
            case "4" -> {
                Path exported = exportCsv(ledger, storage.getFile());
                ConsoleUI.notice("Exported to " + exported);
                ConsoleUI.notice("Warning: the CSV is NOT encrypted. Anyone with the file can read it.");
                return false;
            }
            case "5" -> {
                if (storage.hasPassword()) requireCurrentPassword(scanner, storage);
                char[] first = password(scanner, "New password (at least " + StorageManager.MIN_PASSWORD_LENGTH + " characters): ");
                char[] second = password(scanner, "Type it again: ");
                try {
                    if (!Arrays.equals(first, second)) throw new IllegalArgumentException("Passwords did not match.");
                    storage.setPassword(first);
                } finally {
                    Arrays.fill(first, '\0');
                    Arrays.fill(second, '\0');
                }
                ConsoleUI.notice("Password set. There is no recovery: if you forget it, the ledger cannot be opened.");
                return true;
            }
            case "6" -> {
                if (!storage.hasPassword()) throw new IllegalArgumentException("No password is set.");
                requireCurrentPassword(scanner, storage);
                if (!confirm(scanner, "Remove the password and save the ledger unencrypted?")) return cancelled();
                storage.setPassword(null);
                ConsoleUI.notice("Password removed. The ledger is saved unencrypted.");
                return true;
            }
            case "7" -> { return removeBudget(scanner, ledger); }
            case "0" -> { return false; }
            default -> throw new IllegalArgumentException("Choose a toolshed option from 0 to 7.");
        }
    }

    private static boolean removeEntry(Scanner scanner, LedgerService ledger) {
        UUID walletId = walletId(scanner, ledger);
        List<Transaction> history = ledger.getWallet(walletId).getHistory();
        if (history.isEmpty()) throw new IllegalArgumentException("This pouch has no entries.");
        for (int i = 0; i < history.size(); i++) System.out.println("[" + (i + 1) + "] " + entry(history.get(i), ledger));
        Transaction chosen = history.get(choose(prompt(scanner, "  Entry number > "), history.size()));
        System.out.println(entry(chosen, ledger));
        if (chosen.getTransferId() != null) ConsoleUI.notice("This is a transfer: the matching entry in the other pouch is removed too.");
        if (!confirm(scanner, "Are you sure you want to remove this entry?")) return cancelled();
        ledger.removeTransaction(walletId, chosen.getId());
        ConsoleUI.notice("Entry removed.");
        return true;
    }

    private static boolean removeBudget(Scanner scanner, LedgerService ledger) {
        Wallet wallet = ledger.getWallet(walletId(scanner, ledger));
        List<MonthlyBudget> budgets = budgets(wallet);
        if (budgets.isEmpty()) throw new IllegalArgumentException("This pouch has no monthly budgets.");
        for (int i = 0; i < budgets.size(); i++) System.out.println("[" + (i + 1) + "] " + budgetLine(wallet, budgets.get(i), ledger));
        YearMonth month = budgets.get(choose(prompt(scanner, "  Budget number > "), budgets.size())).getMonth();
        if (!confirm(scanner, "Are you sure you want to delete the " + month + " budget? Its expenses stay.")) return cancelled();
        ledger.removeBudget(wallet.getId(), month);
        ConsoleUI.notice("Budget for " + month + " deleted.");
        return true;
    }

    private static boolean deleteWallet(Scanner scanner, LedgerService ledger) {
        UUID walletId = walletId(scanner, ledger);
        Wallet wallet = ledger.getWallet(walletId);
        BigDecimal balance = wallet.getBalance();
        UUID destination = null;
        if (balance.signum() > 0 && ledger.getWallets().size() > 1
                && confirm(scanner, "Move the PHP " + balance + " balance to another pouch first?")) {
            System.out.println("Destination:");
            destination = walletId(scanner, ledger);
            if (destination.equals(walletId)) throw new IllegalArgumentException("Choose a different pouch.");
        }
        if (destination != null) {
            ConsoleUI.notice("PHP " + balance + " will move to " + ledger.getWallet(destination).getName() + ".");
        } else if (balance.signum() > 0) {
            ConsoleUI.notice("PHP " + balance + " will be removed from the treasury.");
        }
        if (!confirm(scanner, "Are you sure you want to delete " + wallet.getName() + "?")) return cancelled();
        if (destination != null) ledger.transfer(walletId, destination, balance, Instant.now(), "Closing transfer");
        ledger.deleteWallet(walletId);
        ConsoleUI.notice("Pouch " + wallet.getName() + " deleted.");
        return true;
    }

    private static void requireCurrentPassword(Scanner scanner, StorageManager storage) throws IOException {
        char[] current = password(scanner, "Current password: ");
        try {
            if (!storage.passwordMatches(current)) throw new IllegalArgumentException("Wrong password.");
        } finally {
            Arrays.fill(current, '\0');
        }
    }

    private static boolean cancelled() {
        ConsoleUI.notice("Cancelled. Nothing changed.");
        return false;
    }

    /** Writes every entry of every wallet to a CSV next to the data file. */
    static Path exportCsv(LedgerService ledger, Path dataFile) throws IOException {
        String stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm").format(LocalDateTime.now(ledger.getZone()));
        Path target = dataFile.resolveSibling("bursa-export-" + stamp + ".csv");
        Files.writeString(target, csv(ledger), StandardCharsets.UTF_8);
        return target;
    }

    static String csv(LedgerService ledger) {
        StringBuilder out = new StringBuilder("wallet,date,type,amount,category,transfer_id\n");
        for (Wallet wallet : ledger.getWallets()) {
            for (Transaction t : wallet.getHistory()) {
                out.append(cell(wallet.getName())).append(',')
                        .append(WHEN.format(t.getTimestamp().atZone(ledger.getZone()))).append(',')
                        .append(t.getType()).append(',')
                        .append(t.getAmount().toPlainString()).append(',')
                        .append(cell(t.getCategory())).append(',')
                        .append(t.getTransferId() == null ? "" : t.getTransferId()).append('\n');
            }
        }
        return out.toString();
    }

    /** Quotes when needed and defuses spreadsheet formulas in user-typed text. */
    private static String cell(String text) {
        String value = text.matches("^[=+\\-@\t\r].*") ? "'" + text : text;
        return value.matches(".*[,\"\n\r].*") ? "\"" + value.replace("\"", "\"\"") + "\"" : value;
    }

    private static String prompt(Scanner scanner, String text) {
        System.out.print(text);
        return scanner.nextLine().trim();
    }

    private static boolean confirm(Scanner scanner, String question) {
        return prompt(scanner, question + " (y/N): ").equalsIgnoreCase("y");
    }

    /** Hidden input on a real terminal; visible line input (with a warning) when input is piped. */
    private static char[] password(Scanner scanner, String text) {
        Console console = terminal();
        if (console != null) {
            char[] typed = console.readPassword(text);
            if (typed == null) throw new NoSuchElementException();
            return typed;
        }
        ConsoleUI.notice("No interactive console: the password will be visible.");
        return prompt(scanner, text).toCharArray();
    }

    /** System.console() is non-null even for piped input on Java 22+, so check isTerminal() when it exists. */
    private static Console terminal() {
        Console console = System.console();
        if (console == null) return null;
        try {
            return (Boolean) Console.class.getMethod("isTerminal").invoke(console) ? console : null;
        } catch (NoSuchMethodException e) {
            return console; // Java 17-21: a non-null console is always a terminal.
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    /** Re-prompts until the amount is a positive PHP value with at most two decimals. */
    private static BigDecimal amount(Scanner scanner) {
        while (true) {
            try {
                return Money.parse(prompt(scanner, "Amount (PHP): "));
            } catch (IllegalArgumentException e) {
                ConsoleUI.notice(e.getMessage());
            }
        }
    }

    private static TransactionType entryType(Scanner scanner) {
        while (true) {
            switch (prompt(scanner, "Type ([I]ncome / [E]xpense): ").toUpperCase(Locale.ROOT)) {
                case "I", "INCOME" -> { return TransactionType.INCOME; }
                case "E", "EXPENSE" -> { return TransactionType.EXPENSE; }
                default -> ConsoleUI.notice("Type I for income or E for expense.");
            }
        }
    }

    private static YearMonth month(Scanner scanner, ZoneId zone) {
        while (true) {
            String text = prompt(scanner, "Month (YYYY-MM, blank = this month): ");
            if (text.isEmpty()) return YearMonth.now(zone);
            try {
                return YearMonth.parse(unsigned(text));
            } catch (DateTimeParseException e) {
                ConsoleUI.notice("Use the YYYY-MM format, for example 2026-12.");
            }
        }
    }

    /** Refuses a leading sign, because Java reads "-2026-11-28" as a year BC. */
    static String unsigned(String date) {
        if (date.matches("[+-].*")) throw new DateTimeParseException("Signed year", date, 0);
        return date;
    }

    /** Optional entry date: blank or today = now; a past day is stamped at 12:00 local time. */
    private static Instant when(Scanner scanner, ZoneId zone) {
        while (true) {
            String text = prompt(scanner, "Date (YYYY-MM-DD, blank = now): ");
            if (text.isEmpty()) return Instant.now();
            try {
                LocalDate date = LocalDate.parse(unsigned(text));
                LocalDate today = LocalDate.now(zone);
                if (date.isAfter(today)) {
                    ConsoleUI.notice("Entries cannot be dated in the future.");
                    continue;
                }
                return date.equals(today) ? Instant.now() : date.atTime(12, 0).atZone(zone).toInstant();
            } catch (DateTimeParseException e) {
                ConsoleUI.notice("Use the YYYY-MM-DD format, for example 2026-11-28.");
            }
        }
    }

    /** One journal line: local time, signed amount, and category or transfer partner name. */
    static String entry(Transaction t, LedgerService ledger) {
        String what = switch (t.getType()) {
            case TRANSFER_OUT -> "Transfer to " + ledger.walletName(t.getCounterpartyWalletId());
            case TRANSFER_IN -> "Transfer from " + ledger.walletName(t.getCounterpartyWalletId());
            default -> t.getCategory();
        };
        if (t.getTransferId() != null && !t.getCategory().equals("Transfer")) what += " (" + t.getCategory() + ")";
        return String.format("%s  %13s  %s", WHEN.format(t.getTimestamp().atZone(ledger.getZone())),
                String.format(Locale.ROOT, "%+,.2f", t.signedAmount()), what);
    }

    private static void report(Wallet wallet, YearMonth month, LedgerService ledger) {
        ConsoleUI.title("HARVEST REPORT / " + wallet.getName() + " / " + month);
        java.util.Map<String, BigDecimal> totals = wallet.expensesByCategory(month, ledger.getZone());
        if (totals.isEmpty()) ConsoleUI.line("No expenses this month. A quiet harvest!");
        totals.forEach((category, total) -> ConsoleUI.line(String.format(Locale.ROOT, "%-40s PHP %,15.2f", category, total)));
        ConsoleUI.line(String.format(Locale.ROOT, "%-40s PHP %,15.2f", "TOTAL", wallet.expensesFor(month, ledger.getZone())));
        ConsoleUI.border();
    }

    private static int choose(String selected, int count) {
        if (!selected.matches("[0-9]{1,9}")) throw new IllegalArgumentException("Enter a listed number.");
        int index = Integer.parseInt(selected) - 1;
        if (index < 0 || index >= count) throw new IllegalArgumentException("Enter a listed number.");
        return index;
    }

    private static UUID walletId(Scanner scanner, LedgerService ledger) {
        if (ledger.getWallets().isEmpty()) throw new IllegalArgumentException("Create a pouch with option 2 first.");
        listWallets(ledger);
        String selected = prompt(scanner, "  Choose pouch number > ");
        if (selected.matches("[0-9]+")) return ledger.getWallets().get(choose(selected, ledger.getWallets().size())).getId();
        try {
            return UUID.fromString(selected);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Enter a listed number.");
        }
    }

    private static void listWallets(LedgerService ledger) {
        ConsoleUI.title("YOUR SATCHEL / WALLETS");
        if (ledger.getWallets().isEmpty()) ConsoleUI.line("An empty satchel! Choose [2] to create your first pouch.");
        int number = 1;
        for (Wallet wallet : ledger.getWallets()) {
            ConsoleUI.line("[" + number++ + "] " + wallet.getName() + " / " + wallet.getType());
            ConsoleUI.line("    PHP " + wallet.getBalance());
        }
        ConsoleUI.border();
    }

    /** Shows a pouch's goal stack and adds, removes, or moves one goal. */
    private static void questBoard(Scanner scanner, LedgerService ledger, UUID walletId) {
        Wallet wallet = ledger.getWallet(walletId);
        List<SavingsGoal> goals = wallet.getSavingsGoals();
        ConsoleUI.title("QUEST BOARD / " + wallet.getName());
        ConsoleUI.line("Balance PHP " + wallet.getBalance() + " fills quest 1 first, then the next.");
        if (goals.isEmpty()) ConsoleUI.line("No quests yet.");
        List<BigDecimal> shares = wallet.goalAllocations();
        for (int i = 0; i < goals.size(); i++) { // No bar here: it would overflow the 62-column box.
            SavingsGoal goal = goals.get(i);
            ConsoleUI.line("[" + (i + 1) + "] " + goal.getName() + ": " + shares.get(i) + " / " + goal.getTarget()
                    + " (" + goal.progressPercent(shares.get(i)) + "%)" + (goal.isReached(shares.get(i)) ? " reached" : ""));
        }
        ConsoleUI.line("");
        ConsoleUI.line("[1] Add a quest  [2] Remove a quest  [3] Move a quest  [0] Back");
        ConsoleUI.border();
        switch (prompt(scanner, "  Quest choice > ")) {
            case "1" -> {
                String name = prompt(scanner, "Goal name: ");
                ledger.addSavingsGoal(walletId, name, amount(scanner));
                ConsoleUI.notice("Quest added as number " + (goals.size() + 1) + ".");
            }
            case "2" -> {
                if (goals.isEmpty()) throw new IllegalArgumentException("This pouch has no quests.");
                int index = choose(prompt(scanner, "  Quest number to remove > "), goals.size());
                if (!confirm(scanner, "Are you sure you want to remove " + goals.get(index).getName() + "?")) {
                    cancelled();
                    return;
                }
                ledger.removeSavingsGoal(walletId, index);
                ConsoleUI.notice("Quest removed.");
            }
            case "3" -> {
                if (goals.size() < 2) throw new IllegalArgumentException("Add at least two quests to reorder them.");
                int from = choose(prompt(scanner, "  Quest number to move > "), goals.size());
                int to = choose(prompt(scanner, "  New position (1-" + goals.size() + ") > "), goals.size());
                ledger.moveSavingsGoal(walletId, from, to);
                ConsoleUI.notice(goals.get(from).getName() + " is now quest " + (to + 1) + ".");
            }
            case "0" -> { }
            default -> throw new IllegalArgumentException("Choose a quest option from 0 to 3.");
        }
    }

    /** One line per goal: its share of the balance, target, progress bar, and whether it is reached. */
    static List<String> goalLines(Wallet wallet) {
        List<SavingsGoal> goals = wallet.getSavingsGoals();
        List<BigDecimal> shares = wallet.goalAllocations();
        List<String> lines = new java.util.ArrayList<>();
        for (int i = 0; i < goals.size(); i++) {
            SavingsGoal goal = goals.get(i);
            BigDecimal share = shares.get(i);
            lines.add("[" + (i + 1) + "] " + goal.getName() + ": " + share + " / " + goal.getTarget() + " "
                    + ConsoleUI.bar(goal.progressPercent(share)) + (goal.isReached(share) ? " reached" : ""));
        }
        return lines;
    }

    /** Oldest month first. */
    private static List<MonthlyBudget> budgets(Wallet wallet) {
        return wallet.getBudgets().values().stream().sorted(java.util.Comparator.comparing(MonthlyBudget::getMonth)).toList();
    }

    private static String budgetLine(Wallet wallet, MonthlyBudget budget, LedgerService ledger) {
        BigDecimal spent = wallet.expensesFor(budget.getMonth(), ledger.getZone());
        return "Budget " + budget.getMonth() + ": spent " + spent + " / " + budget.getLimit()
                + ", remaining " + budget.remaining(spent);
    }

    private static void details(Wallet wallet, LedgerService ledger) {
        ConsoleUI.title("POUCH INSPECTION / " + wallet.getName());
        System.out.println(wallet.getName() + " (" + wallet.getType() + ") | PHP " + wallet.getBalance());
        budgets(wallet).forEach(budget -> System.out.println(budgetLine(wallet, budget, ledger)));
        goalLines(wallet).forEach(System.out::println);
        ConsoleUI.notice("COIN JOURNAL");
        if (wallet.getHistory().isEmpty()) ConsoleUI.notice("No entries yet. Your story starts with a coin.");
        wallet.getHistory().forEach(t -> System.out.println(entry(t, ledger)));
    }
}
