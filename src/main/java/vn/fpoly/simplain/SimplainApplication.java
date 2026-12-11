package vn.fpoly.simplain;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class SimplainApplication {

    public static void main(String[] args) {
        SpringApplication.run(SimplainApplication.class, args);
    }

}
