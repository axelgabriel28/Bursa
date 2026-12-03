import java.io.Serializable;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class Wallet implements Serializable {
    private static final long serialVersionUID = 1L;
    private final UUID id = UUID.randomUUID();
    private String name;
    private final WalletType type;
    private BigDecimal balance = new BigDecimal("0.00");
    private final ArrayList<Transaction> history = new ArrayList<>();
    private final LinkedHashMap<YearMonth, MonthlyBudget> budgets = new LinkedHashMap<>();
    /** Pre-stack files stored one goal here; it is moved into the stack on first access. */
    private SavingsGoal savingsGoal;
    /** Ordered stack: the balance fills goal 1 first, then the next. Null in files saved before stacking. */
    private ArrayList<SavingsGoal> savingsGoals;

    Wallet(String name, WalletType type) {
        rename(name);
        this.type = Objects.requireNonNull(type);
    }

    void rename(String newName) {
        if (newName == null || newName.isBlank()) throw new IllegalArgumentException("Wallet name is required.");
        name = newName.trim();
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public WalletType getType() { return type; }
    public BigDecimal getBalance() { return balance; }
    public List<Transaction> getHistory() { return List.copyOf(history); }
    public Map<YearMonth, MonthlyBudget> getBudgets() { return Map.copyOf(budgets); }
    public List<SavingsGoal> getSavingsGoals() { return List.copyOf(goals()); }

    /** How much of the balance each goal holds, filling goals in stack order. */
    public List<BigDecimal> goalAllocations() {
        BigDecimal left = balance.max(BigDecimal.ZERO);
        List<BigDecimal> allocations = new ArrayList<>();
        for (SavingsGoal goal : goals()) {
            BigDecimal share = left.min(goal.getTarget());
            allocations.add(share);
            left = left.subtract(share);
        }
        return allocations;
    }

    private ArrayList<SavingsGoal> goals() {
        if (savingsGoals == null) {
            savingsGoals = new ArrayList<>();
            if (savingsGoal != null) savingsGoals.add(savingsGoal);
            savingsGoal = null;
        }
        return savingsGoals;
    }

    public BigDecimal expensesFor(YearMonth month, ZoneId zone) {
        return history.stream().filter(t -> t.getType() == TransactionType.EXPENSE)
                .filter(t -> YearMonth.from(t.getTimestamp().atZone(zone)).equals(month))
                .map(Transaction::getAmount).reduce(new BigDecimal("0.00"), BigDecimal::add);
    }

    /** Expense totals per category for one month, sorted by category name. */
    public Map<String, BigDecimal> expensesByCategory(YearMonth month, ZoneId zone) {
        Map<String, BigDecimal> totals = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        history.stream().filter(t -> t.getType() == TransactionType.EXPENSE)
                .filter(t -> YearMonth.from(t.getTimestamp().atZone(zone)).equals(month))
                .forEach(t -> totals.merge(t.getCategory(), t.getAmount(), BigDecimal::add));
        return totals;
    }

    /** Keeps history in date order; backdated entries slot in after same-time entries. */
    void append(Transaction transaction) {
        balance = balance.add(transaction.signedAmount());
        int index = history.size();
        while (index > 0 && history.get(index - 1).getTimestamp().isAfter(transaction.getTimestamp())) index--;
        history.add(index, transaction);
    }

    void remove(Transaction transaction) {
        if (!history.remove(transaction)) throw new IllegalArgumentException("Entry not found.");
        balance = balance.subtract(transaction.signedAmount());
    }

    void setBudget(MonthlyBudget budget) { budgets.put(budget.getMonth(), budget); }

    void removeBudget(YearMonth month) {
        if (budgets.remove(month) == null) throw new IllegalArgumentException("No budget is set for " + month + ".");
    }

    void addSavingsGoal(SavingsGoal goal) { goals().add(Objects.requireNonNull(goal)); }

    SavingsGoal removeSavingsGoal(int index) { return goals().remove(goalIndex(index)); }

    void moveSavingsGoal(int from, int to) { goals().add(goalIndex(to), goals().remove(goalIndex(from))); }

    private int goalIndex(int index) {
        if (index < 0 || index >= goals().size()) throw new IllegalArgumentException("Choose a listed goal number.");
        return index;
    }
}
