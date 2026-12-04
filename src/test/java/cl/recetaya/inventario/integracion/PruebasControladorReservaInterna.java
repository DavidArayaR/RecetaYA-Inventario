package cl.recetaya.inventario.integracion;

import cl.recetaya.inventario.excepcion.ManejadorExcepcionesApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PruebasControladorReservaInterna {
    private final String clave = "clave-sintetica-para-pruebas-de-reserva";
    private final ProcesadorEventosInventario procesador = mock(ProcesadorEventosInventario.class);
    private MockMvc solicitudes;

    @BeforeEach
    void configurar() {
        solicitudes = MockMvcBuilders.standaloneSetup(new ControladorReservaInterna(procesador, clave))
                .setControllerAdvice(new ManejadorExcepcionesApi())
                .build();
    }

    @Test
    void rechazaUnaClaveAusenteOIncorrectaSinProcesarElEvento() throws Exception {
        solicitudes.perform(post("/interno/reservas").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        solicitudes.perform(post("/interno/reservas").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .header("X-Clave-Reserva", "incorrecta"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(procesador);
    }

    @Test
    void unaClaveValidaPermiteProcesarYConfirmarElEvento() throws Exception {
        solicitudes.perform(post("/interno/reservas").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .header("X-Clave-Reserva", clave))
                .andExpect(status().isNoContent());

        verify(procesador).procesar("{}");
    }
}
