# Imagem única: o backend Spring Boot serve a API e o build do Angular (mesmo domínio, exigido pela
# sessão por cookie). Os testes não rodam aqui: o CI já roda tudo a cada PR.

# 1) Frontend: build de produção do Angular.
FROM node:24-alpine AS frontend
WORKDIR /app/frontend
# HUSKY=0: o hook de pre-commit não faz sentido dentro da imagem.
ENV HUSKY=0
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npx ng build

# 2) Backend: jar do Spring Boot com o build do Angular em classpath:/static.
FROM eclipse-temurin:25-jdk AS backend
WORKDIR /app/backend
COPY backend/mvnw backend/pom.xml ./
COPY backend/.mvn .mvn
RUN ./mvnw -q -B dependency:go-offline
COPY backend/src src
COPY --from=frontend /app/frontend/dist/frontend/browser src/main/resources/static
RUN ./mvnw -q -B package -DskipTests && cp target/*.jar /app/app.jar

# 3) Execução: só o JRE e o jar, com usuário sem privilégios.
FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 app
WORKDIR /app
COPY --from=backend /app/app.jar app.jar
USER app
ENV TZ=America/Sao_Paulo \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError" \
    SESSION_COOKIE_SECURE=true \
    SMTP_STARTTLS_REQUIRED=true
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
