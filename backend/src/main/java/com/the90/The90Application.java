package com.the90;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class The90Application {
    public static void main(String[] args) {
        SpringApplication.run(The90Application.class, args);
    }
}
