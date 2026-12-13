package scout24.techChallenge.model;

import java.util.HashMap;
import java.util.Map;
import lombok.Data;

/** Information about an analysed page, returned by POST /urlContent. */
@Data
public class Site {
    private String version;
    private String title;
    private Map<String, Integer> headingTags = new HashMap<>();
    private boolean hasLoginForm = false;
    private int internalLinks = 0;
    private int externalLinks = 0;
    private Map<String, Integer> hyperLinksMap = new HashMap<>();
}
