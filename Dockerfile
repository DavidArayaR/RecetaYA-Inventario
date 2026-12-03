FROM maven:3.9-eclipse-temurin-21 AS compilacion
WORKDIR /fuente
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src src
RUN mvn -B package -DskipTests && mvn -B dependency:copy-dependencies -DincludeArtifactIds=h2 -DoutputDirectory=/tmp/h2

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN mkdir data && chown 10001:10001 data
COPY --from=compilacion /fuente/target/*.jar servicio.jar
COPY --from=compilacion /tmp/h2/*.jar /app/h2.jar
USER 10001:10001
ENV SERVER_ADDRESS=0.0.0.0 SERVER_PORT=8080 SPRING_H2_CONSOLE_ENABLED=false
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/servicio.jar"]
