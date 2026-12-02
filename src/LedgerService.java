import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Single mutation boundary. Synchronized operations serialize balance changes and saves. */
public final class LedgerService implements Serializable {
    private static final long serialVersionUID = 1L;
    private final LinkedHashMap<UUID, Wallet> wallets = new LinkedHashMap<>();
    private final ZoneId zone;

    public LedgerService(ZoneId zone) { this.zone = Objects.requireNonNull(zone); }
    public ZoneId getZone() { return zone; }

    public synchronized Wallet createWallet(String name, WalletType type) {
        Wallet wallet = new Wallet(name, type);
        wallets.put(wallet.getId(), wallet);
        return wallet;
    }

    public synchronized List<Wallet> getWallets() { return List.copyOf(wallets.values()); }

    public synchronized Wallet getWallet(UUID id) {
        Wallet wallet = wallets.get(id);
        if (wallet == null) throw new IllegalArgumentException("Wallet not found: " + id);
        return wallet;
    }

    public synchronized Transaction addTransaction(UUID walletId, TransactionType type,
                                                    BigDecimal amount, String category) {
        if (type != TransactionType.INCOME && type != TransactionType.EXPENSE) {
            throw new IllegalArgumentException("Use transfer() for inter-wallet transfers.");
        }
        Wallet wallet = getWallet(walletId);
        Transaction entry = new Transaction(Instant.now(), type, amount, category, null, null);
        if (type == TransactionType.EXPENSE) requireFunds(wallet, entry.getAmount());
        wallet.append(entry);
        return entry;
    }

    /** Validates both wallets and constructs both entries before changing either balance. */
    public synchronized UUID transfer(UUID sourceId, UUID destinationId, BigDecimal amount) {
        Wallet source = getWallet(sourceId);
        Wallet destination = getWallet(destinationId);
        if (sourceId.equals(destinationId)) throw new IllegalArgumentException("Choose two different wallets.");
        BigDecimal value = Money.positive(amount);
        requireFunds(source, value);
        UUID transferId = UUID.randomUUID();
        Instant timestamp = Instant.now();
        Transaction debit = new Transaction(timestamp, TransactionType.TRANSFER_OUT,
                value, "Transfer", transferId, destinationId);
        Transaction credit = new Transaction(timestamp, TransactionType.TRANSFER_IN,
                value, "Transfer", transferId, sourceId);
        source.append(debit);
        destination.append(credit);
        return transferId;
    }

    public synchronized void setBudget(UUID walletId, YearMonth month, BigDecimal limit) {
        getWallet(walletId).setBudget(new MonthlyBudget(month, limit));
    }

    public synchronized void setSavingsGoal(UUID walletId, String name, BigDecimal target) {
        getWallet(walletId).setSavingsGoal(new SavingsGoal(name, target));
    }

    /** Deletes a wallet with its history, budgets, and goal. Other wallets keep their transfer entries. */
    public synchronized Wallet deleteWallet(UUID walletId) {
        Wallet wallet = getWallet(walletId);
        wallets.remove(walletId);
        return wallet;
    }

    /** Deletes every wallet and all of their saved data. */
    public synchronized int deleteAllWallets() {
        int count = wallets.size();
        wallets.clear();
        return count;
    }

    public synchronized void deleteBudget(UUID walletId, YearMonth month) {
        if (!getWallet(walletId).removeBudget(month)) {
            throw new IllegalArgumentException("No budget set for " + month + ".");
        }
    }

    public synchronized void deleteSavingsGoal(UUID walletId) {
        Wallet wallet = getWallet(walletId);
        if (!wallet.clearSavingsGoal()) throw new IllegalArgumentException(wallet.getName() + " has no savings goal.");
    }

    /**
     * Deletes a journal entry and reverses its balance effect. A transfer is deleted on both sides
     * when the other wallet still exists. Rejected when a balance would become negative.
     */
    public synchronized void deleteTransaction(UUID walletId, UUID transactionId) {
        Wallet wallet = getWallet(walletId);
        Transaction entry = wallet.getHistory().stream().filter(t -> t.getId().equals(transactionId))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Entry not found in " + wallet.getName() + "."));
        Wallet other = null;
        Transaction linked = null;
        if (entry.getTransferId() != null) {
            other = wallets.get(entry.getCounterpartyWalletId());
            if (other != null) {
                linked = other.getHistory().stream()
                        .filter(t -> entry.getTransferId().equals(t.getTransferId())).findFirst().orElse(null);
            }
        }
        requireNonNegativeAfterRemoval(wallet, entry);
        if (linked != null) requireNonNegativeAfterRemoval(other, linked);
        wallet.remove(entry);
        if (linked != null) other.remove(linked);
    }

    private static void requireNonNegativeAfterRemoval(Wallet wallet, Transaction entry) {
        if (wallet.getBalance().subtract(entry.signedAmount()).signum() < 0) {
            throw new IllegalArgumentException("Deleting this entry would make " + wallet.getName() + " negative.");
        }
    }

    private static void requireFunds(Wallet wallet, BigDecimal amount) {
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new IllegalArgumentException("Insufficient funds in " + wallet.getName() + ".");
        }
    }
}
