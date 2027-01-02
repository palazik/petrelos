// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.os.Bundle;
import android.os.PersistableBundle;
import java.util.Collections;
import java.util.List;

/** What a company forbids on a phone of its own. This one belongs to nobody but its user. */
public class RestrictionsManager {
    public static final int RESULT_APPROVED = 1, RESULT_DENIED = 2, RESULT_NO_RESPONSE = 3, RESULT_UNKNOWN_REQUEST = 4,
        RESULT_ERROR = 5, RESULT_ERROR_BAD_REQUEST = 1, RESULT_ERROR_NETWORK = 2, RESULT_ERROR_INTERNAL = 3;
    RestrictionsManager() {}
    public Bundle getApplicationRestrictions() { return new Bundle(); }
    public List<Bundle> getApplicationRestrictionsPerAdmin() { return Collections.emptyList(); }
    public boolean hasRestrictionsProvider() { return false; }
    public Intent createLocalApprovalIntent() { return null; }
    public void requestPermission(String type, String id, PersistableBundle request) { if (type == null || id == null || request == null) throw new NullPointerException("All of it must be said"); throw new IllegalStateException("Cannot request permission without a restrictions provider registered"); }
    public void notifyPermissionResponse(String name, PersistableBundle response) { throw new SecurityException("Only a restrictions provider may answer"); }
}
