import java.security.Security;
import java.util.Arrays;
import java.util.Locale;

import javax.net.ssl.SSLContext;

/**
 * Run by the packaging scripts inside the runtime image they have just linked, with the classes it
 * must be able to load as arguments. A runtime without the TLS provider or the locale data links and
 * starts without an error, and only fails once the app is installed.
 */
public class RuntimeProbe {

    public static void main(String[] args) throws Exception {
        for (String name : args) {
            // Loads without initialising: a JavaFX Control's static initialiser demands a live toolkit,
            // which a packaging check has no display for. Resolving the class proves the module is there.
            Class.forName(name, false, ClassLoader.getSystemClassLoader());
        }

        String greek = Locale.forLanguageTag("el").getDisplayLanguage(Locale.ENGLISH);
        if (greek.isBlank() || greek.equalsIgnoreCase("el")) {
            throw new IllegalStateException("locale data missing: 'el' resolved to '" + greek + "'");
        }
        if (Locale.getISOLanguages().length < 150) {
            throw new IllegalStateException("ISO language list truncated");
        }

        SSLContext.getDefault().createSSLEngine();
        boolean ec = Arrays.stream(Security.getProviders())
                .flatMap(p -> p.getServices().stream())
                .anyMatch(s -> "KeyAgreement".equals(s.getType()) && s.getAlgorithm().startsWith("ECDH"));
        if (!ec) {
            throw new IllegalStateException("no ECDH KeyAgreement provider: HTTPS would fail");
        }
        System.out.println("runtime probe OK (el=" + greek + ")");
    }
}
