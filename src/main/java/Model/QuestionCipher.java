package Model;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

/**
 * Encrypts the question bank with AES-256 in GCM mode (SEC-1). GCM also
 * checks the data, so a file changed by hand is refused instead of read.
 *
 * <p>File layout: "LQB1", 16 bytes salt, 12 bytes IV, then the encrypted
 * text with its tag. The key is made from the game's passphrase and the
 * salt with PBKDF2, and a new salt and IV are used on every save.
 */
final class QuestionCipher {
    private static final byte[] MAGIC = "LQB1".getBytes(StandardCharsets.US_ASCII);
    private static final char[] PASSPHRASE = "Alligator-Ludo-question-bank".toCharArray();
    private static final int SALT = 16;
    private static final int IV = 12;
    private static final int TAG_BITS = 128;
    private static final int KEY_ITERATIONS = 65_536;

    private final SecureRandom random = new SecureRandom();

    byte[] encrypt(String text) {
        try {
            byte[] salt = new byte[SALT];
            byte[] iv = new byte[IV];
            random.nextBytes(salt);
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(salt), new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(MAGIC);
            byte[] data = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.allocate(MAGIC.length + SALT + IV + data.length)
                    .put(MAGIC).put(salt).put(iv).put(data).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Couldn't encrypt the question bank", e);
        }
    }

    /** @throws IllegalStateException if the file is not a bank or was changed */
    String decrypt(byte[] file) {
        if (file.length < MAGIC.length + SALT + IV + TAG_BITS / 8
                || !Arrays.equals(Arrays.copyOf(file, MAGIC.length), MAGIC)) {
            throw new IllegalStateException("The question bank file is damaged");
        }
        try {
            ByteBuffer in = ByteBuffer.wrap(file, MAGIC.length, file.length - MAGIC.length);
            byte[] salt = new byte[SALT];
            byte[] iv = new byte[IV];
            in.get(salt).get(iv);
            byte[] data = new byte[in.remaining()];
            in.get(data);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(salt), new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(MAGIC);
            return new String(cipher.doFinal(data), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("The question bank file was changed outside the game", e);
        }
    }

    /** The AES key for {@code salt}, made from the game's passphrase (slow on purpose: PBKDF2). */
    static SecretKeySpec key(byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(PASSPHRASE, salt, KEY_ITERATIONS, 256);
        try {
            byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return new SecretKeySpec(key, "AES");
        } finally {
            spec.clearPassword();
        }
    }
}
