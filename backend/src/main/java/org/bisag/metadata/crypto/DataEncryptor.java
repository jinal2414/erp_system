package org.bisag.metadata.crypto;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Security;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;

import org.bouncycastle.crypto.BufferedBlockCipher;
import org.bouncycastle.crypto.InvalidCipherTextException;
import org.bouncycastle.crypto.engines.AESEngine;
import org.bouncycastle.crypto.modes.CFBBlockCipher;
import org.bouncycastle.crypto.params.KeyParameter;
import org.bouncycastle.crypto.params.ParametersWithIV;
import org.bouncycastle.jce.provider.BouncyCastleProvider;

public class DataEncryptor {

    // Constants matching DataDecryptor and frontend
    private static final int PUBLIC_KEY_SIZE = 294;
    private static final int EID_SIZE = 32;
    private static final int SECRET_KEY_SIZE = 256;
    private static final String TRANSFORMATION = "RSA/ECB/OAEPWITHSHA-256ANDMGF1PADDING";
    private static final String SECURITY_PROVIDER = "BC";
    private static final String DIGEST_ALGORITHM = "SHA-256";
    private static final String MASKING_FUNCTION = "MGF1";
    private static final int VECTOR_SIZE = 16;
    private static final int HMAC_SIZE = 32;
    private static final int BLOCK_SIZE = 128;
    private static final byte[] HEADER_DATA = "VERSION_1.0".getBytes();

    private KeyStore.PrivateKeyEntry privateKey;
    private PublicKey publicKey;
    private PublicKey frontendPublicKey;

    static {
        Security.addProvider(new BouncyCastleProvider());
    }

    /**
     * Constructor - uses backend keystore but encrypts with frontend's public key
     */
    public DataEncryptor(String keyStoreFile, char[] keyStorePassword, String frontendPublicKeyPem) throws Exception {
        this.privateKey = getKeyFromFile(keyStoreFile, keyStorePassword);
        this.publicKey = privateKey.getCertificate().getPublicKey();

        // Parse frontend's public key for encrypting responses
        this.frontendPublicKey = parseFrontendPublicKey(frontendPublicKeyPem);

        if (privateKey == null) {
            throw new RuntimeException("Key could not be read for encryption. Please check keystore configuration.");
        }

        if (frontendPublicKey == null) {
            throw new RuntimeException("Frontend public key could not be parsed. Please check configuration.");
        }
    }

    /**
     * Encrypt data in the same format expected by frontend DataDecryptor
     */
    public String encrypt(String plainText) throws Exception {
        if (plainText == null || plainText.isEmpty()) {
            throw new Exception("Plain text data cannot be null or empty.");
        }

        // Convert string to bytes
        byte[] plainData = plainText.getBytes("UTF-8");

        // Generate random IV (32 bytes as expected by frontend)
        byte[] iv = new byte[EID_SIZE];
        new SecureRandom().nextBytes(iv);

        // Generate random AES secret key (32 bytes for AES-256)
        byte[] secretKey = new byte[32];
        new SecureRandom().nextBytes(secretKey);

        // Add HMAC to plain data for integrity validation
        byte[] dataWithHMAC = addHMACToData(plainData);

        // Encrypt the data with AES-CFB
        byte[] encryptedData = encryptDataWithAES(dataWithHMAC, secretKey, iv);

        // Encrypt the secret key with RSA-OAEP using FRONTEND's public key
        byte[] encryptedSecretKey = encryptSecretKeyWithRSA(secretKey, frontendPublicKey, iv);

        // Pad the encrypted secret key to exactly SECRET_KEY_SIZE bytes
        byte[] paddedSecretKey = new byte[SECRET_KEY_SIZE];
        System.arraycopy(encryptedSecretKey, 0, paddedSecretKey, 0,
                Math.min(encryptedSecretKey.length, SECRET_KEY_SIZE));

        // Get public key data
        byte[] publicKeyData = getPublicKeyData();

        // Combine all parts in the exact order expected by frontend:
        // [HEADER_DATA][PUBLIC_KEY_DATA][IV][ENCRYPTED_SECRET_KEY][ENCRYPTED_DATA]
        int totalLength = HEADER_DATA.length + PUBLIC_KEY_SIZE + EID_SIZE + SECRET_KEY_SIZE + encryptedData.length;
        byte[] combinedData = new byte[totalLength];

        int offset = 0;

        // Add header version
        System.arraycopy(HEADER_DATA, 0, combinedData, offset, HEADER_DATA.length);
        offset += HEADER_DATA.length;

        // Add public key data
        System.arraycopy(publicKeyData, 0, combinedData, offset, PUBLIC_KEY_SIZE);
        offset += PUBLIC_KEY_SIZE;

        // Add IV
        System.arraycopy(iv, 0, combinedData, offset, EID_SIZE);
        offset += EID_SIZE;

        // Add encrypted secret key (padded)
        System.arraycopy(paddedSecretKey, 0, combinedData, offset, SECRET_KEY_SIZE);
        offset += SECRET_KEY_SIZE;

        // Add encrypted data
        System.arraycopy(encryptedData, 0, combinedData, offset, encryptedData.length);

        // Convert to base64 for transmission
        String base64Data = Base64.getEncoder().encodeToString(combinedData);

        return base64Data;
    }

