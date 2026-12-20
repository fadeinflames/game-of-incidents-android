import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.jar.JarFile;

// Verify the actual JSON entry, including its signer. A signed but unrelated entry is insufficient.
class VerifyIndex {
    public static void main(String[] args) throws Exception {
        try (var jar = new JarFile(args[0], true)) {
            var files = jar.stream().filter(e -> !e.isDirectory() && !e.getName().startsWith("META-INF/")).toList();
            if (files.size() != 1 || !files.get(0).getName().equals(args[1])) throw new SecurityException("Index layout");
            var entry = files.get(0);
            try (var stream = jar.getInputStream(entry)) {
                stream.transferTo(OutputStream.nullOutputStream());
            }
            var signers = entry.getCodeSigners();
            if (signers == null || signers.length != 1) throw new SecurityException("Signature missing or ambiguous");
            var cert = signers[0].getSignerCertPath().getCertificates().get(0);
            var fingerprint = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()));
            if (!fingerprint.equalsIgnoreCase(args[2])) throw new SecurityException("Repository certificate mismatch");
        }
    }
}
