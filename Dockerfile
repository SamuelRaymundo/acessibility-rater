# 1. Base Image: Alpine Linux
FROM docker.io/library/eclipse-temurin:21-jdk-alpine

# 1. Instala Chromium, Drivers E Node.js + NPM
RUN apk add --no-cache \
    chromium \
    chromium-chromedriver \
    ttf-freefont \
    nodejs \
    npm
# 3. Variáveis de Ambiente

RUN npm install -g speech-rule-engine

ENV CHROME_BIN=/usr/bin/chromium
ENV CHROMEDRIVER_PATH=/usr/bin/chromedriver

# 4. Configuração padrão
WORKDIR /app
ARG JAR_FILE=target/*.jar
COPY ${JAR_FILE} app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]