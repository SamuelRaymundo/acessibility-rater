# 1. Base Image: Alpine Linux
FROM eclipse-temurin:21-jdk-alpine

# 2. Instalar Chromium e Driver
RUN apk add --no-cache \
    chromium \
    chromium-chromedriver \
    ttf-freefont

# 3. Variáveis de Ambiente
ENV CHROME_BIN=/usr/bin/chromium
ENV CHROMEDRIVER_PATH=/usr/bin/chromedriver

# 4. Configuração padrão
WORKDIR /app
ARG JAR_FILE=target/*.jar
COPY ${JAR_FILE} app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]