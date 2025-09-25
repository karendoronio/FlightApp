package flightapp;

import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.KeySpec;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

import java.security.SecureRandom;
import java.util.Collections;
import java.util.Comparator;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;


/**
 * A collection of utility methods to help with managing passwords
 */
public class PasswordUtils {
  /**
   * Generates a cryptographically-secure salted password.
   */
  public static byte[] saltAndHashPassword(String password) {
    byte[] salt = generateSalt();
    byte[] saltedHash = hashWithSalt(password, salt);


    // single byte array big enough for combination of salt and salted hash
    byte[] combined = new byte[salt.length + saltedHash.length]; 
    for (int i = 0; i < combined.length; i++) { // iterates through space in combo
      // adds everything from salt first, then concatenates saltedHash
      combined[i] = i < salt.length ? salt[i] : saltedHash[i - salt.length];
    }
    return combined;
  }

  /**
   * Verifies whether the plaintext password can be hashed to provided salted hashed password.
   */
  public static boolean plaintextMatchesSaltedHash(String plaintext, byte[] saltedHashed) {

    // Deconstruct salted hashed password
    byte[] salt = new byte[SALT_LENGTH_BYTES]; 
    byte[] hashed = new byte[saltedHashed.length - SALT_LENGTH_BYTES];

    for (int i = 0; i < saltedHashed.length; i ++) {
      if (i < salt.length) {
        salt[i] = saltedHashed[i];
      } else {
        hashed[i - salt.length] = saltedHashed[i];
      }
    }
    byte[] userInputHash = hashWithSalt(plaintext, salt);
    for (int i = 0; i < userInputHash.length; i++) {
      if (hashed[i] != userInputHash[i]) {
      return false; 
      }
    }
    return true;
  }
  
  // Password hashing parameter constants.
  private static final int HASH_STRENGTH = 65536;
  private static final int KEY_LENGTH_BYTES = 128;
  private static final int SALT_LENGTH_BYTES = 16;

  /**
   * Generate a small bit of randomness to serve as a password "salt"
   */
  static byte[] generateSalt() {
    SecureRandom rand = new SecureRandom();
    byte[] salt = new byte[SALT_LENGTH_BYTES];
    rand.nextBytes(salt);
    return salt;
  }

  /**
   * Uses the provided salt to generate a cryptographically-secure hash of the provided password.
   * The resultant byte array will be KEY_LENGTH_BYTES bytes long.
   */
  static byte[] hashWithSalt(String password, byte[] salt)
    throws IllegalStateException {
    // Specify the hash parameters, including the salt
    KeySpec spec = new PBEKeySpec(password.toCharArray(), salt,
                                  HASH_STRENGTH, KEY_LENGTH_BYTES * 8 /* length in bits */);

    // Hash the whole thing
    SecretKeyFactory factory = null;
    byte[] hash = null; 
    try {
      factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
      hash = factory.generateSecret(spec).getEncoded();
      return hash;
    } catch (NoSuchAlgorithmException | InvalidKeySpecException ex) {
      throw new IllegalStateException();
    }
  }

}
