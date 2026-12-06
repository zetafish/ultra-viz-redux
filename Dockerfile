FROM clojure:temurin-25-tools-deps AS build
WORKDIR /app
COPY deps.edn ./
RUN clojure -P -M:migrate && clojure -P -T:build
COPY build.clj ./
COPY src ./src
COPY resources ./resources
RUN clojure -T:build uber

FROM clojure:temurin-25-tools-deps AS migrate
WORKDIR /app
COPY deps.edn ./
RUN clojure -P -M:migrate
COPY src ./src
COPY resources ./resources
COPY migrations ./migrations
ENTRYPOINT ["clojure", "-M:migrate"]

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 3999
ENTRYPOINT ["java", "-jar", "app.jar"]
