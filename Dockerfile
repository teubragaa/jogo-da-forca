# Imagem do SERVIDOR (e do cliente de console). A interface JavaFX roda no computador, fora do Docker.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY src ./src
# O pacote client/gui depende do JavaFX e não é necessário dentro do container.
RUN mkdir out && javac -encoding UTF-8 -d out $(find src -name '*.java' -not -path '*/client/gui/*')

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/out ./out
ENTRYPOINT ["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", "out"]
CMD ["org.example.server.Main"]

