# ---------- Etapa 1: compilar el proyecto con Maven ----------
FROM maven:3.9-eclipse-temurin-17 AS compilacion
WORKDIR /app
# Primero el pom.xml, para que Docker reutilice las dependencias ya descargadas.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Las pruebas se corren aparte (mvnw test); aquí solo se arma el .jar.
RUN mvn -B -q package -DskipTests

# ---------- Etapa 2: imagen ligera que solo ejecuta el .jar ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=compilacion /app/target/*.jar app.jar
EXPOSE 8095
ENTRYPOINT ["java", "-jar", "app.jar"]
