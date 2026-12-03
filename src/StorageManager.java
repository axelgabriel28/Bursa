import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Set;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Local, versioned Java serialization, optionally encrypted with a password (AES-256-GCM, PBKDF2 key).
 * Keep the lock for the entire CLI session.
 */
public final class StorageManager implements LedgerStorage {
    private static final String HEADER = "BURSA-1";
    private static final byte[] ENCRYPTED_MAGIC = "BURSA-ENC1".getBytes(StandardCharsets.US_ASCII);
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int PBKDF2_ITERATIONS = 310_000;
    public static final int MIN_PASSWORD_LENGTH = 8;
    private static final long MAX_BYTES = 64L * 1024 * 1024;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<String> ALLOWED = Set.of(
            "LedgerService", "Wallet", "WalletType",
            "Transaction", "TransactionType", "MonthlyBudget", "SavingsGoal",
            "java.util.LinkedHashMap", "java.util.HashMap", "java.util.ArrayList",
            "java.util.Map$Entry", "java.util.UUID", "java.lang.Object", "java.lang.String",
            "java.lang.Enum", "java.lang.Number", "java.math.BigDecimal", "java.math.BigInteger",
            "java.time.Ser", "java.time.Instant", "java.time.YearMonth",
            "java.time.ZoneId", "java.time.ZoneRegion", "java.time.ZoneOffset");

    /** Wrong password, or an encrypted file that was altered. */
    public static final class WrongPasswordException extends IOException {
        private static final long serialVersionUID = 1L;
        WrongPasswordException() { super("Wrong password (or the file was altered)."); }
    }

    private final Path file;
    private final FileChannel lockChannel;
    private final FileLock lock;
    private byte[] salt;
    private SecretKeySpec key; // null = save unencrypted

