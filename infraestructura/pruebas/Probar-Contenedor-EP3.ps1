param([ValidateSet('auth','inventario','recetas','dispensacion')][string]$Servicio='inventario')
$ErrorActionPreference='Stop'
$grupo = 'ep3-' + [guid]::NewGuid().ToString('N')
$base = "$grupo-bd"
$app = "$grupo-app"
$imagen = "recetaya/${Servicio}:ep3"
$puerto = @{auth=8081; inventario=8080; recetas=8082; dispensacion=8083}[$Servicio]
function EjecutarDocker {
    & docker @args
    if ($LASTEXITCODE -ne 0) { throw "FallÃ³ docker $($args[0])" }
}
try {
    EjecutarDocker network create $grupo | Out-Null
    $clave = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
    $raiz = [guid]::NewGuid().ToString('N')
    EjecutarDocker run -d --name $base --network $grupo --network-alias base -e "MYSQL_DATABASE=$Servicio" -e "MYSQL_USER=$Servicio" -e "MYSQL_PASSWORD=$clave" -e "MYSQL_ROOT_PASSWORD=$raiz" mysql:8.4 | Out-Null
    EjecutarDocker run -d --name $app --network $grupo -e "SPRING_DATASOURCE_URL=jdbc:mysql://base:3306/${Servicio}?sslMode=REQUIRED&connectionTimeZone=UTC" -e SPRING_DATASOURCE_DRIVER_CLASS_NAME=com.mysql.cj.jdbc.Driver -e SPRING_FLYWAY_LOCATIONS=classpath:bd/mysql -e SPRING_FLYWAY_CONNECT_RETRIES=10 -e SPRING_JPA_PROPERTIES_HIBERNATE_JDBC_TIME_ZONE=UTC -e "SPRING_DATASOURCE_USERNAME=$Servicio" -e "SPRING_DATASOURCE_PASSWORD=$clave" -e "RECETAYA_JWT_SECRETO=$clave" -e "RECETAYA_RESERVAS_CLAVE=$clave" -e SPRING_PROFILES_ACTIVE=nube $imagen | Out-Null
    $consulta = "exec 3<>/dev/tcp/127.0.0.1/$puerto && printf 'GET /actuator/health HTTP/1.0\r\nHost: localhost\r\n\r\n' >&3 && cat <&3"
    for ($intento=0; $intento -lt 120; $intento++) {
        $respuesta = docker exec $app bash -c $consulta 2>$null
        if (($respuesta -join '') -match '"status":"UP"') {
            Write-Output "$Servicio UP"
            if ($Servicio -eq 'inventario') {
                $local = [guid]::NewGuid()
                $medicamento = [guid]::NewGuid()
                $sql = "insert into sucursal(id,nombre) values(UUID_TO_BIN('$local'),'Demo'); insert into medicamento(id,codigo,nombre) values(UUID_TO_BIN('$medicamento'),'EP3','Demo'); insert into existencia_sucursal values(UUID_TO_BIN('$local'),UUID_TO_BIN('$medicamento'),5,0)"
                EjecutarDocker exec $base mysql --batch --skip-column-names --user=$Servicio --password=$clave $Servicio --execute $sql | Out-Null
                $evento = @{mensajeId=[guid]::NewGuid(); correlacionId=[guid]::NewGuid(); recetaId=[guid]::NewGuid(); sucursalId=$local; tipoOperacion='RESERVAR'; fechaHora=[datetime]::UtcNow.ToString('o'); medicamentos=@(@{medicamentoId=$medicamento; cantidad=2})} | ConvertTo-Json -Compress -Depth 4
                foreach ($entrega in 1..2) {
                    $codigo = $evento | docker exec -i $app curl -s -o /dev/null -w '%{http_code}' -H 'Content-Type: application/json' -H "X-Clave-Reserva: $clave" --data-binary '@-' http://localhost:8080/interno/reservas
                    if ($codigo -ne '204') { throw "Inventario respondiÃ³ $codigo en la entrega $entrega" }
                }
                $consulta = "select case when cantidad_reservada=2 and (select count(*) from mensaje_salida)=1 then 'CORRECTO' else 'FALLO' end as prueba from existencia_sucursal"
                $filas = EjecutarDocker exec $base mysql --batch --skip-column-names --user=$Servicio --password=$clave $Servicio --execute $consulta
                if ($filas -notcontains 'CORRECTO') { throw 'La reserva duplicada no produjo el estado esperado' }
                Write-Output 'Dos entregas, dos unidades reservadas y un solo resultado'
            }
            return
        }
        Start-Sleep -Seconds 1
    }
    throw "$Servicio no alcanzÃ³ UP"
} finally {
    docker rm -fv $app $base 2>$null | Out-Null
    docker network rm $grupo 2>$null | Out-Null
}
