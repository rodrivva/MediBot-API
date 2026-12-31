package com.rodrigodiazq.medibotapi.controller;

import com.rodrigodiazq.medibotapi.config.OriginVerifyFilter;
import com.rodrigodiazq.medibotapi.service.FarmaciaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "medibot.security.origin-secret=test-origin-secret")
class HealthAndOriginFilterTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private OriginVerifyFilter originVerifyFilter;

    @Autowired
    private FarmaciaService farmaciaService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(originVerifyFilter)
                .build();
    }

    @Test
    void healthEndpointDevuelveUpSinCrearSesionNiRequerirSecreto() throws Exception {
        MvcResult result = mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void rechazaPeticionesSinCabeceraDeOrigenValida() throws Exception {
        mockMvc.perform(get("/api/medibot/estado"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(get("/api/medibot/estado")
                        .header(OriginVerifyFilter.ORIGIN_VERIFY_HEADER, "secreto-incorrecto"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void permitePeticionesConCabeceraDeOrigenValida() throws Exception {
        MockHttpSession session = new MockHttpSession();
        try {
            mockMvc.perform(get("/api/medibot/estado")
                            .session(session)
                            .header(OriginVerifyFilter.ORIGIN_VERIFY_HEADER, "test-origin-secret"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.numDispensadores").value(4))
                    .andExpect(jsonPath("$.stockActual").value(144));
        } finally {
            farmaciaService.eliminarSesion(session.getId());
        }
    }
}
