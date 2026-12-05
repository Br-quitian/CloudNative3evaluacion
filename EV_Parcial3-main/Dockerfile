FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml ./
COPY shared ./shared
COPY transaccion ./transaccion
COPY kafka-admin ./kafka-admin
COPY rabbit-admin ./rabbit-admin
ARG MODULE
RUN mvn -B -ntp -pl ${MODULE} -am package
RUN cp ${MODULE}/target/${MODULE}-1.0.0.jar /app.jar
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --create-home app
WORKDIR /app
COPY --from=build /app.jar app.jar
USER 10001
ENTRYPOINT ["java","-XX:MaxRAMPercentage=70","-jar","app.jar"]
