FROM eclipse-temurin:25-jre-noble

RUN apt-get update && apt-get install -y --no-install-recommends netcat-traditional && rm -rf /var/lib/apt/lists/* # nc command

RUN ln -fs /usr/share/zoneinfo/Europe/Warsaw /etc/localtime
RUN dpkg-reconfigure -f noninteractive tzdata

RUN mkdir -p /app
ADD run.sh run.sh
RUN chmod +x run.sh
ADD server.jar /app
ADD version /app/version
CMD ./run.sh