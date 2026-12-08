package android.net;

import android.os.Parcel;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Pure JVM test stub for android.net.Uri (package-private constructor in android.jar).
 */
public class TestUri extends Uri {
    private final String raw;

    public TestUri(String raw) {
        this.raw = raw;
    }

    @Override public boolean isHierarchical() { return true; }
    @Override public boolean isRelative() { return false; }
    @Override public String getScheme() { return "content"; }
    @Override public String getSchemeSpecificPart() { return raw; }
    @Override public String getEncodedSchemeSpecificPart() { return raw; }
    @Override public String getAuthority() { return "media"; }
    @Override public String getEncodedAuthority() { return "media"; }
    @Override public String getUserInfo() { return null; }
    @Override public String getEncodedUserInfo() { return null; }
    @Override public String getHost() { return "media"; }
    @Override public int getPort() { return -1; }
    @Override public String getPath() { return raw; }
    @Override public String getEncodedPath() { return raw; }
    @Override public String getQuery() { return null; }
    @Override public String getEncodedQuery() { return null; }
    @Override public String getFragment() { return null; }
    @Override public String getEncodedFragment() { return null; }
    @Override public List<String> getPathSegments() { return Collections.emptyList(); }
    @Override public String getLastPathSegment() { return raw; }
    @Override public Set<String> getQueryParameterNames() { return Collections.emptySet(); }
    @Override public List<String> getQueryParameters(String key) { return Collections.emptyList(); }
    @Override public String getQueryParameter(String key) { return null; }
    @Override public Builder buildUpon() { return new Builder(); }
    @Override public String toString() { return raw; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) {}
    @Override public int compareTo(Uri o) { return raw.compareTo(String.valueOf(o)); }
}
