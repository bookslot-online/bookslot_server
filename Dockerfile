FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn clean package -DskipTests

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.war app.war
EXPOSE 9999
ENV SPRING_PROFILES_ACTIVE=prod
ENV SERVER_PORT=9999
CMD ["java", "-jar", "app.war"]