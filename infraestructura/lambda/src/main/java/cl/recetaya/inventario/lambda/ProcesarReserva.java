package cl.recetaya.inventario.lambda;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;

import java.io.IOException;
import java.util.ArrayList;

public final class ProcesarReserva implements RequestHandler<SQSEvent, SQSBatchResponse> {
    private static final System.Logger REGISTRO = System.getLogger(ProcesarReserva.class.getName());
    private final DestinoReserva destino;

    public ProcesarReserva() {
        this(new ClienteInventario());
    }

    ProcesarReserva(DestinoReserva destino) {
        this.destino = destino;
    }

    @Override
    public SQSBatchResponse handleRequest(SQSEvent evento, Context contexto) {
        var fallidos = new ArrayList<SQSBatchResponse.BatchItemFailure>();
        for (SQSEvent.SQSMessage mensaje : evento.getRecords()) {
            try {
                destino.enviar(mensaje.getBody());
            } catch (IOException | RuntimeException excepcion) {
                String motivo = excepcion instanceof ClienteInventario.RespuestaNoConfirmada respuesta
                        ? "HTTP " + respuesta.obtenerEstadoHttp()
                        : excepcion.getClass().getSimpleName();
                REGISTRO.log(System.Logger.Level.WARNING, "Reintento SQS {0}: {1}",
                        mensaje.getMessageId(), motivo);
                fallidos.add(new SQSBatchResponse.BatchItemFailure(mensaje.getMessageId()));
            }
        }
        return new SQSBatchResponse(fallidos);
    }

    @FunctionalInterface
    interface DestinoReserva {
        void enviar(String contenido) throws IOException;
    }
}
