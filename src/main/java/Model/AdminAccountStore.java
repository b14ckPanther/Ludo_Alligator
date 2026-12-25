package Model;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Base64;
import java.util.Properties;

/**
 * Reads and writes the admin account, admin.properties in the data folder
 * (DB-5). Only the salt and hash of the password are in the file (SEC-2).
 */
public final class AdminAccountStore {
    private final Path file;

    public AdminAccountStore(Path file) {
        this.file = file;
    }

    /** The saved account. If there is none yet, the default one is made and saved (SRS 2.1.8). */
    public synchronized AdminAccount load() {
        if (!Files.exists(file)) {
            AdminAccount account = AdminAccount.createDefault();
            save(account);
            return account;
        }
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(in);
            Base64.Decoder b64 = Base64.getDecoder();
            AdminAccount account = new AdminAccount(p.getProperty("username"), b64.decode(p.getProperty("salt")),
                    b64.decode(p.getProperty("hash")), Integer.parseInt(p.getProperty("iterations")),
                    Boolean.parseBoolean(p.getProperty("mustChangePassword")));
            // other values would stop the password check with an error, or make it take minutes
            if (account.username() == null || account.salt().length == 0
                    || account.iterations() < 1 || account.iterations() > 10 * PasswordHasher.ITERATIONS) {
                throw new IllegalArgumentException("A value is not possible");
            }
            return account;
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't read the admin account", e);
        } catch (RuntimeException e) {
            throw new IllegalStateException("The admin account file is damaged", e);
        }
    }

    public synchronized void save(AdminAccount account) {
        Properties p = new Properties();
        Base64.Encoder b64 = Base64.getEncoder();
        p.setProperty("username", account.username());
        p.setProperty("salt", b64.encodeToString(account.salt()));
        p.setProperty("hash", b64.encodeToString(account.hash()));
        p.setProperty("iterations", String.valueOf(account.iterations()));
        p.setProperty("mustChangePassword", String.valueOf(account.mustChangePassword()));
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                p.store(out, "Ludo Alligator admin account (PBKDF2-SHA256)");
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Couldn't save the admin account", e);
        }
    }
}
