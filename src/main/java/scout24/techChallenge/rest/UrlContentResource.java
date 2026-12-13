package scout24.techChallenge.rest;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.FutureTask;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.validator.routines.UrlValidator;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.DocumentType;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.select.Elements;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import scout24.techChallenge.model.Site;
import scout24.techChallenge.model.TestUrl;
import scout24.techChallenge.rest.basic.BasicResource;
import scout24.techChallenge.rest.response.WrappedResponse;
import scout24.techChallenge.security.ForbiddenUrlException;
import scout24.techChallenge.security.UrlGuard;
import scout24.techChallenge.tasks.HyperLinksTask;

@Slf4j
@CrossOrigin("*")
@RequestMapping("/urlContent")
@RestController
public class UrlContentResource extends BasicResource {

  /** Number of links checked sequentially by one task. */
  static final int LINKS_PER_TASK = 20;

  /** Most redirects followed when fetching the page. */
  static final int MAX_REDIRECTS = 5;

  private final ExecutorService executor;
  private final UrlGuard urlGuard;

  public UrlContentResource(ExecutorService linkCheckExecutor, UrlGuard urlGuard) {
    this.executor = linkCheckExecutor;
    this.urlGuard = urlGuard;
  }

  @RequestMapping(produces = MediaType.APPLICATION_JSON_VALUE, method = RequestMethod.POST)
  public ResponseEntity<WrappedResponse<?>> checkUrlContent(@RequestBody TestUrl url) {

    UrlValidator urlValidator = new UrlValidator();
    boolean isValidUrl = urlValidator.isValid(url.getUrl());
    if (!isValidUrl) {
      return error(HttpStatus.BAD_REQUEST, "Not a valid Url");
    }

    try {
      String domain = domainOf(new URI(url.getUrl()));

      Document doc = fetch(url.getUrl());

      Site site = new Site();
      site.setTitle(doc.title());
      setDocType(doc, site);
      setGroupedHeadings(doc, site);
      hasLoginForm(doc, site);

      int internalLinks = 0, externalLinks = 0;
      List<String> hrefList = new ArrayList<>();

      for (Element link : doc.select("a[href]")) {
        String href = link.attr("abs:href");
        if (href.isEmpty()) {
          continue;
        }
        if (isInternal(href, domain)) {
          internalLinks++;
        } else {
          externalLinks++;
        }
        hrefList.add(href);
      }

      site.setInternalLinks(internalLinks);
      site.setExternalLinks(externalLinks);

      site.setHyperLinksMap(getHyperLinksMap(hrefList));

      return ok(site);
    } catch (ForbiddenUrlException exception) {
      return error(HttpStatus.BAD_REQUEST, exception.getMessage());
    } catch (IOException exception) {
      return error(HttpStatus.BAD_GATEWAY, "Unable to fetch url: " + exception.getMessage());
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      return error(HttpStatus.INTERNAL_SERVER_ERROR, "Interrupted while checking links");
    } catch (Exception exception) {
      log.error("Unexpected error while analysing {}", url.getUrl(), exception);
      return error(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error while analysing the url");
    }
  }

  /**
   * Fetches and parses the page. Redirects are followed here rather than by jsoup, so every hop
   * goes through the {@link UrlGuard}.
   */
  private Document fetch(String url) throws IOException {
    String current = url;
    for (int redirects = 0; redirects <= MAX_REDIRECTS; redirects++) {
      urlGuard.check(current);
      Connection.Response response = Jsoup.connect(current).followRedirects(false).execute();
      String location = response.header("Location");
      if (response.statusCode() >= 300 && response.statusCode() < 400 && location != null) {
        current = new URL(new URL(current), location).toString();
        continue;
      }
      return response.parse();
    }
    throw new IOException("Too many redirects");
  }

  /** Host of the uri without a leading "www.", lower case; null if the uri has no host. */
  static String domainOf(URI uri) {
    String host = uri.getHost();
    if (host == null) {
      return null;
    }
    host = host.toLowerCase(Locale.ROOT);
    return host.startsWith("www.") ? host.substring(4) : host;
  }

  /** A link is internal when its host is the page's domain or one of its subdomains. */
  static boolean isInternal(String href, String domain) {
    String linkDomain;
    try {
      linkDomain = domainOf(new URI(href));
    } catch (URISyntaxException e) {
      return false;
    }
    return linkDomain != null
        && (linkDomain.equals(domain) || linkDomain.endsWith("." + domain));
  }

  /** A page is considered to have a login form when it contains a password input. */
  private void hasLoginForm(Document doc, Site site) {
    Elements inputs = doc.getElementsByTag("input");

    for (Element element : inputs) {
      String password = element.attr("type");
      if (password.equalsIgnoreCase("password")) {
        site.setHasLoginForm(true);
        break;
      }
    }
  }

  /** Status code of every link, checked in chunks of {@link #LINKS_PER_TASK} on the shared pool. */
  private Map<String, Integer> getHyperLinksMap(List<String> hrefList)
      throws InterruptedException, ExecutionException {

    Map<String, Integer> hyperLinksMap = new HashMap<>();
    List<FutureTask<Map<String, Integer>>> taskList = new ArrayList<>();

    for (int from = 0; from < hrefList.size(); from += LINKS_PER_TASK) {
      int to = Math.min(from + LINKS_PER_TASK, hrefList.size());
      FutureTask<Map<String, Integer>> futureTask =
          new FutureTask<>(new HyperLinksTask(new ArrayList<>(hrefList.subList(from, to)), urlGuard));
      taskList.add(futureTask);
      executor.execute(futureTask);
    }

    // Wait until all results are available and combine them at the same time
    for (FutureTask<Map<String, Integer>> futureTask : taskList) {
      hyperLinksMap.putAll(futureTask.get());
    }

    return hyperLinksMap;
  }

  /** Number of h1..h6 headings on the page. */
  private void setGroupedHeadings(Document doc, Site site) {
    Elements hTags = doc.select("h1, h2, h3, h4, h5, h6");

    for (int level = 1; level <= 6; level++) {
      String tag = "h" + level;
      site.getHeadingTags().put(tag, hTags.select(tag).size());
    }
  }

  /** The page's doctype declaration, if it has one. */
  private void setDocType(Document doc, Site site) {
    List<Node> nods = doc.childNodes();
    for (Node node : nods) {
      if (node instanceof DocumentType) {
        DocumentType documentType = (DocumentType) node;
        site.setVersion(documentType.toString());
        break;
      }
    }
  }
}
