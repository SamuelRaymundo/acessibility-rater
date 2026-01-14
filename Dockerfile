# 1. Base Image: Usamos uma imagem oficial do Java 21 baseada em Ubuntu (Jammy)
FROM eclipse-temurin:21-jdk-jammy

# 2. Variáveis de Ambiente para não travar a instalação
ENV DEBIAN_FRONTEND=noninteractive

# 3. Instalação de dependências do sistema e do Google Chrome
# Nota: Removi os comentários de dentro do comando RUN para evitar erros de sintaxe.
# O comando faz: update, instala deps, baixa chave do Google, adiciona repo (HTTPS), instala Chrome e limpa cache.
RUN apt-get update && apt-get install -y wget gnupg unzip curl && \
    wget -q -O - https://dl-ssl.google.com/linux/linux_signing_key.pub | apt-key add - && \
    sh -c 'echo "deb [arch=amd64] https://dl.google.com/linux/chrome/deb/ stable main" >> /etc/apt/sources.list.d/google.list' && \
    apt-get update && apt-get install -y google-chrome-stable && \
    apt-get clean && rm -rf /var/lib/apt/lists/*

# 4. Cria um diretório para a aplicação
WORKDIR /app

# 5. Argumento para o arquivo JAR
ARG JAR_FILE=target/*.jar

# 6. Copia o JAR gerado para dentro do container
COPY ${JAR_FILE} app.jar

# 7. Expõe a porta 8080
EXPOSE 8080

# 8. Comando de inicialização
ENTRYPOINT ["java", "-jar", "/app/app.jar"]