
FROM eclipse-temurin:17-jdk

WORKDIR /app

COPY backend/lib/sqlite-jdbc.jar /app/lib/sqlite-jdbc.jar
COPY backend/src /app/src

RUN mkdir -p /app/out && \
    javac --release 17 \
    -d /app/out \
    -cp /app/lib/sqlite-jdbc.jar \
    /app/src/hostel/*.java

EXPOSE 10000

CMD ["java", "-Dhostel.db=/var/data/hostel.db", "-cp", "/app/out:/app/lib/sqlite-jdbc.jar", "hostel.Main"]
