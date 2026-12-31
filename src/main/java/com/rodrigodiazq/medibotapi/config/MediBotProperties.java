package com.rodrigodiazq.medibotapi.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "medibot")
public class MediBotProperties {
    private int numDispensadores = 4;
    private int numFilas = 6;
    private int numColumnas = 6;
}
