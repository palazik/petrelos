// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.os.Handler;
import android.os.PersistableBundle;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;

/** Gets keys for locked films. None of the ways to lock them is supported, so no app ever holds one of these. */
public final class MediaDrm implements AutoCloseable {
    public static final int CERTIFICATE_TYPE_NONE = 0, CERTIFICATE_TYPE_X509 = 1, EVENT_PROVISION_REQUIRED = 1,
        EVENT_KEY_REQUIRED = 2, EVENT_KEY_EXPIRED = 3, EVENT_VENDOR_DEFINED = 4, EVENT_SESSION_RECLAIMED = 5,
        KEY_TYPE_STREAMING = 1, KEY_TYPE_OFFLINE = 2, KEY_TYPE_RELEASE = 3, OFFLINE_LICENSE_STATE_UNKNOWN = 0,
        OFFLINE_LICENSE_STATE_USABLE = 1, OFFLINE_LICENSE_STATE_RELEASED = 2, HDCP_LEVEL_UNKNOWN = 0, HDCP_NONE = 1,
        HDCP_V1 = 2, HDCP_V2 = 3, HDCP_V2_1 = 4, HDCP_V2_2 = 5, HDCP_V2_3 = 6, HDCP_NO_DIGITAL_OUTPUT = 2147483647,
        SECURITY_LEVEL_UNKNOWN = 0, SECURITY_LEVEL_SW_SECURE_CRYPTO = 1, SECURITY_LEVEL_SW_SECURE_DECODE = 2,
        SECURITY_LEVEL_HW_SECURE_CRYPTO = 3, SECURITY_LEVEL_HW_SECURE_DECODE = 4, SECURITY_LEVEL_HW_SECURE_ALL = 5;
    public static final String PROPERTY_VENDOR = "vendor", PROPERTY_VERSION = "version",
        PROPERTY_DESCRIPTION = "description", PROPERTY_DEVICE_UNIQUE_ID = "deviceUniqueId";

    public interface OnEventListener {
        void onEvent(MediaDrm from, byte[] session, int event, int extra, byte[] data);
    }

    public interface OnKeyStatusChangeListener {
        void onKeyStatusChange(MediaDrm from, byte[] session, List<KeyStatus> keys, boolean usable);
    }

    public interface OnExpirationUpdateListener {
        void onExpirationUpdate(MediaDrm from, byte[] session, long time);
    }

    public interface OnSessionLostStateListener {
        void onSessionLostState(MediaDrm from, byte[] session);
    }

    public static class MediaDrmStateException extends IllegalStateException implements MediaDrmThrowable {
        MediaDrmStateException(String message) { super(message); }
        public int getErrorCode() { return 0; }
        public boolean isTransient() { return false; }
        public String getDiagnosticInfo() { return getMessage(); }
    }

    public static final class SessionException extends RuntimeException implements MediaDrmThrowable {
        public static final int ERROR_UNKNOWN = 0, ERROR_RESOURCE_CONTENTION = 1;
        private final int code;
        public SessionException(int code, String message) { super(message); this.code = code; }
        public int getErrorCode() { return code; }
        public boolean isTransient() { return code == ERROR_RESOURCE_CONTENTION; }
    }

    public static final class KeyStatus {
        public static final int STATUS_USABLE = 0, STATUS_EXPIRED = 1, STATUS_OUTPUT_NOT_ALLOWED = 2, STATUS_PENDING = 3,
            STATUS_INTERNAL_ERROR = 4, STATUS_USABLE_IN_FUTURE = 5;
        private KeyStatus() {}
        public int getStatusCode() { throw none(); }
        public byte[] getKeyId() { throw none(); }
    }

    public static final class KeyRequest {
        public static final int REQUEST_TYPE_INITIAL = 0, REQUEST_TYPE_RENEWAL = 1, REQUEST_TYPE_RELEASE = 2,
            REQUEST_TYPE_NONE = 3, REQUEST_TYPE_UPDATE = 4;
        private KeyRequest() {}
        public byte[] getData() { throw none(); }
        public String getDefaultUrl() { throw none(); }
        public int getRequestType() { throw none(); }
    }

    public static final class ProvisionRequest {
        private ProvisionRequest() {}
        public byte[] getData() { throw none(); }
        public String getDefaultUrl() { throw none(); }
    }

