FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY Simulador.java .
RUN javac -encoding UTF-8 -d out Simulador.java

FROM eclipse-temurin:25-jre
ENV LANG=C.UTF-8
WORKDIR /app
COPY --from=build /app/out .
ENTRYPOINT ["java", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp", "/app", "Simulador"]
