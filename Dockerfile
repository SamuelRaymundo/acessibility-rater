# 1. Base Image: Usamos uma imagem oficial do Java 21 baseada em Ubuntu (Jammy)
# Escolhemos Ubuntu porque é mais fácil instalar o Chrome do que no Alpine Linux.
FROM eclipse-temurin:21-jdk-jammy

# 2. Variáveis de Ambiente para não travar a instalação
ENV DEBIAN_FRONTEND=noninteractive

# 3. Instalação de dependências do sistema e do Google Chrome
# O comando é longo para rodar em uma única camada (reduz tamanho da imagem)
RUN apt-get update && apt-get install -y wget gnupg unzip curl && \
    # Baixa a chave de assinatura do Google
    wget -q -O - https://dl-ssl.google.com/linux/linux_signing_key.pub | apt-key add - && \
    # Adiciona o repositório do Chrome
    sh -c 'echo "deb [arch=amd64] http://dl.google.com/linux/chrome/deb/ stable main" >> /etc/apt/sources.list.d/google.list' && \
    # Instala o Chrome Stable
    apt-get update && apt-get install -y google-chrome-stable && \
    # Limpeza de cache para deixar a imagem leve
    apt-get clean && rm -rf /var/lib/apt/lists/*

# 4. Cria um diretório para a aplicação
WORKDIR /app

# 5. Argumento para o arquivo JAR (será passado no build)
ARG JAR_FILE=target/*.jar

# 6. Copia o JAR gerado para dentro do container com o nome app.jar
COPY ${JAR_FILE} app.jar

# 7. Expõe a porta 8080
EXPOSE 8080

# 8. Comando de inicialização
ENTRYPOINT ["java", "-jar", "/app/app.jar"]