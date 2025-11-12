# Kubernetes-ready JSON Endpoint

This repository contains a minimal Scala/Akka HTTP service that exposes a `POST /api/payload` endpoint. The service is designed
to run inside a Kubernetes cluster and simply echoes any JSON payload that it receives together with a timestamp.

## Features

- **Kubernetes friendly configuration:** The server listens on `0.0.0.0` and the port can be overridden with the `SERVICE_PORT`
  environment variable.
- **JSON echo endpoint:** Accepts any JSON body and responds with a confirmation message containing the payload and the processing time.
- **Structured logging:** Uses Akka HTTP request/response logging to aid debugging in containerised environments.

## Building and running with Maven

1. Install [Apache Maven](https://maven.apache.org/) 3.9+ and a JDK (11 or newer).
2. Compile and download dependencies:

   ```bash
   mvn compile
   ```

3. Launch the service:

   ```bash
   mvn scala:run -DmainClass=com.example.KubernetesJsonEndpointApp
   ```

   To run on a custom port or interface:

   ```bash
   SERVICE_PORT=9000 SERVICE_INTERFACE=0.0.0.0 mvn scala:run -DmainClass=com.example.KubernetesJsonEndpointApp
   ```

4. Send a request:

   ```bash
   curl -X POST "http://localhost:8080/api/payload" \
     -H "Content-Type: application/json" \
     -d '{"message": "hello from k8s"}'
   ```

   Response:

   ```json
   {
     "status": "ok",
     "receivedAt": "2024-01-01T00:00:00Z",
     "payload": {
       "message": "hello from k8s"
     }
   }
   ```

## Container & Kubernetes deployment

1. Build a runnable JAR (includes dependencies):

   ```bash
   mvn clean package
   ```

   The assembled artefact is written to `target/k8s-json-endpoint-0.1.0-SNAPSHOT-jar-with-dependencies.jar`.

2. Build an image:

   ```bash
   docker build -t my-json-endpoint:latest .
   ```

   (Ensure your Dockerfile invokes `mvn package` during the build stage, then runs the shaded JAR with `java -jar`.)

3. Example Kubernetes deployment manifest:

   ```yaml
   apiVersion: apps/v1
   kind: Deployment
   metadata:
     name: json-endpoint
   spec:
     replicas: 1
     selector:
       matchLabels:
         app: json-endpoint
     template:
       metadata:
         labels:
           app: json-endpoint
       spec:
         containers:
           - name: json-endpoint
             image: my-json-endpoint:latest
             ports:
               - containerPort: 8080
             env:
               - name: SERVICE_PORT
                 value: "8080"
   ---
   apiVersion: v1
   kind: Service
   metadata:
     name: json-endpoint
   spec:
     selector:
       app: json-endpoint
     ports:
       - port: 80
         targetPort: 8080
   ```

Adjust the deployment manifest to fit your environment (image registry, resource limits, etc.).
