package scout24.techChallenge;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class Scout24Application {
    public static void main(String[] args) {
        SpringApplication.run(Scout24Application.class, args);
    }

    /** Shared pool for link checks; Spring calls shutdown() when the context closes. */
    @Bean
    public ExecutorService linkCheckExecutor() {
        return Executors.newFixedThreadPool(10);
    }
}
