package com.rodrigodiazq.medibotapi;

import com.rodrigodiazq.medibotapi.config.MediBotProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(MediBotProperties.class)
public class MediBotApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(MediBotApiApplication.class, args);
    }

}
