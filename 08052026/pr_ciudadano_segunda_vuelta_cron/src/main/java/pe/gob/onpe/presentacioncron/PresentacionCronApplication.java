package pe.gob.onpe.presentacioncron;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PresentacionCronApplication {

    public static void main(String[] args) {
        SpringApplication.run(PresentacionCronApplication.class, args);
    }

}
