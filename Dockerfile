FROM eclipse-temurin:25-jre-alpine

WORKDIR /app

COPY build/libs/app.jar app.jar

EXPOSE 9092

# SPRING_PROFILES_ACTIVE 는 기본값 없음 — 실행 시 반드시 지정 (예: docker run -e SPRING_PROFILES_ACTIVE=prd ...)
ENV JAVA_OPTS=""

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar --spring.profiles.active=${SPRING_PROFILES_ACTIVE:?SPRING_PROFILES_ACTIVE is required (local|dev|stg|prd)}"]
