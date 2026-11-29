package com.goFlight.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class GoFlightApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(GoFlightApiApplication.class, args);
    }
}
