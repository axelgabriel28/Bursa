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
    /** Names of deleted wallets, so old transfer lines stay readable. Null in files saved before deletion existed. */
    private LinkedHashMap<UUID, String> deletedWallets;

    public LedgerService(ZoneId zone) { this.zone = Objects.requireNonNull(zone); }
    public ZoneId getZone() { return zone; }

    public synchronized Wallet createWallet(String name, WalletType type) {
        Wallet wallet = new Wallet(name, type);
        requireUniqueName(wallet.getName(), null);
        wallets.put(wallet.getId(), wallet);
        return wallet;
    }

    public synchronized void renameWallet(UUID walletId, String name) {
        Wallet wallet = getWallet(walletId);
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Wallet name is required.");
        requireUniqueName(name.trim(), walletId);
        wallet.rename(name);
    }

    /** Removes the wallet and whatever balance it still holds; callers transfer the balance out first if wanted. */
    public synchronized void deleteWallet(UUID walletId) {
        Wallet wallet = getWallet(walletId);
        if (deletedWallets == null) deletedWallets = new LinkedHashMap<>();
        deletedWallets.put(walletId, wallet.getName());
        wallets.remove(walletId);
    }

    /** Current name, "Name (deleted)" for a deleted wallet, or "unknown wallet". */
    public synchronized String walletName(UUID walletId) {
        Wallet wallet = wallets.get(walletId);
        if (wallet != null) return wallet.getName();
        String deleted = deletedWallets == null ? null : deletedWallets.get(walletId);
        return deleted == null ? "unknown wallet" : deleted + " (deleted)";
    }

    public synchronized List<Wallet> getWallets() { return List.copyOf(wallets.values()); }

    public synchronized Wallet getWallet(UUID id) {
        Wallet wallet = wallets.get(id);
        if (wallet == null) throw new IllegalArgumentException("Wallet not found: " + id);
        return wallet;
    }

    public synchronized Transaction addTransaction(UUID walletId, TransactionType type,
                                                    BigDecimal amount, String category) {
        return addTransaction(walletId, type, amount, category, Instant.now());
    }

    public synchronized Transaction addTransaction(UUID walletId, TransactionType type,
                                                    BigDecimal amount, String category, Instant timestamp) {
        if (type != TransactionType.INCOME && type != TransactionType.EXPENSE) {
            throw new IllegalArgumentException("Use transfer() for inter-wallet transfers.");
        }
        Wallet wallet = getWallet(walletId);
        Transaction entry = new Transaction(requirePast(timestamp), type, amount, category, null, null);
        if (type == TransactionType.EXPENSE) requireFunds(wallet, entry.getAmount());
        wallet.append(entry);
        return entry;
    }

    public synchronized UUID transfer(UUID sourceId, UUID destinationId, BigDecimal amount) {
        return transfer(sourceId, destinationId, amount, Instant.now(), "Transfer");
    }

    /** Validates both wallets and constructs both entries before changing either balance. */
    public synchronized UUID transfer(UUID sourceId, UUID destinationId, BigDecimal amount,
                                      Instant timestamp, String category) {
        Wallet source = getWallet(sourceId);
        Wallet destination = getWallet(destinationId);
        if (sourceId.equals(destinationId)) throw new IllegalArgumentException("Choose two different wallets.");
        BigDecimal value = Money.positive(amount);
        requireFunds(source, value);
        UUID transferId = UUID.randomUUID();
        Instant when = requirePast(timestamp);
        Transaction debit = new Transaction(when, TransactionType.TRANSFER_OUT,
                value, category, transferId, destinationId);
        Transaction credit = new Transaction(when, TransactionType.TRANSFER_IN,
                value, category, transferId, sourceId);
        source.append(debit);
        destination.append(credit);
        return transferId;
    }

    /**
     * Removes an entry. A transfer loses both halves (only the surviving half if the other wallet was deleted).
     * Refused when any affected wallet would end below zero.
     */
    public synchronized void removeTransaction(UUID walletId, UUID transactionId) {
        Wallet wallet = getWallet(walletId);
        Transaction entry = wallet.getHistory().stream().filter(t -> t.getId().equals(transactionId))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Entry not found."));
        Wallet other = null;
        Transaction twin = null;
        if (entry.getTransferId() != null) {
            other = wallets.get(entry.getCounterpartyWalletId());
            if (other != null) {
                twin = other.getHistory().stream().filter(t -> entry.getTransferId().equals(t.getTransferId()))
                        .findFirst().orElse(null);
            }
        }
        requireNotNegative(wallet, entry);
        if (twin != null) requireNotNegative(other, twin);
        wallet.remove(entry);
        if (twin != null) other.remove(twin);
    }

    public synchronized void setBudget(UUID walletId, YearMonth month, BigDecimal limit) {
        getWallet(walletId).setBudget(new MonthlyBudget(month, limit));
    }

    /** Removes one month's limit; the expenses it tracked stay. */
    public synchronized void removeBudget(UUID walletId, YearMonth month) { getWallet(walletId).removeBudget(month); }

    /** Adds a goal to the end of the wallet's stack. */
    public synchronized void addSavingsGoal(UUID walletId, String name, BigDecimal target) {
        getWallet(walletId).addSavingsGoal(new SavingsGoal(name, target));
    }

    /** Index is 0-based; returns the removed goal. */
    public synchronized SavingsGoal removeSavingsGoal(UUID walletId, int index) {
        return getWallet(walletId).removeSavingsGoal(index);
    }

    /** Moves a goal to a new 0-based position, changing which goal the balance fills first. */
    public synchronized void moveSavingsGoal(UUID walletId, int from, int to) {
        getWallet(walletId).moveSavingsGoal(from, to);
    }

    private void requireUniqueName(String name, UUID except) {
        for (Wallet wallet : wallets.values()) {
            if (!wallet.getId().equals(except) && wallet.getName().equalsIgnoreCase(name)) {
                throw new IllegalArgumentException("A pouch named " + wallet.getName() + " already exists.");
            }
        }
    }

    private static Instant requirePast(Instant timestamp) {
        if (Objects.requireNonNull(timestamp).isAfter(Instant.now())) {
            throw new IllegalArgumentException("Entries cannot be dated in the future.");
        }
        return timestamp;
    }

    private static void requireNotNegative(Wallet wallet, Transaction removed) {
        if (wallet.getBalance().subtract(removed.signedAmount()).signum() < 0) {
            throw new IllegalArgumentException("Removing this entry would leave " + wallet.getName() + " below zero.");
        }
    }

    private static void requireFunds(Wallet wallet, BigDecimal amount) {
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new IllegalArgumentException("Insufficient funds in " + wallet.getName() + ".");
        }
    }
}
