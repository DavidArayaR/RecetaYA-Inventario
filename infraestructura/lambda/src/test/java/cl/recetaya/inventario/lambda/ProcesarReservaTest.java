package cl.recetaya.inventario.lambda;

import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import org.junit.jupiter.api.Test;

import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProcesarReservaTest {
    @Test
    void soloReintentaLaSolicitudNoConfirmadaYLaConfirmaCuandoInventarioSeRecupera() {
        var disponible = new AtomicBoolean(false);
        var procesar = new ProcesarReserva(contenido -> {
            if (contenido.equals("segundo") && !disponible.get()) {
                throw new SocketTimeoutException();
            }
        });
        var primero = new SQSEvent.SQSMessage();
        primero.setMessageId("uno");
        primero.setBody("primero");
        var segundo = new SQSEvent.SQSMessage();
        segundo.setMessageId("dos");
        segundo.setBody("segundo");
        var evento = new SQSEvent();
        evento.setRecords(List.of(primero, segundo));
        assertEquals(List.of("dos"), procesar.handleRequest(evento, null).getBatchItemFailures()
                .stream().map(fallo -> fallo.getItemIdentifier()).toList());

        disponible.set(true);
        evento.setRecords(List.of(segundo));
        assertTrue(procesar.handleRequest(evento, null).getBatchItemFailures().isEmpty());
    }
}
