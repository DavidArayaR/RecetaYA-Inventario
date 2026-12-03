package cl.recetaya.inventario.integracion;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("nube")
public class ControladorReservaInterna {
    private final ProcesadorEventosInventario procesador;
    private final byte[] clave;

    public ControladorReservaInterna(ProcesadorEventosInventario procesador,
            @org.springframework.beans.factory.annotation.Value("${recetaya.reservas.clave}") String clave) {
        this.procesador = procesador;
        if (clave.length() < 32) throw new IllegalArgumentException("Clave de reserva demasiado corta");
        this.clave = clave.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    @PostMapping("/interno/reservas")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void procesar(@RequestHeader("X-Clave-Reserva") String presentada, @RequestBody String evento) {
        if (!java.security.MessageDigest.isEqual(clave, presentada.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        procesador.procesar(evento);
    }
}
