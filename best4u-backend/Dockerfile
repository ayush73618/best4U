FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --create-home best4u && mkdir -p /data/uploads && chown best4u /data/uploads
COPY --from=build /app/target/*.jar app.jar
USER best4u
ENV SPRING_PROFILES_ACTIVE=prod UPLOAD_DIR=/data/uploads/products
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
