import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** Dependency-free regression tests; checks run even without the -ea flag. */
public final class LedgerTest {
    public static void main(String[] args) throws Exception {
        LedgerService ledger = new LedgerService(ZoneId.of("Asia/Manila"));
        Wallet personal = ledger.createWallet("Daily", WalletType.PERSONAL);
        Wallet organization = ledger.createWallet("Club", WalletType.ORGANIZATION);
        Wallet savings = ledger.createWallet("Emergency", WalletType.SAVINGS);
        Wallet electronic = ledger.createWallet("Mobile", WalletType.E_WALLET);
        ledger.addTransaction(personal.getId(), TransactionType.INCOME, money("1000"), "Salary");
        ledger.addTransaction(personal.getId(), TransactionType.EXPENSE, money("125.50"), "Food");
        UUID transferId = ledger.transfer(personal.getId(), organization.getId(), money("200"));
        equal(money("674.50"), personal.getBalance(), "Source balance");
        equal(money("200.00"), organization.getBalance(), "Destination balance");
        equal(money("0.00"), electronic.getBalance(), "Separate e-wallet balance");
        Transaction debit = personal.getHistory().get(2);
        Transaction credit = organization.getHistory().get(0);
        equal(transferId, debit.getTransferId(), "Debit link");
        equal(transferId, credit.getTransferId(), "Credit link");
        equal(debit.getTimestamp(), credit.getTimestamp(), "Transfer timestamp");
        equal(debit.getAmount(), credit.getAmount(), "Transfer amounts");
        equal(organization.getId(), debit.getCounterpartyWalletId(), "Debit counterparty");
        equal(personal.getId(), credit.getCounterpartyWalletId(), "Credit counterparty");
        equal(TransactionType.TRANSFER_OUT, debit.getType(), "Debit direction");
        equal(TransactionType.TRANSFER_IN, credit.getType(), "Credit direction");

        String line = Main.entry(debit, ledger);
        check(line.contains("-200.00") && line.endsWith("Transfer to Club"), "Readable transfer line: " + line);
        LedgerService report = new LedgerService(ledger.getZone());
        Wallet spender = report.createWallet("Report", WalletType.PERSONAL);
        report.addTransaction(spender.getId(), TransactionType.INCOME, money("50"), "Salary");
        report.addTransaction(spender.getId(), TransactionType.EXPENSE, money("10"), "Food");
        report.addTransaction(spender.getId(), TransactionType.EXPENSE, money("4.50"), "food");
        YearMonth now = YearMonth.now(report.getZone());
        equal(java.util.Map.of("Food", money("14.50")),
                spender.expensesByCategory(now, report.getZone()), "Category totals merge case-insensitively");
        check(spender.expensesByCategory(now.minusMonths(1), report.getZone()).isEmpty(), "Other month empty");

        List<Transaction> before = personal.getHistory();
        invalid(() -> ledger.transfer(personal.getId(), organization.getId(), money("10000")));
        invalid(() -> ledger.transfer(personal.getId(), personal.getId(), money("1")));
        invalid(() -> ledger.transfer(personal.getId(), UUID.randomUUID(), money("1")));
        for (String value : List.of("-1", "0", "1.001")) {
            invalid(() -> ledger.transfer(personal.getId(), organization.getId(), new BigDecimal(value)));
        }
        invalid(() -> ledger.addTransaction(personal.getId(), TransactionType.EXPENSE, money("9999"), "Food"));
        invalid(() -> ledger.addTransaction(personal.getId(), TransactionType.INCOME, money("1"), " "));
        invalid(() -> ledger.addTransaction(personal.getId(), TransactionType.TRANSFER_IN, money("1"), "Invalid"));
        equal(before, personal.getHistory(), "Rejected operations leave history unchanged");
        equal(money("674.50"), personal.getBalance(), "Rejected operations leave balance unchanged");
        equal(1, organization.getHistory().size(), "Rejected operations leave destination unchanged");
        try {
            personal.getHistory().clear();
            throw new AssertionError("History must be immutable to callers");
        } catch (UnsupportedOperationException expected) { }

        YearMonth month = YearMonth.from(debit.getTimestamp().atZone(ledger.getZone()));
        ledger.setBudget(personal.getId(), month, money("100"));
        equal(money("125.50"), personal.expensesFor(month, ledger.getZone()), "Transfers excluded from budget");
        equal(money("-25.50"), personal.getBudgets().get(month).remaining(
                personal.expensesFor(month, ledger.getZone())), "Over-budget tracking");
        equal(money("0.00"), personal.expensesFor(month.minusMonths(1), ledger.getZone()), "Separate months");
        Wallet budgeted = report.createWallet("Budgeted", WalletType.PERSONAL);
        report.addTransaction(budgeted.getId(), TransactionType.INCOME, money("20"), "Salary");
        report.addTransaction(budgeted.getId(), TransactionType.EXPENSE, money("5"), "Food");
        report.setBudget(budgeted.getId(), month, money("50"));
        report.setBudget(budgeted.getId(), month.plusMonths(1), money("60"));
        report.removeBudget(budgeted.getId(), month);
        equal(java.util.Set.of(month.plusMonths(1)), budgeted.getBudgets().keySet(), "Only the chosen month's budget is removed");
        equal(money("5.00"), budgeted.expensesFor(month, report.getZone()), "Expenses survive their budget");
        invalid(() -> report.removeBudget(budgeted.getId(), month));
        // UTC January 31 is February 1 locally: month boundaries use the ledger's zone.
        Wallet boundary = new Wallet("Boundary", WalletType.PERSONAL);
        boundary.append(new Transaction(Instant.parse("2026-01-31T16:00:00Z"),
                TransactionType.EXPENSE, money("1"), "Food", null, null));
        equal(money("1.00"), boundary.expensesFor(YearMonth.of(2026, 2), ledger.getZone()), "Local month boundary");
        ledger.addSavingsGoal(savings.getId(), "Emergency fund", money("500"));
        ledger.transfer(personal.getId(), savings.getId(), money("250"));
        SavingsGoal goal = savings.getSavingsGoals().get(0);
        equal(money("50.00"), goal.progressPercent(savings.goalAllocations().get(0)), "Goal progress");
        ledger.transfer(personal.getId(), savings.getId(), money("250"));
        check(goal.isReached(savings.goalAllocations().get(0)), "Goal reached");
        ledger.addTransaction(savings.getId(), TransactionType.EXPENSE, money("50"), "Emergency");
        equal(money("90.00"), goal.progressPercent(savings.goalAllocations().get(0)), "Withdrawal reduces progress");

        // Goal stack: the balance fills goals in order; reordering changes which fills first.
        LedgerService stacked = new LedgerService(ledger.getZone());
        Wallet jar = stacked.createWallet("Jar", WalletType.SAVINGS);
        stacked.addTransaction(jar.getId(), TransactionType.INCOME, money("700"), "Allowance");
        stacked.addSavingsGoal(jar.getId(), "Laptop", money("500"));
        stacked.addSavingsGoal(jar.getId(), "Trip", money("1000"));
        stacked.addSavingsGoal(jar.getId(), "Phone", money("300"));
        equal(List.of(money("500.00"), money("200.00"), money("0.00")), jar.goalAllocations(), "Fill in order");
        stacked.moveSavingsGoal(jar.getId(), 2, 0);
        equal(List.of("Phone", "Laptop", "Trip"), jar.getSavingsGoals().stream().map(SavingsGoal::getName).toList(), "Move to top");
        equal(List.of(money("300.00"), money("400.00"), money("0.00")), jar.goalAllocations(), "Reorder changes fill");
        equal("Laptop", stacked.removeSavingsGoal(jar.getId(), 1).getName(), "Remove returns goal");
        equal(List.of(money("300.00"), money("400.00")), jar.goalAllocations(), "Leftover flows to next goal");
        check(Main.goalLines(jar).get(0).startsWith("[1] Phone: 300.00 / 300.00 [") && Main.goalLines(jar).get(0).endsWith("reached"),
                "Goal line: " + Main.goalLines(jar).get(0));
        invalid(() -> stacked.removeSavingsGoal(jar.getId(), 5));
        invalid(() -> stacked.moveSavingsGoal(jar.getId(), 0, 2));

        // Input limits.
        equal(money("1000.00"), Money.parse("1,000"), "Commas accepted");
        equal(money("1234567.50"), Money.parse("1,234,567.50"), "Grouped commas accepted");
        for (String value : List.of("1E+3", "1e3", "abc", "-5", "1000000000", "1.001", "",
                "99,50", "0,500", ",100", "1,,000", "1234,567", "$5", "5%")) {
            invalid(() -> Money.parse(value));
        }
        invalid(() -> ledger.setBudget(personal.getId(), month, money("1000000000")));

        // Text limits: symbols and other alphabets are fine, invisible names and control characters are not.
        LedgerService texts = new LedgerService(ledger.getZone());
        String symbols = "Ni\u00f1o & Co. 100% #1 \u20b1 \ud83d\udc31";
        Wallet named = texts.createWallet(symbols, WalletType.PERSONAL);
        equal(symbols, named.getName(), "Symbols accepted");
        for (String text : List.of("", " ", "\u00a0", "\u200b", "Red\u001b[31m", "A\tB", "A\u009bB")) {
            invalid(() -> texts.createWallet(text, WalletType.PERSONAL));
            invalid(() -> texts.renameWallet(named.getId(), text));
            invalid(() -> texts.addTransaction(named.getId(), TransactionType.INCOME, money("1"), text));
            invalid(() -> texts.addSavingsGoal(named.getId(), text, money("1")));
        }

        // Unique names, rename, delete with readable leftovers.
        LedgerService fixes = new LedgerService(ledger.getZone());
        Wallet a = fixes.createWallet("Cash", WalletType.PERSONAL);
        Wallet b = fixes.createWallet("Club", WalletType.ORGANIZATION);
        invalid(() -> fixes.createWallet(" cash ", WalletType.SAVINGS));
        invalid(() -> fixes.renameWallet(b.getId(), "CASH"));
        fixes.renameWallet(b.getId(), "Club Fund");
        equal("Club Fund", b.getName(), "Rename");
        fixes.addTransaction(a.getId(), TransactionType.INCOME, money("100"), "Salary");
        fixes.addTransaction(a.getId(), TransactionType.EXPENSE, money("30"), "Food");
        UUID moved = fixes.transfer(a.getId(), b.getId(), money("50"));

        // Backdated entries are sorted into history; future dates are refused.
        Instant lastWeek = Instant.now().minus(java.time.Duration.ofDays(7));
        Transaction old = fixes.addTransaction(a.getId(), TransactionType.INCOME, money("5"), "Gift", lastWeek);
        equal(old, a.getHistory().get(0), "Backdated entry sorted first");
        invalid(() -> fixes.addTransaction(a.getId(), TransactionType.INCOME, money("1"), "Later",
                Instant.now().plus(java.time.Duration.ofDays(1))));

        // Removing entries: income already spent cannot go; a transfer goes with both halves.
        Transaction salary = a.getHistory().stream().filter(t -> t.getCategory().equals("Salary")).findFirst().orElseThrow();
        invalid(() -> fixes.removeTransaction(a.getId(), salary.getId()));
        Transaction out = a.getHistory().stream().filter(t -> moved.equals(t.getTransferId())).findFirst().orElseThrow();
        fixes.removeTransaction(a.getId(), out.getId());
        equal(money("75.00"), a.getBalance(), "Transfer removal restores source");
        equal(money("0.00"), b.getBalance(), "Transfer removal clears destination");
        equal(0, b.getHistory().size(), "Both transfer halves removed");
        invalid(() -> fixes.removeTransaction(a.getId(), UUID.randomUUID()));

        fixes.transfer(a.getId(), b.getId(), money("20"));
        fixes.deleteWallet(b.getId());
        equal(1, fixes.getWallets().size(), "Wallet deleted");
        equal("Club Fund (deleted)", fixes.walletName(b.getId()), "Deleted name kept");
        Transaction orphan = a.getHistory().get(a.getHistory().size() - 1);
        check(Main.entry(orphan, fixes).endsWith("Transfer to Club Fund (deleted)"), "Orphan transfer line");
        fixes.removeTransaction(a.getId(), orphan.getId());
        equal(money("75.00"), a.getBalance(), "Surviving half removable");
        check(Main.csv(fixes).startsWith("wallet,date,type,amount,category,transfer_id\nCash,"), "CSV header and rows");
        Wallet tricky = fixes.createWallet("=cmd, \"x\"", WalletType.PERSONAL);
        fixes.addTransaction(tricky.getId(), TransactionType.INCOME, money("1"), "+1");
        check(Main.csv(fixes).contains("\"'=cmd, \"\"x\"\"\",") && Main.csv(fixes).contains(",'+1,"), "CSV escaping: " + Main.csv(fixes));

        Path directory = Files.createTempDirectory("bursa-test-");
        Path data = directory.resolve("ledger.dat");
        try {
            try (StorageManager storage = new StorageManager(data)) {
                equal(0, storage.load().getWallets().size(), "Missing file starts empty");
                try (StorageManager ignored = new StorageManager(data)) {
                    ignored.load();
                    throw new AssertionError("Second session should fail");
                } catch (IOException expected) { }
                storage.save(ledger);
                storage.save(ledger); // Exercise replacement of an existing snapshot.
            }
            try (StorageManager storage = new StorageManager(data)) {
                LedgerService restored = storage.load();
                equal(4, restored.getWallets().size(), "Wallet round trip");
                equal(personal.getBalance(), restored.getWallet(personal.getId()).getBalance(), "Balance round trip");
                equal(transferId, restored.getWallet(organization.getId()).getHistory().get(0).getTransferId(), "History round trip");
                equal(money("100.00"), restored.getWallet(personal.getId()).getBudgets().get(month).getLimit(), "Budget round trip");
                equal("Emergency fund", restored.getWallet(savings.getId()).getSavingsGoals().get(0).getName(), "Goal round trip");
                equal(ledger.getZone(), restored.getZone(), "Zone round trip");
                check(!storage.fileIsEncrypted() && !storage.hasPassword(), "Plain by default");
                invalid(() -> { try { storage.setPassword("short".toCharArray()); } catch (IOException e) { throw new AssertionError(e); } });
                storage.setPassword("correct horse".toCharArray());
                storage.save(restored);
                check(storage.fileIsEncrypted(), "Encrypted after password set");
                check(!new String(Files.readAllBytes(data), java.nio.charset.StandardCharsets.ISO_8859_1).contains("Emergency"),
                        "Encrypted file hides wallet names");
            }
            try (StorageManager storage = new StorageManager(data)) {
                try {
                    storage.load("wrong password".toCharArray());
                    throw new AssertionError("Wrong password should fail");
                } catch (StorageManager.WrongPasswordException expected) { }
                try {
                    storage.load();
                    throw new AssertionError("Missing password should fail");
                } catch (StorageManager.WrongPasswordException expected) { }
                LedgerService unlocked = storage.load("correct horse".toCharArray());
                equal(4, unlocked.getWallets().size(), "Encrypted round trip");
                check(storage.passwordMatches("correct horse".toCharArray()), "Password check");
                check(!storage.passwordMatches("other password".toCharArray()), "Password mismatch");
                storage.save(unlocked); // Stays encrypted with the loaded key.
                check(storage.fileIsEncrypted(), "Still encrypted after re-save");
                byte[] bytes = Files.readAllBytes(data);
                bytes[bytes.length - 1] ^= 1;
                Files.write(data, bytes);
                try {
                    storage.load("correct horse".toCharArray());
                    throw new AssertionError("Tampered file should fail");
                } catch (StorageManager.WrongPasswordException expected) { }
                bytes[bytes.length - 1] ^= 1;
                Files.write(data, bytes);
                storage.load("correct horse".toCharArray());
                storage.setPassword(null);
                storage.save(unlocked);
                check(!storage.fileIsEncrypted(), "Password removal saves plain");
                equal(4, storage.load().getWallets().size(), "Plain again after removal");
            }
            consoleRemovesBudget(data);
            consoleExplainsBadInput(data);
            consoleExplainsBadPath(data.getRoot().toString());
            if (java.io.File.separatorChar == '\\') consoleExplainsBadPath("bad?.dat"); // A legal name elsewhere.
            Files.writeString(data, "damaged file");
            try (StorageManager storage = new StorageManager(data)) {
                try {
                    storage.load();
                    throw new AssertionError("Corrupt data should fail");
                } catch (IOException expected) { }
            }
            equal("damaged file", Files.readString(data), "Corrupt data preserved");
        } finally {
            Files.deleteIfExists(data);
            Files.deleteIfExists(directory.resolve("ledger.dat.lock"));
            Files.deleteIfExists(directory);
        }
        System.out.println("All Bursa regression checks passed.");
    }

