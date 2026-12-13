package scout24.techChallenge.rest.basic;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import scout24.techChallenge.rest.response.WrappedResponse;

public abstract class BasicResource {

    protected <T> ResponseEntity<WrappedResponse<?>> ok(T entity) {
        return ResponseEntity.ok(WrappedResponse.builder().entity(entity).build());
    }

    protected ResponseEntity<WrappedResponse<?>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .body(WrappedResponse.builder().success(false).errorMessage(List.of(message)).build());
    }
}
