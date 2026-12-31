package com.rodrigodiazq.medibotapi.controller;

import com.rodrigodiazq.medibotapi.service.FarmaciaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class MedibotControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private FarmaciaService farmaciaService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void flujoCompletoApiConAislamientoDeSesionHttp() throws Exception {
        MockHttpSession session1 = new MockHttpSession();
        MockHttpSession session2 = new MockHttpSession();
        try {
            // 1. Estado inicial de sesión 1
            mockMvc.perform(get("/api/medibot/estado").session(session1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.numDispensadores").value(4))
                    .andExpect(jsonPath("$.stockActual").value(144))
                    .andExpect(jsonPath("$.capacidadTotal").value(144))
                    .andExpect(jsonPath("$.totalDispensados").value(0));

            // 2. Obtener dispensador 1 y extraer el nombre del primer medicamento
            String nombreMed = farmaciaService.obtenerDispensador(session1.getId(), 1)
                    .columnas().getFirst().nombreMedicamento();

            // 3. Dispensar 2 unidades en sesión 1
            String payload = """
                    {"nombre": "%s", "cantidad": 2}
                    """.formatted(nombreMed);

            mockMvc.perform(post("/api/medibot/dispensar")
                            .session(session1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.dispensados").value(2))
                    .andExpect(jsonPath("$.faltantes").value(0))
                    .andExpect(jsonPath("$.medicamentos", hasSize(2)));

            // 4. Historial de sesión 1 tiene 2 unidades; sesión 2 sigue vacía y con stock 144
            mockMvc.perform(get("/api/medibot/dispensados").session(session1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));

            mockMvc.perform(get("/api/medibot/estado").session(session2))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.stockActual").value(144))
                    .andExpect(jsonPath("$.totalDispensados").value(0));

            // 5. Reponer stock en sesión 1 vuelve a 144
            mockMvc.perform(post("/api/medibot/reponer").session(session1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(4)))
                    .andExpect(jsonPath("$[0].stockActual").value(36));

            // 6. Reset limpia el historial de sesión 1
            mockMvc.perform(post("/api/medibot/reset").session(session1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(4)));

            mockMvc.perform(get("/api/medibot/dispensados").session(session1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        } finally {
            farmaciaService.eliminarSesion(session1.getId());
            farmaciaService.eliminarSesion(session2.getId());
        }
    }

    @Test
    void devuelveErroresDeValidacionYNotFoundCorrectamente() throws Exception {
        MockHttpSession session = new MockHttpSession();
        try {
            mockMvc.perform(post("/api/medibot/dispensar")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"nombre": "", "cantidad": 0}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.fieldErrors.nombre").exists())
                    .andExpect(jsonPath("$.fieldErrors.cantidad").exists());

            mockMvc.perform(get("/api/medibot/dispensadores/99").session(session))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404));

            mockMvc.perform(get("/api/medibot/dispensadores/abc").session(session))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        } finally {
            farmaciaService.eliminarSesion(session.getId());
        }
    }
}
