package scout24.techChallenge.tasks;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import lombok.extern.slf4j.Slf4j;
import scout24.techChallenge.security.ForbiddenUrlException;
import scout24.techChallenge.security.UrlGuard;

/**
 * Checks the HTTP status code of each link in a list. Links to non-public addresses are left out
 * of the result.
 */
@Slf4j
public class HyperLinksTask implements Callable<Map<String, Integer>> {

  /** Connect and read timeout for a single link check, in milliseconds. */
  static final int TIMEOUT_MILLIS = 5_000;

  private final List<String> linksList;
  private final UrlGuard urlGuard;

  public HyperLinksTask(List<String> linksList, UrlGuard urlGuard) {
    this.linksList = linksList;
    this.urlGuard = urlGuard;
  }

  @Override
  public Map<String, Integer> call() {
    Map<String, Integer> map = new HashMap<>();
    for (String link : linksList) {
      try {
        if (link.startsWith("http://") || link.startsWith("https://")) {
          urlGuard.check(link);
        }
        map.put(link, getResponseCode(link));
      } catch (ForbiddenUrlException e) {
        log.debug("Not checking link {}: {}", link, e.getMessage());
      } catch (IOException e) {
        log.debug("Could not check link {}: {}", link, e.getMessage());
      }
    }
    return map;
  }

  /** Status code of a HEAD request to the url, without following redirects; 0 for non-http urls. */
  public static int getResponseCode(String urlString) throws IOException {
    URLConnection connection = new URL(urlString).openConnection();
    if (!(connection instanceof HttpURLConnection)) {
      return 0;
    }

    HttpURLConnection huc = (HttpURLConnection) connection;
    try {
      huc.setRequestMethod("HEAD");
      huc.setInstanceFollowRedirects(false);
      huc.setConnectTimeout(TIMEOUT_MILLIS);
      huc.setReadTimeout(TIMEOUT_MILLIS);
      return huc.getResponseCode();
    } finally {
      huc.disconnect();
    }
  }
}
