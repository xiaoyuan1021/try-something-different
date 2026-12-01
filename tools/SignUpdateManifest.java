import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.util.Base64;
import java.util.HexFormat;

/** Signs the exact release manifest bytes using the same local key as the debug APK. */
final class SignUpdateManifest {
    public static void main(String[] args) throws Exception {
        if (args.length != 4) {
            throw new IllegalArgumentException("Expected manifest, envelope, Android debug keystore, APK signer fingerprint");
        }
        byte[] payload = Files.readAllBytes(Path.of(args[0]));
        char[] password = "android".toCharArray();
        KeyStore store = KeyStore.getInstance(Path.of(args[2]).toFile(), password);
        var certificate = store.getCertificate("androiddebugkey");
        String fingerprint = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded()));
        if (!fingerprint.equalsIgnoreCase(args[3])) {
            throw new IllegalArgumentException("Manifest key does not match the verified APK signer");
        }
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign((PrivateKey) store.getKey("androiddebugkey", password));
        signer.update(payload);
        byte[] signature = signer.sign();
        signer.initVerify(certificate.getPublicKey());
        signer.update(payload);
        if (!signer.verify(signature)) throw new IllegalStateException("Manifest signature verification failed");

        Base64.Encoder encoder = Base64.getEncoder();
        String envelope = "{\"payload\":\"" + encoder.encodeToString(payload) +
                "\",\"signature\":\"" + encoder.encodeToString(signature) + "\"}\n";
        Files.writeString(Path.of(args[1]), envelope, StandardCharsets.UTF_8);
    }
}
