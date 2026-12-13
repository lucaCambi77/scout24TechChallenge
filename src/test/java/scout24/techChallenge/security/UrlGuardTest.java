package scout24.techChallenge.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class UrlGuardTest {

    private final UrlGuard guard = new UrlGuard(false);

    @ParameterizedTest
    @ValueSource(strings = {
        "127.0.0.1", "10.1.2.3", "172.16.0.1", "192.168.1.1", "169.254.169.254", "0.0.0.0",
        "0.1.2.3", "100.64.0.1", "100.127.255.255", "224.0.0.1", "::1", "fe80::1", "fc00::1", "fd12::1",
        "::ffff:127.0.0.1"
    })
    void nonPublicAddresses(String ip) throws Exception {
        assertThat(UrlGuard.isPublic(InetAddress.getByName(ip))).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"8.8.8.8", "100.63.0.1", "100.128.0.1", "2001:4860:4860::8888"})
    void publicAddresses(String ip) throws Exception {
        assertThat(UrlGuard.isPublic(InetAddress.getByName(ip))).isTrue();
    }

    @Test
    void refusesUrlsResolvingToPrivateAddresses() {
        assertThatThrownBy(() -> guard.check("http://127.0.0.1:8080/"))
                .isInstanceOf(ForbiddenUrlException.class);
        assertThatThrownBy(() -> guard.check("http://localhost/"))
                .isInstanceOf(ForbiddenUrlException.class);
        assertThatThrownBy(() -> guard.check("http://169.254.169.254/latest/meta-data/"))
                .isInstanceOf(ForbiddenUrlException.class);
    }

    @Test
    void allowsUrlsResolvingToPublicAddresses() {
        assertThatCode(() -> guard.check("http://8.8.8.8/")).doesNotThrowAnyException();
    }

    @Test
    void refusesUrlsWithoutHostOrInvalidSyntax() {
        assertThatThrownBy(() -> guard.check("mailto:someone@example.com"))
                .isInstanceOf(ForbiddenUrlException.class).hasMessageContaining("no host");
        assertThatThrownBy(() -> guard.check("http://bad host/"))
                .isInstanceOf(ForbiddenUrlException.class).hasMessageContaining("Not a valid Url");
    }

    @Test
    void canBeSwitchedOff() {
        assertThatCode(() -> new UrlGuard(true).check("http://127.0.0.1/")).doesNotThrowAnyException();
    }
}
