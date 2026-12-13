package scout24.techChallenge.security;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Refuses urls whose host resolves to a loopback, private, link-local or otherwise non-public
 * address, so the service can't be used to reach the internal network (server-side request
 * forgery). Set {@code urlcheck.allow-private-addresses=true} to turn the check off, e.g. in tests.
 */
@Component
public class UrlGuard {

  private final boolean allowPrivateAddresses;

  public UrlGuard(@Value("${urlcheck.allow-private-addresses:false}") boolean allowPrivateAddresses) {
    this.allowPrivateAddresses = allowPrivateAddresses;
  }

  /**
   * @throws ForbiddenUrlException if the url has no host or its host resolves to a non-public
   *     address
   * @throws UnknownHostException if the host can't be resolved
   */
  public void check(String url) throws UnknownHostException {
    if (allowPrivateAddresses) {
      return;
    }
    String host;
    try {
      host = URI.create(url).getHost();
    } catch (IllegalArgumentException e) {
      throw new ForbiddenUrlException("Not a valid Url: " + url);
    }
    if (host == null) {
      throw new ForbiddenUrlException("Url has no host: " + url);
    }
    for (InetAddress address : InetAddress.getAllByName(host)) {
      if (!isPublic(address)) {
        throw new ForbiddenUrlException("Url points to a non-public address: " + url);
      }
    }
  }

  static boolean isPublic(InetAddress address) {
    if (address.isAnyLocalAddress()
        || address.isLoopbackAddress()
        || address.isLinkLocalAddress()
        || address.isSiteLocalAddress()
        || address.isMulticastAddress()) {
      return false;
    }
    byte[] b = address.getAddress();
    if (address instanceof Inet4Address) {
      int first = b[0] & 0xff;
      int second = b[1] & 0xff;
      // 0.0.0.0/8 and 100.64.0.0/10 (carrier-grade NAT)
      return first != 0 && !(first == 100 && second >= 64 && second <= 127);
    }
    if (address instanceof Inet6Address) {
      // fc00::/7 unique local addresses
      return (b[0] & 0xfe) != 0xfc;
    }
    return true;
  }
}