    /** Types through the real menu: 9 > 7 lists the oldest month first, and only "y" deletes it. */
    private static void consoleRemovesBudget(Path data) throws Exception {
        YearMonth first = YearMonth.of(2026, 1);
        UUID id;
        try (StorageManager storage = new StorageManager(data)) {
            LedgerService ledger = new LedgerService(ZoneId.of("Asia/Manila"));
            id = ledger.createWallet("Daily", WalletType.PERSONAL).getId();
            ledger.createWallet("Empty", WalletType.PERSONAL);
            ledger.setBudget(id, first.plusMonths(1), money("200"));
            ledger.setBudget(id, first, money("100"));
            storage.save(ledger);
        }
        String shown = console(data, "9", "7", "1", "1", "n", "9", "7", "2", "0");
        check(shown.contains("[1] Budget 2026-01: spent 0.00 / 100.00, remaining 100.00"), "Budget list: " + shown);
        check(shown.contains("Cancelled. Nothing changed.") && shown.contains("This pouch has no monthly budgets."), "Refusals: " + shown);
        equal(2, budgets(data, id).size(), "Cancelled removal keeps both budgets");
        console(data, "9", "7", "1", "1", "y", "0");
        equal(java.util.Set.of(first.plusMonths(1)), budgets(data, id).keySet(), "Console removes the chosen budget");
    }

