// SPDX-License-Identifier: GPL-3.0-or-later
package android.net;

public class NetworkRequest {
    public static class Builder {
        public NetworkRequest build() { return new NetworkRequest(); }
        public Builder addCapability(int what) { return this; }
        public Builder removeCapability(int what) { return this; }
        public Builder addTransportType(int what) { return this; }
        public Builder removeTransportType(int what) { return this; }
    }
    NetworkRequest() {}
}