    private byte[] addHMACToData(byte[] plainData) throws Exception {
        // Generate SHA-256 hash of the data
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(plainData);

        // Create combined data: [32-byte hash][original data]
        byte[] combinedData = new byte[HMAC_SIZE + plainData.length];
        System.arraycopy(hash, 0, combinedData, 0, HMAC_SIZE);
        System.arraycopy(plainData, 0, combinedData, HMAC_SIZE, plainData.length);

        return combinedData;
    }

    private byte[] encryptDataWithAES(byte[] plainData, byte[] secretKey, byte[] iv) throws Exception {
        try {
            byte[] aesIV = new byte[VECTOR_SIZE];
            System.arraycopy(iv, 0, aesIV, 0, VECTOR_SIZE); // Use first 16 bytes

            BufferedBlockCipher cipher = new BufferedBlockCipher(new CFBBlockCipher(new AESEngine(), BLOCK_SIZE));
            KeyParameter key = new KeyParameter(secretKey);

            cipher.init(true, new ParametersWithIV(key, aesIV)); // true for encryption

            int outputSize = cipher.getOutputSize(plainData.length);
            byte[] result = new byte[outputSize];
            int processLen = cipher.processBytes(plainData, 0, plainData.length, result, 0);
            cipher.doFinal(result, processLen);

            return result;
        } catch (InvalidCipherTextException txtExp) {
            throw new Exception("Encrypting data using AES failed", txtExp);
        }
    }

    private byte[] encryptSecretKeyWithRSA(byte[] secretKey, PublicKey publicKey, byte[] iv) throws Exception {
        try {
            Cipher rsaCipher = Cipher.getInstance(TRANSFORMATION, SECURITY_PROVIDER);

            PSource pSrc = new PSource.PSpecified(iv);

            rsaCipher.init(Cipher.ENCRYPT_MODE, publicKey,
                    new OAEPParameterSpec(DIGEST_ALGORITHM, MASKING_FUNCTION,
                            MGF1ParameterSpec.SHA256, pSrc));

            return rsaCipher.doFinal(secretKey);
        } catch (GeneralSecurityException e) {
            e.printStackTrace();
            throw new Exception("Failed to encrypt AES secret key using RSA.", e);
        }
    }

    private byte[] getPublicKeyData() throws Exception {
        try {
            // Get the public key in encoded format
            byte[] keyData = publicKey.getEncoded();

            // Pad or truncate to exactly PUBLIC_KEY_SIZE bytes
            byte[] publicKeyData = new byte[PUBLIC_KEY_SIZE];
            int copyLength = Math.min(keyData.length, PUBLIC_KEY_SIZE);
            System.arraycopy(keyData, 0, publicKeyData, 0, copyLength);

            return publicKeyData;
        } catch (Exception e) {
            System.err.println("Could not extract public key data: " + e.getMessage());
            // Return zero-filled array as fallback
            return new byte[PUBLIC_KEY_SIZE];
        }
    }

    private KeyStore.PrivateKeyEntry getKeyFromFile(String keyStoreFile, char[] keyStorePassword) throws Exception {
        // try {
        // KeyStore keyStore = KeyStore.getInstance("PKCS12");
        // try (InputStream keyStoreStream = new
        // ClassPathResource(keyStoreFile).getInputStream()) {
        // keyStore.load(keyStoreStream, keyStorePassword);
        // }
        // PrivateKey privateKey = (PrivateKey)
        // keyStore.getKey(keyStore.aliases().nextElement(),
        // keyStorePassword);
        // return new KeyStore.PrivateKeyEntry(privateKey,
        // keyStore.getCertificateChain(keyStore.aliases().nextElement()));
        // } catch (Exception e) {
        // System.out.println("Error loading keystore: " + e.getMessage());
        // // Optionally, rethrow as a runtime exception or handle as needed
        // }
        try {
            // Load the KeyStore and get the signing key and certificate.
            KeyStore ks = KeyStore.getInstance("PKCS12");
            java.io.FileInputStream keyFileStream = new java.io.FileInputStream(keyStoreFile);
            ks.load(keyFileStream, keyStorePassword);
            String alias = ks.aliases().nextElement();

            KeyStore.PrivateKeyEntry entry = (KeyStore.PrivateKeyEntry) ks.getEntry(
                    alias, new KeyStore.PasswordProtection(keyStorePassword));

            if (entry == null) {
                throw new Exception("Key not found for the given alias.");
            }

            keyFileStream.close();

            return entry;
        } catch (Exception e) {
            e.printStackTrace();
            // throw new Exception("Failed to load keystore: " + e.getMessage(), e);
        }
        return null;
    }

    private PublicKey parseFrontendPublicKey(String frontendPublicKeyPem) throws Exception {
        try {
            // Remove PEM headers and decode base64
            String publicKeyPEM = frontendPublicKeyPem
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");

            byte[] encoded = java.util.Base64.getDecoder().decode(publicKeyPEM);

            // Create public key from encoded bytes
            X509EncodedKeySpec keySpec = new X509EncodedKeySpec(encoded);
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");

            return keyFactory.generatePublic(keySpec);
        } catch (Exception e) {
            System.err.println("Failed to parse frontend public key: " + e.getMessage());
            throw new Exception("Could not parse frontend public key from PEM format", e);
        }
    }
}