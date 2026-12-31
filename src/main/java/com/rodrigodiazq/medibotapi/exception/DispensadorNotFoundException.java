package com.rodrigodiazq.medibotapi.exception;

public class DispensadorNotFoundException extends RuntimeException {
    public DispensadorNotFoundException(int numero, int maxDispensadores) {
        super("No existe el dispensador " + numero + ". Los dispensadores válidos van del 1 al " + maxDispensadores + ".");
    }
}
