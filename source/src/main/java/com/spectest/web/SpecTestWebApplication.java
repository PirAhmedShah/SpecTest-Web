package com.spectest.web;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class SpecTestWebApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpecTestWebApplication.class, args);
    }
}
