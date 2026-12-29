package android.system;

/** Only so that libarchive's Java side finds what it asks Android for. */
public final class Os {
    public static String getenv(String name) { return "/tmp"; }
    public static void setenv(String name, String value, boolean overwrite) throws ErrnoException {}
}
