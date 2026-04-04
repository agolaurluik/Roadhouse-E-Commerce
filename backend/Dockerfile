FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml ./
COPY mvnw ./
COPY .mvn ./.mvn
RUN mvn -q -DskipTests dependency:go-offline
COPY src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar /app/app.jar
COPY uploads/Acoustic.png uploads/Bass.png uploads/Classical.png uploads/Electric.png uploads/Capo.png /app/uploads/
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
