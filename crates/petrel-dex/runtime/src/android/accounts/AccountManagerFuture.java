// SPDX-License-Identifier: GPL-3.0-or-later
package android.accounts;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

public interface AccountManagerFuture<V> {
    boolean cancel(boolean stop);
    boolean isCancelled();
    boolean isDone();
    V getResult() throws OperationCanceledException, IOException, AuthenticatorException;
    V getResult(long time, TimeUnit unit) throws OperationCanceledException, IOException, AuthenticatorException;
}
