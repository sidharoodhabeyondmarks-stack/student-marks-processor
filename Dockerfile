
FROM eclipse-temurin:21-jdk AS build

WORKDIR /app

COPY Main.java .

RUN javac --add-modules jdk.httpserver Main.java

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /app/*.class ./
COPY frontend ./frontend

EXPOSE 10000

CMD ["java", "--add-modules", "jdk.httpserver", "Main"]
