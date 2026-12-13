package scout24.techChallenge.security;

/** Thrown by {@link UrlGuard} for a url the service must not fetch. */
public class ForbiddenUrlException extends RuntimeException {

  public ForbiddenUrlException(String message) {
    super(message);
  }
}
