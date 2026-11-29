package com.unev.farmjm.security;

import com.unev.farmjm.config.AppConfig;

import javax.crypto.Cipher;
import javax.crypto.AEADBadTagException;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Pattern;

/** Cifra secretos TOTP con AES-256-GCM y conserva compatibilidad para migrar valores Base32 antiguos. */
public final class TotpSecretProtector {

    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int KEY_BYTES = 32;
    private static final Pattern LEGACY_BASE32 = Pattern.compile("[A-Z2-7]{32}");
    private static final SecureRandom RANDOM = new SecureRandom();

    private TotpSecretProtector() { }

    public static boolean configurada() {
        try { claveConfigurada(); return true; }
        catch (IllegalStateException e) { return false; }
    }

    /** Formato compacto de 64 caracteres para conservar compatibilidad con VARCHAR(64). */
    public static String proteger(String secretoBase32) {
        return proteger(secretoBase32, claveConfigurada(), RANDOM);
    }

    static String proteger(String secretoBase32, byte[] clave, SecureRandom random) {
        validarClave(clave);
        byte[] semilla = Totp.decodificarBase32(secretoBase32);
        if (semilla.length != 20) throw new IllegalArgumentException("El secreto TOTP no tiene el tamaño esperado.");

        // El guion y el guion bajo no aparecen en Base32. Sirven para distinguir
        // de forma inequívoca los registros cifrados de las claves antiguas.
        for (int intento = 0; intento < 256; intento++) {
            byte[] nonce = new byte[NONCE_BYTES];
            random.nextBytes(nonce);
            byte[] cifrado = ejecutar(Cipher.ENCRYPT_MODE, semilla, clave, nonce);
            byte[] sobre = new byte[nonce.length + cifrado.length];
            System.arraycopy(nonce, 0, sobre, 0, nonce.length);
            System.arraycopy(cifrado, 0, sobre, nonce.length, cifrado.length);
            String codificado = Base64.getUrlEncoder().withoutPadding().encodeToString(sobre);
            Arrays.fill(cifrado, (byte) 0);
            Arrays.fill(sobre, (byte) 0);
            if (codificado.startsWith("-") || codificado.startsWith("_")) return codificado;
        }
        throw new IllegalStateException("No se pudo generar el formato cifrado del secreto 2FA.");
    }

    /** Descifra el formato nuevo o devuelve claves antiguas para una migración gradual. */
    public static String revelar(String almacenado) {
        if (almacenado == null || almacenado.isBlank()) return null;
        if (LEGACY_BASE32.matcher(almacenado).matches()) return almacenado;
        return revelar(almacenado, claveConfigurada());
    }

    static String revelar(String almacenado, byte[] clave) {
        validarClave(clave);
        if (!esProtegido(almacenado)) throw new IllegalStateException("El secreto 2FA almacenado tiene un formato no válido.");
        byte[] sobre;
        try { sobre = Base64.getUrlDecoder().decode(almacenado); }
        catch (IllegalArgumentException e) { throw new IllegalStateException("El secreto 2FA almacenado no se puede leer.", e); }
        byte[] nonce = Arrays.copyOfRange(sobre, 0, NONCE_BYTES);
        byte[] cifrado = Arrays.copyOfRange(sobre, NONCE_BYTES, sobre.length);
        try {
            byte[] semilla = ejecutar(Cipher.DECRYPT_MODE, cifrado, clave, nonce);
            if (semilla.length != 20) throw new IllegalStateException("El secreto 2FA almacenado tiene un tamaño no válido.");
            return Totp.base32(semilla);
        } finally {
            Arrays.fill(sobre, (byte) 0);
            Arrays.fill(nonce, (byte) 0);
            Arrays.fill(cifrado, (byte) 0);
        }
    }

    public static boolean esProtegido(String valor) {
        if (valor == null || valor.length() != 64 || !(valor.startsWith("-") || valor.startsWith("_"))) return false;
        try { return Base64.getUrlDecoder().decode(valor).length == NONCE_BYTES + 20 + 16; }
        catch (IllegalArgumentException e) { return false; }
    }

    private static byte[] claveConfigurada() {
        String valor = AppConfig.get("security.totp.encryption.key", "");
        if (valor.isBlank() || valor.equals("BASE64_URLSAFE_DE_32_BYTES")) {
            throw new IllegalStateException("Configure FARMJM_SECURITY_TOTP_ENCRYPTION_KEY antes de activar la verificación 2FA.");
        }
        try {
            byte[] clave = Base64.getUrlDecoder().decode(valor.trim());
            validarClave(clave);
            return clave;
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("La clave de cifrado 2FA debe ser Base64 URL-safe de 32 bytes.", e);
        }
    }

    private static void validarClave(byte[] clave) {
        if (clave == null || clave.length != KEY_BYTES)
            throw new IllegalStateException("La clave de cifrado 2FA debe contener exactamente 32 bytes.");
    }

    private static byte[] ejecutar(int modo, byte[] entrada, byte[] clave, byte[] nonce) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(modo, new SecretKeySpec(clave, "AES"), new GCMParameterSpec(TAG_BITS, nonce));
            return cipher.doFinal(entrada);
        } catch (AEADBadTagException e) {
            throw new IllegalStateException("No se pudo descifrar el secreto 2FA. Compruebe que FARMJM_SECURITY_TOTP_ENCRYPTION_KEY no haya cambiado.", e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo proteger el secreto 2FA.", e);
        }
    }
}
