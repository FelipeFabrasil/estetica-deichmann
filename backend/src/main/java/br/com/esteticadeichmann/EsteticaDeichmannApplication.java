package br.com.esteticadeichmann;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EsteticaDeichmannApplication {

    public static void main(String[] args) {
        SpringApplication.run(EsteticaDeichmannApplication.class, args);
    }
}