    /** Wrong text, symbols, and numbers get a Bursa message, never raw Java text. Pouch 1 exists already. */
    private static void consoleExplainsBadInput(Path data) {
        String shown = console(data, "2", "Coins", "9", "2", "Coins", "e-wallet",
                "5", "99999999999", "5", "abc", "5", "#!", "5", "",
                "3", "1", "I", "1,50", "1", "Gift", "-2026-01-02", "+2026-01-02", "2026-01-02",
                "6", "1", "-2026-03", "2026-03", "50", "5", "1", "0");
        check(shown.contains("Choose a pouch type from 1 to 4.") && shown.contains("New pouch ready: Coins"), "Pouch type: " + shown);
        equal(5, shown.split("Enter a listed number", -1).length, "Four refused pouch numbers");
        equal(3, shown.split("Use the YYYY-MM-DD format", -1).length, "Two refused dates");
        equal(2, shown.split("Use the YYYY-MM format", -1).length, "One refused month");
        check(shown.contains("2026-01-02 12:00          +1.00  Gift") && shown.contains("Budget 2026-03:"), "Corrected input: " + shown);
    }

    /** Runs in its own process because a storage error ends the program. */
    private static void consoleExplainsBadPath(String path) throws Exception {
        Process bursa = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), "Main", path).redirectErrorStream(true).start();
        bursa.getOutputStream().close();
        String shown = new String(bursa.getInputStream().readAllBytes());
        equal(1, bursa.waitFor(), "Bad path exit code");
        check(shown.startsWith("Storage error: ") && !shown.contains("Exception"), "Bad path " + path + ": " + shown);
    }

    private static java.util.Map<YearMonth, MonthlyBudget> budgets(Path data, UUID wallet) throws IOException {
        try (StorageManager storage = new StorageManager(data)) { return storage.load().getWallet(wallet).getBudgets(); }
    }

    private static String console(Path data, String... answers) {
        java.io.InputStream in = System.in;
        java.io.PrintStream out = System.out;
        java.io.ByteArrayOutputStream shown = new java.io.ByteArrayOutputStream();
        try {
            System.setIn(new java.io.ByteArrayInputStream((String.join(System.lineSeparator(), answers) + System.lineSeparator()).getBytes()));
            System.setOut(new java.io.PrintStream(shown, true));
            Main.main(new String[] {data.toString()});
        } finally {
            System.setIn(in);
            System.setOut(out);
        }
        return shown.toString();
    }

    private static BigDecimal money(String value) { return new BigDecimal(value).setScale(2, java.math.RoundingMode.UNNECESSARY); }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    private static void equal(Object expected, Object actual, String message) {
        check(expected.equals(actual), message + ": expected " + expected + ", got " + actual);
    }
    private static void invalid(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Expected validation failure");
    }
}
