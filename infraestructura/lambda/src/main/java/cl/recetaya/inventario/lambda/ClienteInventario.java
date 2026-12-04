package cl.recetaya.inventario.lambda;

import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.http.ContentStreamProvider;
import software.amazon.awssdk.http.HttpExecuteRequest;
import software.amazon.awssdk.http.SdkHttpMethod;
import software.amazon.awssdk.http.SdkHttpRequest;
import software.amazon.awssdk.http.auth.aws.signer.AwsV4HttpSigner;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;

final class ClienteInventario implements ProcesarReserva.DestinoReserva {
    private final URI url = URI.create(System.getenv("URL_INVENTARIO"));
    private final Region region = Region.of(System.getenv("AWS_REGION"));
    private final AwsV4HttpSigner firmante = AwsV4HttpSigner.create();
    private final DefaultCredentialsProvider credenciales = DefaultCredentialsProvider.builder().build();
    private final software.amazon.awssdk.http.SdkHttpClient http = UrlConnectionHttpClient.builder()
            .connectionTimeout(Duration.ofSeconds(4))
            .socketTimeout(Duration.ofSeconds(10))
            .build();
    private final SecretsManagerClient secretos = SecretsManagerClient.builder()
            .region(region)
            .credentialsProvider(credenciales)
            .httpClient(http)
            .overrideConfiguration(configuracion -> configuracion.apiCallTimeout(Duration.ofSeconds(8)))
            .build();
    private String clave;

    @Override
    public void enviar(String contenido) throws IOException {
        var peticion = SdkHttpRequest.builder().uri(url).method(SdkHttpMethod.POST)
                .putHeader("Content-Type", "application/json")
                .putHeader("X-Clave-Reserva", obtenerClave())
                .build();
        var firmada = firmante.sign(configuracion -> configuracion
                .identity(credenciales.resolveCredentials())
                .request(peticion)
                .payload(ContentStreamProvider.fromUtf8String(contenido))
                .putProperty(AwsV4HttpSigner.SERVICE_SIGNING_NAME, "execute-api")
                .putProperty(AwsV4HttpSigner.REGION_NAME, region.id()));
        var respuesta = http.prepareRequest(HttpExecuteRequest.builder()
                .request(firmada.request())
                .contentStreamProvider(firmada.payload().orElseThrow())
                .build()).call();
        try (var cuerpo = respuesta.responseBody().orElse(null)) {
            if (respuesta.httpResponse().statusCode() != 204) {
                throw new RespuestaNoConfirmada(respuesta.httpResponse().statusCode());
            }
        }
    }

    static final class RespuestaNoConfirmada extends IOException {
        private final int estadoHttp;

        RespuestaNoConfirmada(int estadoHttp) {
            super("Inventario no confirmó la operación");
            this.estadoHttp = estadoHttp;
        }

        int obtenerEstadoHttp() {
            return estadoHttp;
        }
    }

    private String obtenerClave() {
        if (clave == null) {
            clave = secretos.getSecretValue(peticion -> peticion.secretId(System.getenv("SECRETO"))).secretString();
        }
        return clave;
    }
}
