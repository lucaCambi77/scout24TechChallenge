package scout24.techChallenge.rest.response;

import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class WrappedResponse<T> {

    @Builder.Default
    private boolean success = true;
    private T entity;
    private List<String> errorMessage;
}
