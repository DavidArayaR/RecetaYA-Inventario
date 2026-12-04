package cl.recetaya.inventario.integracion;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
    public ResponseEntity<Void> procesar(@RequestHeader(value = "X-Clave-Reserva", required = false) String presentada,
                                         @RequestBody String evento) {
        if (presentada == null || !java.security.MessageDigest.isEqual(
                clave, presentada.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        procesador.procesar(evento);
        return ResponseEntity.noContent().build();
    }
}