    public StorageManager(Path file) throws IOException {
        this.file = file.toAbsolutePath().normalize();
        if (this.file.getParent() == null) throw new IOException("Choose a file, not a drive: " + this.file);
        Files.createDirectories(this.file.getParent());
        lockChannel = FileChannel.open(this.file.resolveSibling(this.file.getFileName() + ".lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileLock acquired;
        try {
            acquired = lockChannel.tryLock();
        } catch (OverlappingFileLockException | IOException e) {
            lockChannel.close();
            throw new IOException("Cannot lock data file; another Bursa session may be open.", e);
        }
        if (acquired == null) {
            lockChannel.close();
            throw new IOException("Another Bursa session is using this data file.");
        }
        lock = acquired;
    }

    public Path getFile() { return file; }

    /** True when the file on disk is encrypted, so load needs a password. */
    public synchronized boolean fileIsEncrypted() throws IOException {
        requireOpen();
        if (!Files.exists(file)) return false;
        try (var input = Files.newInputStream(file)) {
            return Arrays.equals(ENCRYPTED_MAGIC, input.readNBytes(ENCRYPTED_MAGIC.length));
        }
    }

    /** True when saves will be encrypted. */
    public synchronized boolean hasPassword() { return key != null; }

    @Override public LedgerService load() throws IOException { return load(null); }

    /** Loads the ledger; password is ignored for unencrypted files and required for encrypted ones. */
    public synchronized LedgerService load(char[] password) throws IOException {
        requireOpen();
        if (!Files.exists(file)) return new LedgerService(ZoneId.of("Asia/Manila"));
        if (Files.size(file) > MAX_BYTES) throw new IOException("Data file exceeds the 64 MiB limit.");
        byte[] bytes = Files.readAllBytes(file);
        if (startsWithMagic(bytes)) {
            if (password == null) throw new WrongPasswordException();
            bytes = decrypt(bytes, password);
        }
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            input.setObjectInputFilter(info -> {
                if (info.depth() > 50 || info.references() > 1_000_000
                        || info.streamBytes() > MAX_BYTES || info.arrayLength() > 1_000_000) {
                    return ObjectInputFilter.Status.REJECTED;
                }
                Class<?> type = info.serialClass();
                if (type == null) return ObjectInputFilter.Status.UNDECIDED;
                while (type.isArray()) type = type.getComponentType();
                return type.isPrimitive() || ALLOWED.contains(type.getName())
                        ? ObjectInputFilter.Status.ALLOWED : ObjectInputFilter.Status.REJECTED;
            });
            if (!HEADER.equals(input.readUTF())) throw new IOException("Unsupported Bursa data version.");
            Object result = input.readObject();
            if (!(result instanceof LedgerService ledger)) throw new IOException("Invalid Bursa data file.");
            return ledger;
        } catch (ClassNotFoundException | RuntimeException e) {
            throw new IOException("Cannot load Bursa data. The original file was preserved.", e);
        }
    }

    /** Sets a new password (null removes it). Takes effect on the next save. */
    public synchronized void setPassword(char[] password) throws IOException {
        if (password == null) {
            key = null;
            salt = null;
            return;
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Use at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        byte[] newSalt = new byte[SALT_BYTES];
        RANDOM.nextBytes(newSalt);
        key = deriveKey(password, newSalt);
        salt = newSalt;
    }

    /** Checks the current password without changing anything. */
    public synchronized boolean passwordMatches(char[] password) throws IOException {
        return key != null && MessageDigest.isEqual(key.getEncoded(), deriveKey(password, salt).getEncoded());
    }

    /** Flush to disk, then atomically replace. Failure leaves the previous snapshot intact. */
    public synchronized void save(LedgerService ledger) throws IOException {
        requireOpen();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        synchronized (ledger) {
            try (ObjectOutputStream output = new ObjectOutputStream(buffer)) {
                output.writeUTF(HEADER);
                output.writeObject(ledger);
            }
        }
        byte[] bytes = key == null ? buffer.toByteArray() : encrypt(buffer.toByteArray());
        if (bytes.length > MAX_BYTES) throw new IOException("Data exceeds the 64 MiB limit.");
        Path temporary = Files.createTempFile(file.getParent(), "bursa-", ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                ByteBuffer data = ByteBuffer.wrap(bytes);
                while (data.hasRemaining()) channel.write(data);
                channel.force(true);
            }
            // Do not silently fall back to a non-atomic overwrite on unsupported file systems.
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    // Layout: magic | salt | iv | AES-GCM ciphertext+tag. Magic and salt are authenticated as AAD.
    private byte[] encrypt(byte[] plain) throws IOException {
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(iv);
        ByteBuffer prefix = ByteBuffer.allocate(ENCRYPTED_MAGIC.length + SALT_BYTES + IV_BYTES)
                .put(ENCRYPTED_MAGIC).put(salt).put(iv);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            cipher.updateAAD(prefix.array(), 0, ENCRYPTED_MAGIC.length + SALT_BYTES);
            byte[] sealed = cipher.doFinal(plain);
            return ByteBuffer.allocate(prefix.capacity() + sealed.length).put(prefix.array()).put(sealed).array();
        } catch (GeneralSecurityException e) {
            throw new IOException("Encryption failed.", e);
        }
    }

    /** On success, remembers the key and salt so later saves stay encrypted with the same password. */
    private byte[] decrypt(byte[] bytes, char[] password) throws IOException {
        int headerLength = ENCRYPTED_MAGIC.length + SALT_BYTES + IV_BYTES;
        if (bytes.length < headerLength + 16) throw new IOException("Encrypted file is truncated.");
        byte[] fileSalt = Arrays.copyOfRange(bytes, ENCRYPTED_MAGIC.length, ENCRYPTED_MAGIC.length + SALT_BYTES);
        byte[] iv = Arrays.copyOfRange(bytes, ENCRYPTED_MAGIC.length + SALT_BYTES, headerLength);
        SecretKeySpec fileKey = deriveKey(password, fileSalt);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, fileKey, new GCMParameterSpec(128, iv));
            cipher.updateAAD(bytes, 0, ENCRYPTED_MAGIC.length + SALT_BYTES);
            byte[] plain = cipher.doFinal(bytes, headerLength, bytes.length - headerLength);
            key = fileKey;
            salt = fileSalt;
            return plain;
        } catch (AEADBadTagException e) {
            throw new WrongPasswordException();
        } catch (GeneralSecurityException e) {
            throw new IOException("Decryption failed.", e);
        }
    }

    private static SecretKeySpec deriveKey(char[] password, byte[] salt) throws IOException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, PBKDF2_ITERATIONS, 256);
        try {
            byte[] raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return new SecretKeySpec(raw, "AES");
        } catch (GeneralSecurityException e) {
            throw new IOException("Key derivation failed.", e);
        } finally {
            spec.clearPassword();
        }
    }

    private static boolean startsWithMagic(byte[] bytes) {
        return bytes.length >= ENCRYPTED_MAGIC.length
                && Arrays.equals(ENCRYPTED_MAGIC, Arrays.copyOf(bytes, ENCRYPTED_MAGIC.length));
    }

    private void requireOpen() throws IOException {
        if (!lock.isValid()) throw new IOException("Storage manager is closed.");
    }

    @Override public synchronized void close() throws IOException {
        try { lock.release(); } finally { lockChannel.close(); }
    }
}
