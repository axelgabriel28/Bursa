import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.UUID;

/** Interactive offline terminal entry point. No network services or dependencies. */
public final class Main {
    private Main() { }

    public static void main(String[] args) {
        Path file = Path.of(args.length == 0 ? "bursa.dat" : args[0]);
        try (StorageManager storage = new StorageManager(file);
             Scanner scanner = new Scanner(System.in)) {
            LedgerService ledger = storage.load();
            ConsoleUI.welcome();
            boolean running = true;
            while (running) {
                ConsoleUI.menu(ledger);
                try {
                    String choice = prompt(scanner, "  Choose your next move > ");
                    switch (choice) {
                        case "1" -> listWallets(ledger);
                        case "2" -> {
                            String name = prompt(scanner, "Wallet name: ");
                            ConsoleUI.title("CHOOSE YOUR POUCH");
                            ConsoleUI.line("[1] Personal  [2] Organization  [3] Savings  [4] E-Wallet");
                            ConsoleUI.border();
                            String selection = prompt(scanner, "  Pouch type > ").toUpperCase(java.util.Locale.ROOT);
                            WalletType type = switch (selection) {
                                case "1" -> WalletType.PERSONAL;
                                case "2" -> WalletType.ORGANIZATION;
                                case "3" -> WalletType.SAVINGS;
                                case "4" -> WalletType.E_WALLET;
                                default -> WalletType.valueOf(selection);
                            };
                            Wallet wallet = ledger.createWallet(name, type);
                            ConsoleUI.notice("New pouch ready: " + wallet.getName());
                        }
                        case "3" -> {
                            UUID wallet = walletId(scanner, ledger);
                            TransactionType type = TransactionType.valueOf(prompt(scanner,
                                    "Type (INCOME, EXPENSE): ").toUpperCase(java.util.Locale.ROOT));
                            BigDecimal amount = amount(scanner);
                            String category = prompt(scanner, "Category (e.g. Salary, Food): ");
                            ledger.addTransaction(wallet, type, amount, category);
                            System.out.println("Transaction recorded.");
                        }
                        case "4" -> {
                            System.out.println("Source:");
                            UUID source = walletId(scanner, ledger);
                            System.out.println("Destination:");
                            UUID destination = walletId(scanner, ledger);
                            UUID transfer = ledger.transfer(source, destination, amount(scanner));
                            System.out.println("Transfer recorded: " + transfer);
                        }
                        case "5" -> details(ledger.getWallet(walletId(scanner, ledger)), ledger);
                        case "6" -> {
                            UUID wallet = walletId(scanner, ledger);
                            YearMonth month = YearMonth.parse(prompt(scanner, "Month (YYYY-MM): "));
                            ledger.setBudget(wallet, month, amount(scanner));
                            System.out.println("Budget saved. Limits track spending and do not block expenses.");
                        }
                        case "7" -> {
                            UUID wallet = walletId(scanner, ledger);
                            String name = prompt(scanner, "Goal name: ");
                            ledger.setSavingsGoal(wallet, name, amount(scanner));
                            System.out.println("Savings goal saved.");
                        }
                        case "8" -> deletionMode(scanner, ledger);
                        case "0" -> running = false;
                        default -> System.out.println("Choose a menu option from 0 to 8.");
                    }
                } catch (IllegalArgumentException | DateTimeParseException e) {
                    ConsoleUI.notice("Oops! " + e.getMessage());
                } catch (NoSuchElementException e) {
                    running = false; // EOF also saves, including redirected CLI sessions.
                }
            }
            storage.save(ledger);
            ConsoleUI.notice("GAME SAVED. Your coins are tucked away. See you, sprout!");
        } catch (IOException e) {
            System.err.println("Storage error: " + e.getMessage());
            System.err.println("Bursa stopped. Any existing data file was preserved.");
            System.exit(1);
        }
    }

