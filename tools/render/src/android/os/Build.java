package android.os;

/**
 * layoutlib ships this class under the name _Original_Build (Android Studio swaps it while loading the app),
 * so app and androidx code need it back. SDK_INT is what the app sees; the view system below is Android 17's.
 */
public class Build {
    public static final String UNKNOWN = "unknown";
    public static final String BRAND = "generic", MANUFACTURER = "generic", MODEL = "layoutlib", DEVICE = "layoutlib",
            PRODUCT = "layoutlib", BOARD = "layoutlib", HARDWARE = "layoutlib", ID = "layoutlib", DISPLAY = "layoutlib",
            FINGERPRINT = "generic/layoutlib", TYPE = "user", TAGS = "release-keys", HOST = "pc", USER = "pc",
            CPU_ABI = "arm64-v8a", CPU_ABI2 = "", SERIAL = UNKNOWN, BOOTLOADER = UNKNOWN,
            SOC_MANUFACTURER = UNKNOWN, SOC_MODEL = UNKNOWN;
    public static final long TIME = 0;
    public static final String[] SUPPORTED_ABIS = {"arm64-v8a"};
    public static final String[] SUPPORTED_32_BIT_ABIS = {};
    public static final String[] SUPPORTED_64_BIT_ABIS = {"arm64-v8a"};

    public static class VERSION {
        public static final int SDK_INT = Integer.getInteger("real.sdk", 35);
        public static final String SDK = String.valueOf(SDK_INT);
        public static final String RELEASE = "" + (SDK_INT - 20), RELEASE_OR_CODENAME = RELEASE, CODENAME = "REL",
                INCREMENTAL = "0", BASE_OS = "", SECURITY_PATCH = "2024-01-01";
        public static final int PREVIEW_SDK_INT = 0;
        public static final int MEDIA_PERFORMANCE_CLASS = 0;
    }

    /** The codes themselves are compiled into the callers; the class only has to exist. */
    public static class VERSION_CODES {
        public static final int CUR_DEVELOPMENT = 10000;
    }
}
