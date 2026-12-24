FROM maven:3.9-eclipse-temurin-21

WORKDIR /app

# Dependencies first: this layer is rebuilt only when pom.xml changes
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline

COPY src ./src
RUN mvn -B -ntp test-compile

CMD ["mvn", "-B", "-ntp", "test"]