    /** Submenu for removing wallets and other saved data. Every deletion asks for confirmation. */
    private static void deletionMode(Scanner scanner, LedgerService ledger) {
        ConsoleUI.deletionMenu();
        switch (prompt(scanner, "  Choose what to delete > ")) {
            case "1" -> {
                Wallet wallet = ledger.getWallet(walletId(scanner, ledger));
                ConsoleUI.notice("This deletes " + wallet.getName() + " (PHP " + wallet.getBalance() + "), its "
                        + wallet.getHistory().size() + " journal entries, budgets, and savings goal.");
                if (wallet.getBalance().signum() != 0) {
                    ConsoleUI.notice("Its remaining balance will be discarded, not moved to another pouch.");
                }
                if (confirm(scanner, "DELETE")) {
                    ledger.deleteWallet(wallet.getId());
                    ConsoleUI.notice("Pouch tossed: " + wallet.getName());
                }
            }
            case "2" -> {
                Wallet wallet = ledger.getWallet(walletId(scanner, ledger));
                List<Transaction> history = wallet.getHistory();
                if (history.isEmpty()) throw new IllegalArgumentException(wallet.getName() + " has no journal entries.");
                ConsoleUI.title("COIN JOURNAL / " + wallet.getName());
                java.time.format.DateTimeFormatter when = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
                for (int i = 0; i < history.size(); i++) {
                    Transaction t = history.get(i);
                    ConsoleUI.line("[" + (i + 1) + "] " + when.format(t.getTimestamp().atZone(ledger.getZone()))
                            + " | " + t.getType() + " | " + t.getAmount() + " | " + t.getCategory());
                }
                ConsoleUI.border();
                Transaction entry = history.get(index(prompt(scanner, "  Choose entry number > "), history.size()));
                ConsoleUI.notice("The balance will be adjusted as if this entry never happened.");
                if (entry.getTransferId() != null) {
                    ConsoleUI.notice("The matching entry in the other pouch will also be deleted.");
                }
                if (confirm(scanner, "DELETE")) {
                    ledger.deleteTransaction(wallet.getId(), entry.getId());
                    ConsoleUI.notice("Page torn out. New balance: PHP " + wallet.getBalance());
                }
            }
            case "3" -> {
                Wallet wallet = ledger.getWallet(walletId(scanner, ledger));
                if (wallet.getBudgets().isEmpty()) throw new IllegalArgumentException(wallet.getName() + " has no budgets.");
                ConsoleUI.notice("Budgets: " + wallet.getBudgets().keySet().stream().sorted().map(YearMonth::toString)
                        .collect(java.util.stream.Collectors.joining(", ")));
                YearMonth month = YearMonth.parse(prompt(scanner, "Month to delete (YYYY-MM): "));
                if (!wallet.getBudgets().containsKey(month)) throw new IllegalArgumentException("No budget set for " + month + ".");
                if (confirm(scanner, "DELETE")) {
                    ledger.deleteBudget(wallet.getId(), month);
                    ConsoleUI.notice("Rations for " + month + " dropped.");
                }
            }
            case "4" -> {
                Wallet wallet = ledger.getWallet(walletId(scanner, ledger));
                SavingsGoal goal = wallet.getSavingsGoal().orElseThrow(
                        () -> new IllegalArgumentException(wallet.getName() + " has no savings goal."));
                ConsoleUI.notice("Quest: " + goal.getName() + " (PHP " + goal.getTarget() + ")");
                if (confirm(scanner, "DELETE")) {
                    ledger.deleteSavingsGoal(wallet.getId());
                    ConsoleUI.notice("Quest cleared. Your coins stay in the pouch.");
                }
            }
            case "5" -> {
                if (ledger.getWallets().isEmpty()) throw new IllegalArgumentException("The satchel is already empty.");
                ConsoleUI.notice("This deletes ALL " + ledger.getWallets().size()
                        + " pouches with their journals, budgets, and goals.");
                if (confirm(scanner, "DELETE ALL")) {
                    int count = ledger.deleteAllWallets();
                    ConsoleUI.notice("Satchel burned. " + count + " pouches deleted. A fresh start!");
                }
            }
            case "0" -> { }
            default -> System.out.println("Choose a deletion option from 0 to 5.");
        }
    }

    /** Requires the user to type an exact word, so a stray key press never deletes data. */
    private static boolean confirm(Scanner scanner, String word) {
        boolean confirmed = word.equals(prompt(scanner, "  Type " + word + " to confirm (anything else cancels) > "));
        if (!confirmed) ConsoleUI.notice("Cancelled. Nothing was deleted.");
        return confirmed;
    }

    private static int index(String selected, int size) {
        if (!selected.matches("[0-9]+")) throw new IllegalArgumentException("Enter a listed number.");
        int index = Integer.parseInt(selected) - 1;
        if (index < 0 || index >= size) throw new IllegalArgumentException("Enter a listed number.");
        return index;
    }

    private static String prompt(Scanner scanner, String text) {
        System.out.print(text);
        return scanner.nextLine().trim();
    }

    private static BigDecimal amount(Scanner scanner) {
        return new BigDecimal(prompt(scanner, "Amount (PHP): "));
    }

    private static UUID walletId(Scanner scanner, LedgerService ledger) {
        if (ledger.getWallets().isEmpty()) throw new IllegalArgumentException("Create a pouch with option 2 first.");
        listWallets(ledger);
        String selected = prompt(scanner, "  Choose pouch number > ");
        if (selected.matches("[0-9]+")) {
            int index = Integer.parseInt(selected) - 1;
            if (index < 0 || index >= ledger.getWallets().size()) throw new IllegalArgumentException("Choose a listed pouch number.");
            return ledger.getWallets().get(index).getId();
        }
        return UUID.fromString(selected);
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

    private static void details(Wallet wallet, LedgerService ledger) {
        ConsoleUI.title("POUCH INSPECTION / " + wallet.getName());
        System.out.println(wallet.getName() + " (" + wallet.getType() + ") | PHP " + wallet.getBalance());
        wallet.getBudgets().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).forEach(entry -> {
            MonthlyBudget budget = entry.getValue();
            BigDecimal spent = wallet.expensesFor(budget.getMonth(), ledger.getZone());
            System.out.println("Budget " + budget.getMonth() + ": spent " + spent + " / "
                    + budget.getLimit() + ", remaining " + budget.remaining(spent));
        });
        wallet.getSavingsGoal().ifPresent(goal -> System.out.println("Quest: " + goal.getName()
                + ": " + wallet.getBalance() + " / " + goal.getTarget()
                + " (" + goal.progressPercent(wallet.getBalance()) + "%)"
                + (goal.isReached(wallet.getBalance()) ? " reached" : "")));
        wallet.getSavingsGoal().ifPresent(goal -> ConsoleUI.notice(ConsoleUI.bar(goal.progressPercent(wallet.getBalance()))));
        ConsoleUI.notice("COIN JOURNAL");
        if (wallet.getHistory().isEmpty()) ConsoleUI.notice("No entries yet. Your story starts with a coin.");
        wallet.getHistory().forEach(System.out::println);
    }
}
