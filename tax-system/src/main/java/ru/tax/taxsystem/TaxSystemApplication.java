package ru.tax.taxsystem;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TaxSystemApplication {
    public static void main(String[] args) {
        SpringApplication.run(TaxSystemApplication.class, args);
    }
}