    public final class CryptoSession {
        private CryptoSession() {}
        public byte[] encrypt(byte[] key, byte[] data, byte[] start) { throw none(); }
        public byte[] decrypt(byte[] key, byte[] data, byte[] start) { throw none(); }
        public byte[] sign(byte[] key, byte[] message) { throw none(); }
        public boolean verify(byte[] key, byte[] message, byte[] signature) { throw none(); }
    }

    public static boolean isCryptoSchemeSupported(UUID scheme) { return false; }
    public static boolean isCryptoSchemeSupported(UUID scheme, String type) { return false; }
    public static boolean isCryptoSchemeSupported(UUID scheme, String type, int level) { return false; }
    public static List<UUID> getSupportedCryptoSchemes() { return Collections.emptyList(); }
    public static int getMaxSecurityLevel() { return 6; }

    public MediaDrm(UUID scheme) throws UnsupportedSchemeException { throw new UnsupportedSchemeException("Failed to instantiate drm object."); }

    /** Every one of them needs an object that cannot be made. */
    private static MediaDrmStateException none() { return new MediaDrmStateException("No way to lock films is supported here"); }

    public void setOnEventListener(OnEventListener one) { throw none(); }
    public void setOnEventListener(OnEventListener one, Handler handler) { throw none(); }
    public void setOnEventListener(Executor on, OnEventListener one) { throw none(); }
    public void clearOnEventListener() { throw none(); }
    public void setOnKeyStatusChangeListener(OnKeyStatusChangeListener one, Handler handler) { throw none(); }
    public void setOnKeyStatusChangeListener(Executor on, OnKeyStatusChangeListener one) { throw none(); }
    public void clearOnKeyStatusChangeListener() { throw none(); }
    public void setOnExpirationUpdateListener(OnExpirationUpdateListener one, Handler handler) { throw none(); }
    public void setOnExpirationUpdateListener(Executor on, OnExpirationUpdateListener one) { throw none(); }
    public void clearOnExpirationUpdateListener() { throw none(); }
    public void setOnSessionLostStateListener(OnSessionLostStateListener one, Handler handler) { throw none(); }
    public void setOnSessionLostStateListener(Executor on, OnSessionLostStateListener one) { throw none(); }
    public void clearOnSessionLostStateListener() { throw none(); }
    public byte[] openSession() throws NotProvisionedException, ResourceBusyException { throw none(); }
    public byte[] openSession(int level) throws NotProvisionedException, ResourceBusyException { throw none(); }
    public void closeSession(byte[] session) { throw none(); }
    public KeyRequest getKeyRequest(byte[] scope, byte[] data, String type, int kind, HashMap<String, String> more) throws NotProvisionedException { throw none(); }
    public byte[] provideKeyResponse(byte[] scope, byte[] answer) throws NotProvisionedException, DeniedByServerException { throw none(); }
    public void restoreKeys(byte[] session, byte[] keys) { throw none(); }
    public void removeKeys(byte[] session) { throw none(); }
    public HashMap<String, String> queryKeyStatus(byte[] session) { throw none(); }
    public ProvisionRequest getProvisionRequest() { throw none(); }
    public void provideProvisionResponse(byte[] answer) throws DeniedByServerException { throw none(); }
    public List<byte[]> getOfflineLicenseKeySetIds() { throw none(); }
    public void removeOfflineLicense(byte[] keys) { throw none(); }
    public int getOfflineLicenseState(byte[] keys) { throw none(); }
    public int getConnectedHdcpLevel() { throw none(); }
    public int getMaxHdcpLevel() { throw none(); }
    public int getOpenSessionCount() { throw none(); }
    public int getMaxSessionCount() { throw none(); }
    public int getSecurityLevel(byte[] session) { throw none(); }
    public String getPropertyString(String name) { throw none(); }
    public void setPropertyString(String name, String value) { throw none(); }
    public byte[] getPropertyByteArray(String name) { throw none(); }
    public void setPropertyByteArray(String name, byte[] value) { throw none(); }
    public PersistableBundle getMetrics() { throw none(); }
    public CryptoSession getCryptoSession(byte[] session, String cipher, String mac) { throw none(); }
    public boolean requiresSecureDecoder(String type) { throw none(); }
    public boolean requiresSecureDecoder(String type, int level) { throw none(); }
    public void close() {}
    public void release() {}
}
