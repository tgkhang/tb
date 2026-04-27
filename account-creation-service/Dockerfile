FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY target/account-creation-service-*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
