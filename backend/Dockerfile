FROM maven:3.9.11-eclipse-temurin-21 AS builder
COPY backend/ /home/app/
WORKDIR /home/app
RUN mvn mn:dockerfile -Dpackaging=docker

FROM eclipse-temurin:21-jre
WORKDIR /home/app

RUN apt-get update && \
    apt-get install -y --no-install-recommends python3 python3-pip z3 && \
    rm -rf /var/lib/apt/lists/*

COPY --from=builder /home/app/target/classes /home/app/classes
COPY --from=builder /home/app/target/dependency/* /home/app/libs/
COPY tools /app/tools
EXPOSE 8080
ENTRYPOINT ["java", "-cp", "/home/app/libs/*:/home/app/classes/", "edu.kit.cbc.Application"]
