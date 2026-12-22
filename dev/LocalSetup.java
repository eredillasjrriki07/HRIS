import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Key;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;

/**
 * Creates the secrets for local development in .local/, which Git ignores.
 * Run once from the project root: java dev/LocalSetup.java
 */
class LocalSetup {

    public static void main(String[] args) throws Exception {
        if (!Files.exists(Path.of("compose.yaml"))) {
            System.err.println("Run this from the project root: java dev/LocalSetup.java");
            System.exit(1);
        }
        Path folder = Path.of(".local");
        Path secrets = folder.resolve("secrets.properties");
        if (Files.exists(secrets)) {
            System.out.println("Nothing to do: " + secrets + " already exists.");
            return;
        }
        Files.createDirectories(folder);

        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair keys = generator.generateKeyPair();
        writePem(folder.resolve("jwt-private.pem"), "PRIVATE KEY", keys.getPrivate());
        writePem(folder.resolve("jwt-public.pem"), "PUBLIC KEY", keys.getPublic());

        byte[] random = new byte[15];
        new SecureRandom().nextBytes(random);
        String password = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        Files.writeString(secrets, """
                # First sign-in; you must then choose your own password. Only used while the database has no users.
                hris.identity.initial-admin.email=admin@hris.localhost
                hris.identity.initial-admin.display-name=Local Admin
                hris.identity.initial-admin.password=%s
                """.formatted(password));
        System.out.println("Created .local/. First sign-in: admin@hris.localhost, password in " + secrets);
    }

    private static void writePem(Path file, String label, Key key) throws Exception {
        Files.writeString(file, "-----BEGIN " + label + "-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(key.getEncoded())
                + "\n-----END " + label + "-----\n");
    }
}
